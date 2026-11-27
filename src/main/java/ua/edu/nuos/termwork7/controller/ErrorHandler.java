package ua.edu.nuos.termwork7.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * Спільна обробка помилок бізнес-правил для всіх контролерів.
 * Сервіси кидають IllegalArgumentException / IllegalStateException з українським текстом,
 * а тут цей текст показується користувачу на тій самій сторінці (червоне повідомлення).
 * Спроба доступу до чужих даних (AccessDeniedException) сюди не потрапляє і дає сторінку 403.
 */
@ControllerAdvice
public class ErrorHandler {

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public String handleRuleViolation(RuntimeException ex, HttpServletRequest request) {
        return back(request, ex.getMessage());
    }

    /** База не дала видалити запис, бо на нього посилаються інші таблиці (зовнішній ключ). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public String handleUsedRecord(HttpServletRequest request) {
        return back(request, "Запис уже використовується в розподілі, тому видалити його не можна. Його можна заблокувати");
    }

    private String back(HttpServletRequest request, String message) {
        RequestContextUtils.getOutputFlashMap(request).put("errorMessage", message);
        String referer = request.getHeader("Referer");
        return "redirect:" + (referer != null ? referer : "/");
    }
}
