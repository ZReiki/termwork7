package ua.edu.nuos.termwork7.entity;

/**
 * Стан теми.
 * У базі зберігається назва константи (наприклад, ACTIVE), див. CHECK у schema.sql.
 */
public enum TopicStatus {
    ACTIVE("активна"),
    ARCHIVED("в архіві");

    /** Назва українською для показу на сторінках. */
    private final String label;

    TopicStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
