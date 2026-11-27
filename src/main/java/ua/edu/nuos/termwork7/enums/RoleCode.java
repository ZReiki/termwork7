package ua.edu.nuos.termwork7.enums;

public enum RoleCode {
    ADMIN("admin"),
    CURATOR("curator"),
    TEACHER("teacher"),
    STUDENT("student");

    private final String code;

    RoleCode(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public String asSpringRole() {
        return name(); // ADMIN, CURATOR, TEACHER, STUDENT для hasRole(...)
    }
}
