package ua.edu.nuos.termwork7.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Сторінка входу і перехід до кабінету своєї ролі після входу.
 * Саму перевірку логіна й пароля виконує Spring Security.
 */
@Controller
public class AuthController {

    @GetMapping("/login")
    public String login() {
        return "auth/login";
    }

    /** Куратор працює в кабінеті викладача (з додатковими пунктами меню). */
    @GetMapping("/")
    public String home(Authentication auth) {
        if (hasRole(auth, "ROLE_ADMIN")) {
            return "redirect:/admin/teachers";
        }
        if (hasRole(auth, "ROLE_TEACHER") || hasRole(auth, "ROLE_CURATOR")) {
            return "redirect:/teacher/periods";
        }
        return "redirect:/student";
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(role));
    }
}
