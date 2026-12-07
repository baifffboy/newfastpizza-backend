package ru.newfastpizza.common.event;

/**
 * Названия Kafka-топиков. Ключ сообщения во всех топиках — идентификатор заказа
 * (гарантирует порядок событий одного заказа внутри партиции).
 */
public final class KafkaTopics {

    /** cart-service → tracking-service: клиент подтвердил заказ. */
    public static final String ORDER_CONFIRMED = "order.confirmed";

    /** cart-service → tracking-service: клиент отменил заказ. */
    public static final String ORDER_CANCELLED = "order.cancelled";

    /** tracking-service → cart-service: заказу назначен водитель. */
    public static final String DRIVER_ASSIGNED = "order.driver-assigned";

    /** tracking-service → cart-service: водитель снят с заказа (отказ, таймаут), идёт поиск нового. */
    public static final String DRIVER_RELEASED = "order.driver-released";

    /** cart-service → tracking-service: администратор вручную закрыл заказ (отмена или «доставлен»). */
    public static final String ORDER_ADMIN_CLOSED = "order.admin-closed";

    private KafkaTopics() {
    }
}
