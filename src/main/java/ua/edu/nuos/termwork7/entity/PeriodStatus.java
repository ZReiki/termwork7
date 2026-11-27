package ua.edu.nuos.termwork7.entity;

/**
 * Стан періоду розподілу.
 * Період створюється одразу відкритим, а після завершення збору його закривають.
 * У базі зберігається назва константи (OPEN або CLOSED), див. CHECK у schema.sql.
 */
public enum PeriodStatus {
    OPEN("відкритий"),
    CLOSED("закритий");

    /** Назва українською для показу на сторінках. */
    private final String label;

    PeriodStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
