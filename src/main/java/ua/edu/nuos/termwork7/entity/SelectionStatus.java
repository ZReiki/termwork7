package ua.edu.nuos.termwork7.entity;

import lombok.Getter;

/**
 * Статус розгляду заявки студента.
 * У базі зберігається назва константи (наприклад, PENDING), див. CHECK у schema.sql.
 */
@Getter
public enum SelectionStatus {
    PENDING("на розгляді"),
    ACCEPTED("прийнята"),
    REJECTED("відхилена");

    /** Назва українською для показу на сторінках. */
    private final String label;

    SelectionStatus(String label) {
        this.label = label;
    }
}
