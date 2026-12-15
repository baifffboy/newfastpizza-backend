package ru.newfastpizza.cart.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import ru.newfastpizza.cart.client.TrackingClient;
import ru.newfastpizza.cart.dto.AdminOrderResponse;
import ru.newfastpizza.cart.dto.CreateOrderRequest;
import ru.newfastpizza.cart.dto.DeliveryAddress;
import ru.newfastpizza.cart.dto.EstimateRequest;
import ru.newfastpizza.cart.dto.EstimateResponse;
import ru.newfastpizza.cart.dto.OrderHistoryEntryResponse;
import ru.newfastpizza.cart.dto.OrderResponse;
import ru.newfastpizza.cart.exception.ActiveOrderExistsException;
import ru.newfastpizza.cart.exception.InvalidOrderTransitionException;
import ru.newfastpizza.cart.exception.OrderNotCancellableException;
import ru.newfastpizza.cart.mapper.CartMapper;
import ru.newfastpizza.cart.mapper.OrderMapper;
import ru.newfastpizza.cart.model.Cart;
import ru.newfastpizza.cart.model.CartItem;
import ru.newfastpizza.cart.model.Order;
import ru.newfastpizza.cart.model.OrderItem;
import ru.newfastpizza.cart.model.OrderStatus;
import ru.newfastpizza.cart.model.OrderStatusHistory;
import ru.newfastpizza.cart.repository.CartRepository;
import ru.newfastpizza.cart.repository.OrderRepository;
import ru.newfastpizza.cart.repository.OrderStatusHistoryRepository;
import ru.newfastpizza.common.contract.DeliveryEstimateRequest;
import ru.newfastpizza.common.contract.DeliveryEstimateResponse;
import ru.newfastpizza.common.contract.DeliveryStageRequest;
import ru.newfastpizza.common.contract.OrderStatsResponse;
import ru.newfastpizza.common.event.DriverAssignedEvent;
import ru.newfastpizza.common.event.DriverReleasedEvent;
import ru.newfastpizza.common.exception.BadRequestException;
import ru.newfastpizza.common.exception.ConflictException;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.common.web.PageResponse;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Оформление, отмена и отслеживание статуса заказов. */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final int MAX_DELIVERY_DISTANCE_METERS = 5000;

    private static final List<OrderStatus> ACTIVE_STATUSES =
            Arrays.stream(OrderStatus.values()).filter(OrderStatus::isActive).toList();

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final OrderMapper orderMapper;
    private final CartMapper cartMapper;
    private final TrackingClient trackingClient;
    private final OrderEventPublisher eventPublisher;
    private final TransactionTemplate transactionTemplate;
    private final OrderStatusHistoryRepository historyRepository;

    /**
     * Предварительный расчёт: стоимость корзины и время доставки до адреса.
     *
     * @param customerId клиент
     * @param request    адрес
     * @return расчёт
     */
    @Transactional(readOnly = true)
    public EstimateResponse estimate(UUID customerId, EstimateRequest request) {
        validateAddress(request.address());
        BigDecimal itemsTotal = cartRepository.findByCustomerId(customerId)
                .map(cart -> cartMapper.toResponse(cart).total())
                .orElse(BigDecimal.ZERO);
        DeliveryEstimateResponse route = resolveRoute(request.address());
        return new EstimateResponse(itemsTotal, route.distanceMeters(), route.etaMinutes(),
                route.latitude(), route.longitude(), route.resolvedAddress());
    }

    /**
     * Оформляет заказ из корзины. Вызов tracking-service (геокодирование/маршрут) выполняется
     * вне транзакции БД, чтобы не удерживать соединение на время сетевого вызова.
     *
     * @param customerId клиент
     * @param request    телефон и адрес
     * @return созданный заказ
     */
    public OrderResponse create(UUID customerId, CreateOrderRequest request) {
        validateAddress(request.address());
        DeliveryEstimateResponse route = resolveRoute(request.address());
        if (route.distanceMeters() > MAX_DELIVERY_DISTANCE_METERS) {
            throw new BadRequestException("Адрес вне зоны доставки. Максимальное расстояние от филиала — "
                    + MAX_DELIVERY_DISTANCE_METERS + " м.");
        }
        return transactionTemplate.execute(status -> doCreate(customerId, request, route));
    }

    /**
     * Все заказы всех клиентов (для администратора), с необязательным фильтром по статусам.
     *
     * @param statuses статусы для отбора ({@code null} или пусто — все заказы)
     * @param pageable параметры страницы
     * @return страница заказов
     */
    @Transactional(readOnly = true)
    public PageResponse<AdminOrderResponse> adminList(List<OrderStatus> statuses, Pageable pageable) {
        var page = statuses == null || statuses.isEmpty()
                ? orderRepository.findAll(pageable)
                : orderRepository.findByStatusIn(statuses, pageable);
        return PageResponse.of(page, orderMapper::toAdminResponse);
    }

    /**
     * @param orderId заказ
     * @return подробности заказа (с составом) для администратора
     */
    @Transactional(readOnly = true)
    public AdminOrderResponse adminGet(UUID orderId) {
        return orderMapper.toAdminResponse(orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Заказ не найден")));
    }

    /**
     * @param orderId заказ
     * @return история смены статусов заказа от первой записи к последней
     */
    @Transactional(readOnly = true)
    public List<OrderHistoryEntryResponse> adminHistory(UUID orderId) {
        if (!orderRepository.existsById(orderId)) {
            throw new NotFoundException("Заказ не найден");
        }
        return historyRepository.findByOrderIdOrderByCreatedAtAsc(orderId).stream().map(orderMapper::toHistoryEntry).toList();
    }

    /**
     * Ручная смена статуса администратором. Разрешены только два перехода: отмена любого активного заказа
     * и принудительное «доставлен» из «в пути». Остальные статусы выставляются системой автоматически.
     * Рассылает событие, по которому tracking-service закрывает доставку и освобождает водителя.
     *
     * @param adminId администратор
     * @param orderId заказ
     * @param target  целевой статус
     * @param comment причина (необязательно)
     * @return заказ после изменения
     */
    @Transactional
    public AdminOrderResponse adminChangeStatus(UUID adminId, UUID orderId, OrderStatus target, String comment) {
        if (target != OrderStatus.CANCELLED && target != OrderStatus.DELIVERED) {
            throw new BadRequestException("Администратор может выставить только CANCELLED или DELIVERED; "
                    + "остальные статусы меняются автоматически действиями водителя");
        }
        Order order = orderRepository.findById(orderId).orElseThrow(() -> new NotFoundException("Заказ не найден"));
        if (order.getStatus() == target) {
            return orderMapper.toAdminResponse(order);
        }
        boolean allowed = target == OrderStatus.CANCELLED
                ? order.getStatus().isActive()
                : order.getStatus() == OrderStatus.ON_THE_WAY;
        if (!allowed) {
            throw new InvalidOrderTransitionException(order.getStatus(), target);
        }
        changeStatus(order, target, OrderStatusHistory.ACTOR_ADMIN, adminId, comment);
        eventPublisher.publishClosedByAdmin(orderId, target);
        return orderMapper.toAdminResponse(order);
    }

    /** @return счётчики заказов для обзорной страницы администратора */
    @Transactional(readOnly = true)
    public OrderStatsResponse adminStats() {
        long total = orderRepository.count();
        long delivered = orderRepository.countByStatus(OrderStatus.DELIVERED);
        long cancelled = orderRepository.countByStatus(OrderStatus.CANCELLED);
        return new OrderStatsResponse(total, total - delivered - cancelled, delivered, cancelled);
    }

    /**
     * @param customerId клиент
     * @param pageable   параметры страницы
     * @return история заказов клиента
     */
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> history(UUID customerId, Pageable pageable) {
        return PageResponse.of(orderRepository.findByCustomerId(customerId, pageable), orderMapper::toResponse);
    }

    /**
     * @param customerId клиент
     * @param orderId    заказ
     * @return заказ клиента
     */
    @Transactional(readOnly = true)
    public OrderResponse get(UUID customerId, UUID orderId) {
        return orderMapper.toResponse(findOwned(customerId, orderId));
    }

    /**
     * @param customerId клиент
     * @return текущий активный заказ
     */
    @Transactional(readOnly = true)
    public OrderResponse getActive(UUID customerId) {
        return orderRepository.findFirstByCustomerIdAndStatusIn(customerId, ACTIVE_STATUSES)
                .map(orderMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Активного заказа нет"));
    }

    /**
     * Отмена клиентом — только пока заказ не принят водителем.
     *
     * @param customerId клиент
     * @param orderId    заказ
     * @return заказ после отмены
     */
    @Transactional
    public OrderResponse cancel(UUID customerId, UUID orderId) {
        Order order = findOwned(customerId, orderId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return orderMapper.toResponse(order);
        }
        if (!order.getStatus().isCancellableByCustomer()) {
            throw new OrderNotCancellableException(order.getStatus());
        }
        changeStatus(order, OrderStatus.CANCELLED, OrderStatusHistory.ACTOR_CUSTOMER, customerId, null);
        eventPublisher.publishCancelled(order.getId());
        return orderMapper.toResponse(order);
    }

    /**
     * Смена этапа доставки по запросу tracking-service (синхронно, Feign).
     * Если клиент уже отменил заказ — 409, и водитель получит отказ.
     *
     * @param orderId заказ
     * @param request этап и водитель
     */
    @Transactional
    public void applyDeliveryStage(UUID orderId, DeliveryStageRequest request) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Заказ не найден"));
        if (order.getDriverId() != null && !order.getDriverId().equals(request.driverId())) {
            throw new ConflictException("Заказ назначен другому водителю");
        }
        OrderStatus target = switch (request.stage()) {
            case PREPARING -> OrderStatus.PREPARING;
            case ON_THE_WAY -> OrderStatus.ON_THE_WAY;
            case DELIVERED -> OrderStatus.DELIVERED;
        };
        if (order.getStatus() == target) {
            return;
        }
        if (!order.getStatus().canTransitionTo(target)) {
            throw new InvalidOrderTransitionException(order.getStatus(), target);
        }
        changeStatus(order, target, OrderStatusHistory.ACTOR_DRIVER, request.driverId(), null);
        order.setDriverId(request.driverId());
    }

    /**
     * Реакция на назначение водителя (Kafka). Идемпотентна; игнорируется, если заказ уже ушёл дальше.
     *
     * @param event событие назначения
     */
    @Transactional
    public void onDriverAssigned(DriverAssignedEvent event) {
        orderRepository.findById(event.orderId()).ifPresentOrElse(order -> {
            if (order.getStatus() == OrderStatus.CREATED || order.getStatus() == OrderStatus.ASSIGNED) {
                changeStatus(order, OrderStatus.ASSIGNED, OrderStatusHistory.ACTOR_SYSTEM, event.driverId(), "Назначен водитель");
                order.setDriverId(event.driverId());
                if (event.etaMinutes() != null) {
                    order.setEtaMinutes(event.etaMinutes());
                }
                if (event.distanceMeters() != null) {
                    order.setDistanceMeters(event.distanceMeters());
                }
            }
        }, () -> log.warn("Назначение для неизвестного заказа {}", event.orderId()));
    }

    /**
     * Реакция на снятие водителя с заказа (Kafka): заказ снова ищет водителя.
     *
     * @param event событие
     */
    @Transactional
    public void onDriverReleased(DriverReleasedEvent event) {
        orderRepository.findById(event.orderId()).ifPresent(order -> {
            if (order.getStatus() == OrderStatus.ASSIGNED && event.driverId().equals(order.getDriverId())) {
                changeStatus(order, OrderStatus.CREATED, OrderStatusHistory.ACTOR_SYSTEM, event.driverId(), "Водитель снят с заказа, идёт поиск нового");
                order.setDriverId(null);
            }
        });
    }

    private OrderResponse doCreate(UUID customerId, CreateOrderRequest request, DeliveryEstimateResponse route) {
        Cart cart = cartRepository.findByCustomerId(customerId)
                .filter(c -> !c.getItems().isEmpty())
                .orElseThrow(() -> new BadRequestException("Корзина пуста"));
        if (orderRepository.existsByCustomerIdAndStatusIn(customerId, ACTIVE_STATUSES)) {
            throw new ActiveOrderExistsException();
        }

        Order order = new Order();
        order.setCustomerId(customerId);
        order.setStatus(OrderStatus.CREATED);
        order.setPhone(request.phone());
        String text = request.address().text();
        order.setAddressText(text != null && !text.isBlank() ? text.trim() : route.resolvedAddress());
        order.setLatitude(route.latitude());
        order.setLongitude(route.longitude());
        order.setEtaMinutes(route.etaMinutes());
        order.setDistanceMeters(route.distanceMeters());

        BigDecimal total = BigDecimal.ZERO;
        for (CartItem line : cart.getItems()) {
            OrderItem item = new OrderItem();
            item.setMenuItemId(line.getMenuItem().getId());
            item.setName(line.getMenuItem().getName());
            item.setUnitPrice(line.getMenuItem().getPrice());
            item.setQuantity(line.getQuantity());
            order.addItem(item);
            total = total.add(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        order.setTotalAmount(total);

        Order saved = orderRepository.saveAndFlush(order);
        historyRepository.save(OrderStatusHistory.of(saved.getId(), null, OrderStatus.CREATED,
                OrderStatusHistory.ACTOR_CUSTOMER, customerId, null));
        cart.getItems().clear();
        cart.touch();
        eventPublisher.publishConfirmed(saved);
        return orderMapper.toResponse(saved);
    }

    private DeliveryEstimateResponse resolveRoute(DeliveryAddress address) {
        return trackingClient.estimate(new DeliveryEstimateRequest(address.text(), address.latitude(), address.longitude()));
    }

    private void validateAddress(DeliveryAddress address) {
        boolean hasText = address.text() != null && !address.text().isBlank();
        boolean hasCoordinates = address.latitude() != null && address.longitude() != null;
        if (!hasText && !hasCoordinates) {
            throw new BadRequestException("Укажите адрес текстом или выберите точку на карте");
        }
    }

    /** Меняет статус и пишет запись в историю заказа. */
    private void changeStatus(Order order, OrderStatus to, String actor, UUID actorId, String comment) {
        OrderStatus from = order.getStatus();
        order.setStatus(to);
        historyRepository.save(OrderStatusHistory.of(order.getId(), from, to, actor, actorId, comment));
    }

    private Order findOwned(UUID customerId, UUID orderId) {
        return orderRepository.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new NotFoundException("Заказ не найден"));
    }
}
