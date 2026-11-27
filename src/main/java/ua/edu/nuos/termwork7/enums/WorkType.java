package ua.edu.nuos.termwork7.enums;

public enum WorkType {
    COURSEWORK("coursework"),
    QUALIFICATION("qualification");

    private final String value;

    WorkType(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}
