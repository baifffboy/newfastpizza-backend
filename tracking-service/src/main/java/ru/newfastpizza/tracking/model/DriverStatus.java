package ru.newfastpizza.tracking.model;

/** Рабочий статус водителя (переключается им самим в приложении). */
public enum DriverStatus {
    /** Свободен — может получать заказы. */
    FREE("свободен"),
    /** В пути (выставляется автоматически при доставке). */
    ON_ROUTE("в пути"),
    /** В филиале — заказы не назначаются. */
    AT_BRANCH("в филиале");

    private final String label;

    DriverStatus(String label) {
        this.label = label;
    }

    /** @return название статуса для интерфейса */
    public String getLabel() {
        return label;
    }
}
