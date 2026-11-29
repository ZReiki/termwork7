package ua.edu.nuos.termwork7.entity;

import lombok.Getter;

/**
 * Стан закріпленої роботи.
 * У базі зберігається назва константи (наприклад, ASSIGNED), див. CHECK у schema.sql.
 */
@Getter
public enum WorkStatus {
    ASSIGNED("закріплено");

    /** Назва українською для показу на сторінках. */
    private final String label;

    WorkStatus(String label) {
        this.label = label;
    }
}
