package ua.edu.nuos.termwork7.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import ua.edu.nuos.termwork7.entity.User;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Дані користувача, з якими працює Spring Security після входу.
 * Код ролі з бази (admin) перетворюється на ROLE_ADMIN, щоб працювали hasRole("ADMIN").
 * Староста отримує додатково ROLE_HEADMAN.
 */
public class AppUserDetails implements UserDetails {

    private final Long userId;
    private final String email;
    private final String passwordHash;
    private final String shortName;
    private final boolean active;
    private final boolean headman;
    private final List<GrantedAuthority> authorities = new ArrayList<>();

    public AppUserDetails(User user, boolean headman) {
        this.userId = user.getId();
        this.email = user.getEmail();
        this.passwordHash = user.getPasswordHash();
        this.shortName = user.getShortName();
        this.active = user.isActive();
        this.headman = headman;
        user.getRoles().forEach(role ->
                authorities.add(new SimpleGrantedAuthority("ROLE_" + role.getCode().trim().toUpperCase())));
        if (headman) {
            authorities.add(new SimpleGrantedAuthority("ROLE_HEADMAN"));
        }
    }

    public Long getUserId() {
        return userId;
    }

    /** Чи є студент старостою (тоді на сторінці періоду видно зведення групи). */
    public boolean isHeadman() {
        return headman;
    }

    /** Прізвище та ініціали для шапки сайту. */
    public String getShortName() {
        return shortName;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    /** Деактивований акаунт (is_active = false) не може увійти. */
    @Override
    public boolean isEnabled() {
        return active;
    }
}
