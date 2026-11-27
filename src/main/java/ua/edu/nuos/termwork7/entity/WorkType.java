package ua.edu.nuos.termwork7.entity;

/**
 * Тип роботи в періоді розподілу.
 * У базі зберігається назва константи (наприклад, COURSEWORK), див. CHECK у schema.sql.
 */
public enum WorkType {
    COURSEWORK("курсова робота"),
    QUALIFICATION("кваліфікаційна робота");

    /** Назва українською для показу на сторінках. */
    private final String label;

    WorkType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
