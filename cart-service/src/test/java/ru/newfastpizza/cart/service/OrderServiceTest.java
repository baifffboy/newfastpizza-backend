package ru.newfastpizza.cart.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import ru.newfastpizza.cart.client.TrackingClient;
import ru.newfastpizza.cart.dto.CreateOrderRequest;
import ru.newfastpizza.cart.dto.DeliveryAddress;
import ru.newfastpizza.cart.dto.AdminOrderResponse;
import ru.newfastpizza.cart.dto.OrderResponse;
import ru.newfastpizza.cart.exception.ActiveOrderExistsException;
import ru.newfastpizza.cart.exception.InvalidOrderTransitionException;
import ru.newfastpizza.cart.exception.OrderNotCancellableException;
import ru.newfastpizza.cart.mapper.CartMapper;
import ru.newfastpizza.cart.mapper.CartMapperImpl;
import ru.newfastpizza.cart.mapper.OrderMapper;
import ru.newfastpizza.cart.mapper.OrderMapperImpl;
import ru.newfastpizza.cart.model.Cart;
import ru.newfastpizza.cart.model.CartItem;
import ru.newfastpizza.cart.model.MenuItem;
import ru.newfastpizza.cart.model.Order;
import ru.newfastpizza.cart.model.OrderStatus;
import ru.newfastpizza.cart.repository.CartRepository;
import ru.newfastpizza.cart.repository.OrderRepository;
import ru.newfastpizza.cart.repository.OrderStatusHistoryRepository;
import ru.newfastpizza.common.contract.DeliveryEstimateResponse;
import ru.newfastpizza.common.contract.DeliveryStage;
import ru.newfastpizza.common.contract.DeliveryStageRequest;
import ru.newfastpizza.common.contract.OrderStatsResponse;
import ru.newfastpizza.common.event.DriverAssignedEvent;
import ru.newfastpizza.common.event.DriverReleasedEvent;
import ru.newfastpizza.common.exception.BadRequestException;
import ru.newfastpizza.common.exception.ConflictException;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.common.web.PageResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final UUID CUSTOMER = UUID.randomUUID();
    private static final UUID DRIVER = UUID.randomUUID();

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private CartRepository cartRepository;
    @Mock
    private TrackingClient trackingClient;
    @Mock
    private OrderEventPublisher eventPublisher;
    @Mock
    private TransactionTemplate transactionTemplate;
    @Mock
    private OrderStatusHistoryRepository historyRepository;
    @Spy
    private OrderMapper orderMapper = new OrderMapperImpl();
    @Spy
    private CartMapper cartMapper = new CartMapperImpl();

    @InjectMocks
    private OrderService orderService;

    @BeforeEach
    void runTransactionCallbacksImmediately() {
        lenient().when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(null);
        });
    }

    // ---------- helpers ----------

    private Cart cartWithTwoPizzas() {
        Cart cart = new Cart();
        cart.setCustomerId(CUSTOMER);
        addLine(cart, 1L, "Маргарита", "549.00", 2);
        addLine(cart, 3L, "Четыре сыра", "649.00", 1);
        return cart;
    }

    private void addLine(Cart cart, long id, String name, String price, int quantity) {
        MenuItem item = new MenuItem();
        item.setId(id);
        item.setName(name);
        item.setPrice(new BigDecimal(price));
        CartItem line = new CartItem();
        line.setCart(cart);
        line.setMenuItem(item);
        line.setQuantity(quantity);
        cart.getItems().add(line);
    }

    private Order order(OrderStatus status) {
        Order order = new Order();
        order.setId(UUID.randomUUID());
        order.setCustomerId(CUSTOMER);
        order.setStatus(status);
        order.setPhone("+79990000000");
        order.setTotalAmount(new BigDecimal("1747.00"));
        return order;
    }

    private CreateOrderRequest request() {
        return new CreateOrderRequest("+79990000000", new DeliveryAddress("  Нижний Новгород, ул. Окская, 1 ", null, null));
    }

    private void stubEstimate() {
        when(trackingClient.estimate(any())).thenReturn(new DeliveryEstimateResponse(56.33, 44.01, "Геокодер: ул. Окская, 1", 3200, 25));
    }

    // ---------- create ----------

    @Test
    @DisplayName("Оформление заказа: статус «принят», состав и цена фиксируются, корзина очищается, событие уходит в Kafka")
    void createOrderFromCart() {
        Cart cart = cartWithTwoPizzas();
        when(trackingClient.estimate(any())).thenReturn(
                new DeliveryEstimateResponse(56.33, 44.01, "Геокодер: ул. Окская, 1", 5000, 25));
        when(cartRepository.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(cart));
        when(orderRepository.existsByCustomerIdAndStatusIn(eq(CUSTOMER), anyCollection())).thenReturn(false);
        when(orderRepository.saveAndFlush(any(Order.class))).thenAnswer(invocation -> {
            Order saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        OrderResponse response = orderService.create(CUSTOMER, request());

        assertThat(response.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(response.statusLabel()).isEqualTo("принят");
        assertThat(response.total()).isEqualByComparingTo("1747.00");
        assertThat(response.items()).hasSize(2);
        assertThat(response.address().text()).isEqualTo("Нижний Новгород, ул. Окская, 1");
        assertThat(response.address().latitude()).isEqualTo(56.33);
        assertThat(response.etaMinutes()).isEqualTo(25);
        assertThat(cart.getItems()).isEmpty();
        verify(eventPublisher).publishConfirmed(any(Order.class));
    }

    @Test
    @DisplayName("Заказ за пределами 5000 м отклоняется до записи в базу")
    void rejectsOrderBeyondDeliveryArea() {
        when(trackingClient.estimate(any())).thenReturn(
                new DeliveryEstimateResponse(56.33, 44.01, null, 5001, 25));

        assertThatThrownBy(() -> orderService.create(CUSTOMER, request()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("5000 м");
        verifyNoInteractions(cartRepository, orderRepository, eventPublisher);
    }

    @Test
    @DisplayName("Адрес не задан текстом — берётся адрес, найденный геокодером")
    void addressFallsBackToGeocoderResult() {
        stubEstimate();
        when(cartRepository.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(cartWithTwoPizzas()));
        when(orderRepository.existsByCustomerIdAndStatusIn(eq(CUSTOMER), anyCollection())).thenReturn(false);
        when(orderRepository.saveAndFlush(any(Order.class))).then(invocation -> invocation.getArgument(0));

        OrderResponse response = orderService.create(CUSTOMER,
                new CreateOrderRequest("+79990000000", new DeliveryAddress(null, 56.33, 44.01)));

        assertThat(response.address().text()).isEqualTo("Геокодер: ул. Окская, 1");
    }

    @Test
    @DisplayName("Пустая корзина → 400, событие не отправляется")
    void emptyCartIsRejected() {
        stubEstimate();
        Cart empty = new Cart();
        when(cartRepository.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(empty));

        assertThatThrownBy(() -> orderService.create(CUSTOMER, request())).isInstanceOf(BadRequestException.class);
        verify(eventPublisher, never()).publishConfirmed(any());
    }

    @Test
    @DisplayName("Уже есть активный заказ → ActiveOrderExistsException (правило «один активный заказ»)")
    void secondActiveOrderIsRejected() {
        stubEstimate();
        when(cartRepository.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(cartWithTwoPizzas()));
        when(orderRepository.existsByCustomerIdAndStatusIn(eq(CUSTOMER), anyCollection())).thenReturn(true);

        assertThatThrownBy(() -> orderService.create(CUSTOMER, request())).isInstanceOf(ActiveOrderExistsException.class);
        verify(orderRepository, never()).saveAndFlush(any());
        verify(eventPublisher, never()).publishConfirmed(any());
    }

    @Test
    @DisplayName("Ни адреса, ни координат → 400, tracking-service даже не вызывается")
    void addressIsRequired() {
        CreateOrderRequest noAddress = new CreateOrderRequest("+79990000000", new DeliveryAddress("  ", null, null));

        assertThatThrownBy(() -> orderService.create(CUSTOMER, noAddress)).isInstanceOf(BadRequestException.class);
        verify(trackingClient, never()).estimate(any());
    }

    // ---------- cancel ----------

    @Test
    @DisplayName("Отмена нового заказа: статус CANCELLED и событие в Kafka")
    void cancelBeforeDriverAccepts() {
        Order order = order(OrderStatus.ASSIGNED);
        when(orderRepository.findByIdAndCustomerId(order.getId(), CUSTOMER)).thenReturn(Optional.of(order));

        OrderResponse response = orderService.cancel(CUSTOMER, order.getId());

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(response.statusLabel()).isEqualTo("отменён");
        verify(eventPublisher).publishCancelled(order.getId());
    }

    @Test
    @DisplayName("После принятия водителем отмена запрещена → OrderNotCancellableException")
    void cancelAfterDriverAcceptedIsRejected() {
        Order order = order(OrderStatus.PREPARING);
        when(orderRepository.findByIdAndCustomerId(order.getId(), CUSTOMER)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.cancel(CUSTOMER, order.getId())).isInstanceOf(OrderNotCancellableException.class);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PREPARING);
        verify(eventPublisher, never()).publishCancelled(any());
    }

    @Test
    @DisplayName("Повторная отмена идемпотентна и не шлёт второе событие")
    void cancelIsIdempotent() {
        Order order = order(OrderStatus.CANCELLED);
        when(orderRepository.findByIdAndCustomerId(order.getId(), CUSTOMER)).thenReturn(Optional.of(order));

        assertThat(orderService.cancel(CUSTOMER, order.getId()).status()).isEqualTo(OrderStatus.CANCELLED);
        verify(eventPublisher, never()).publishCancelled(any());
    }

    @Test
    @DisplayName("Чужой заказ → NotFoundException (не раскрываем существование)")
    void foreignOrderIsNotFound() {
        UUID orderId = UUID.randomUUID();
        when(orderRepository.findByIdAndCustomerId(orderId, CUSTOMER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.cancel(CUSTOMER, orderId)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> orderService.get(CUSTOMER, orderId)).isInstanceOf(NotFoundException.class);
    }

    // ---------- этапы доставки (Feign из tracking-service) ----------

    @Test
    @DisplayName("Водитель принял заказ: ASSIGNED → PREPARING («готовится»)")
    void driverAcceptsOrder() {
        Order order = order(OrderStatus.ASSIGNED);
        order.setDriverId(DRIVER);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        orderService.applyDeliveryStage(order.getId(), new DeliveryStageRequest(DeliveryStage.PREPARING, DRIVER));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PREPARING);
        assertThat(order.getStatus().getLabel()).isEqualTo("готовится");
    }

    @Test
    @DisplayName("Принятие опередило Kafka-событие о назначении: водитель всё равно записывается в заказ")
    void acceptCanArriveBeforeAssignmentEvent() {
        Order order = order(OrderStatus.CREATED);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        orderService.applyDeliveryStage(order.getId(), new DeliveryStageRequest(DeliveryStage.PREPARING, DRIVER));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PREPARING);
        assertThat(order.getDriverId()).isEqualTo(DRIVER);
    }

    @Test
    @DisplayName("Клиент уже отменил заказ → водителю 409 (InvalidOrderTransitionException)")
    void acceptOfCancelledOrderConflicts() {
        Order order = order(OrderStatus.CANCELLED);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.applyDeliveryStage(order.getId(), new DeliveryStageRequest(DeliveryStage.PREPARING, DRIVER)))
                .isInstanceOf(InvalidOrderTransitionException.class);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    @DisplayName("Заказ назначен другому водителю → ConflictException")
    void anotherDriverCannotChangeStage() {
        Order order = order(OrderStatus.PREPARING);
        order.setDriverId(UUID.randomUUID());
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.applyDeliveryStage(order.getId(), new DeliveryStageRequest(DeliveryStage.ON_THE_WAY, DRIVER)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    @DisplayName("Повтор того же этапа безопасен (идемпотентность при ретраях Feign)")
    void sameStageTwiceIsHarmless() {
        Order order = order(OrderStatus.ON_THE_WAY);
        order.setDriverId(DRIVER);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        assertThatCode(() -> orderService.applyDeliveryStage(order.getId(), new DeliveryStageRequest(DeliveryStage.ON_THE_WAY, DRIVER)))
                .doesNotThrowAnyException();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.ON_THE_WAY);
    }

    // ---------- события tracking-service (Kafka) ----------

    @Test
    @DisplayName("order.driver-assigned: CREATED → ASSIGNED, сохраняются водитель и время")
    void driverAssignedEventUpdatesOrder() {
        Order order = order(OrderStatus.CREATED);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        orderService.onDriverAssigned(new DriverAssignedEvent(order.getId(), UUID.randomUUID(), DRIVER, 30, 4100, Instant.now()));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(order.getDriverId()).isEqualTo(DRIVER);
        assertThat(order.getEtaMinutes()).isEqualTo(30);
    }

    @Test
    @DisplayName("order.driver-assigned для уже отменённого заказа игнорируется")
    void driverAssignedEventIgnoredForCancelledOrder() {
        Order order = order(OrderStatus.CANCELLED);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        orderService.onDriverAssigned(new DriverAssignedEvent(order.getId(), UUID.randomUUID(), DRIVER, 30, 4100, Instant.now()));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getDriverId()).isNull();
    }

    @Test
    @DisplayName("order.driver-released: заказ возвращается в «принят» и снова ищет водителя")
    void driverReleasedEventReopensSearch() {
        Order order = order(OrderStatus.ASSIGNED);
        order.setDriverId(DRIVER);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        orderService.onDriverReleased(new DriverReleasedEvent(order.getId(), DRIVER, Instant.now()));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.getDriverId()).isNull();
    }

    @Test
    @DisplayName("order.driver-released от другого (старого) водителя не сбрасывает текущее назначение")
    void staleReleaseEventIsIgnored() {
        Order order = order(OrderStatus.ASSIGNED);
        order.setDriverId(DRIVER);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        orderService.onDriverReleased(new DriverReleasedEvent(order.getId(), UUID.randomUUID(), Instant.now()));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(order.getDriverId()).isEqualTo(DRIVER);
    }

    @Test
    @DisplayName("Активного заказа нет → NotFoundException")
    void noActiveOrder() {
        when(orderRepository.findFirstByCustomerIdAndStatusIn(eq(CUSTOMER), anyCollection())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getActive(CUSTOMER)).isInstanceOf(NotFoundException.class);
    }

    // ---------- просмотр заказов администратором ----------

    @Test
    @DisplayName("Администратор видит заказы всех клиентов: телефон, адрес, статус для показа и водитель")
    void adminListMapsOrders() {
        Order order = order(OrderStatus.PREPARING);
        order.setDriverId(DRIVER);
        order.setAddressText("Нижний Новгород, ул. Окская, 1");
        PageRequest pageable = PageRequest.of(0, 50);
        when(orderRepository.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(order), pageable, 1));

        PageResponse<AdminOrderResponse> page = orderService.adminList(null, pageable);

        assertThat(page.totalElements()).isEqualTo(1);
        AdminOrderResponse first = page.content().get(0);
        assertThat(first.id()).isEqualTo(order.getId());
        assertThat(first.phone()).isEqualTo("+79990000000");
        assertThat(first.addressText()).isEqualTo("Нижний Новгород, ул. Окская, 1");
        assertThat(first.statusLabel()).isEqualTo("готовится");
        assertThat(first.driverId()).isEqualTo(DRIVER);
    }

    @Test
    @DisplayName("Счётчики: «в работе» = всего − доставлено − отменено")
    void adminStatsCountsActiveAsRemainder() {
        when(orderRepository.count()).thenReturn(10L);
        when(orderRepository.countByStatus(OrderStatus.DELIVERED)).thenReturn(6L);
        when(orderRepository.countByStatus(OrderStatus.CANCELLED)).thenReturn(1L);

        OrderStatsResponse stats = orderService.adminStats();

        assertThat(stats.total()).isEqualTo(10);
        assertThat(stats.delivered()).isEqualTo(6);
        assertThat(stats.cancelled()).isEqualTo(1);
        assertThat(stats.active()).isEqualTo(3);
    }

    // ---------- ручные действия администратора ----------

    @Test
    @DisplayName("Админ отменяет активный заказ (даже принятый водителем): история + событие для tracking-service")
    void adminCancelsActiveOrder() {
        UUID admin = UUID.randomUUID();
        Order order = order(OrderStatus.PREPARING);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        AdminOrderResponse response = orderService.adminChangeStatus(admin, order.getId(), OrderStatus.CANCELLED, "Клиент позвонил");

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(historyRepository).save(any(ru.newfastpizza.cart.model.OrderStatusHistory.class));
        verify(eventPublisher).publishClosedByAdmin(order.getId(), OrderStatus.CANCELLED);
    }

    @Test
    @DisplayName("«Доставлен» админ может выставить только из «в пути»")
    void adminCanMarkDeliveredOnlyFromOnTheWay() {
        Order early = order(OrderStatus.PREPARING);
        Order onTheWay = order(OrderStatus.ON_THE_WAY);
        when(orderRepository.findById(early.getId())).thenReturn(Optional.of(early));
        when(orderRepository.findById(onTheWay.getId())).thenReturn(Optional.of(onTheWay));

        assertThatThrownBy(() -> orderService.adminChangeStatus(UUID.randomUUID(), early.getId(), OrderStatus.DELIVERED, null))
                .isInstanceOf(InvalidOrderTransitionException.class);
        assertThat(orderService.adminChangeStatus(UUID.randomUUID(), onTheWay.getId(), OrderStatus.DELIVERED, null).status())
                .isEqualTo(OrderStatus.DELIVERED);
    }

    @Test
    @DisplayName("Завершённый заказ отменить нельзя; остальные статусы админ выставлять не может (они автоматические)")
    void adminCannotSetAutomaticStatusesOrReopenClosedOrders() {
        Order delivered = order(OrderStatus.DELIVERED);
        when(orderRepository.findById(delivered.getId())).thenReturn(Optional.of(delivered));

        assertThatThrownBy(() -> orderService.adminChangeStatus(UUID.randomUUID(), delivered.getId(), OrderStatus.CANCELLED, null))
                .isInstanceOf(InvalidOrderTransitionException.class);
        assertThatThrownBy(() -> orderService.adminChangeStatus(UUID.randomUUID(), UUID.randomUUID(), OrderStatus.PREPARING, null))
                .isInstanceOf(BadRequestException.class);
        verify(eventPublisher, never()).publishClosedByAdmin(any(), any());
    }

    @Test
    @DisplayName("Отмена клиентом пишется в историю заказа")
    void customerCancelIsRecordedInHistory() {
        Order order = order(OrderStatus.CREATED);
        when(orderRepository.findByIdAndCustomerId(order.getId(), CUSTOMER)).thenReturn(Optional.of(order));

        orderService.cancel(CUSTOMER, order.getId());

        org.mockito.ArgumentCaptor<ru.newfastpizza.cart.model.OrderStatusHistory> captor =
                org.mockito.ArgumentCaptor.forClass(ru.newfastpizza.cart.model.OrderStatusHistory.class);
        verify(historyRepository).save(captor.capture());
        assertThat(captor.getValue().getFromStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(captor.getValue().getToStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(captor.getValue().getActor()).isEqualTo("CUSTOMER");
        assertThat(captor.getValue().getActorId()).isEqualTo(CUSTOMER);
    }

    @Test
    @DisplayName("История несуществующего заказа → NotFoundException")
    void historyOfUnknownOrder() {
        UUID id = UUID.randomUUID();
        when(orderRepository.existsById(id)).thenReturn(false);

        assertThatThrownBy(() -> orderService.adminHistory(id)).isInstanceOf(NotFoundException.class);
    }
}
