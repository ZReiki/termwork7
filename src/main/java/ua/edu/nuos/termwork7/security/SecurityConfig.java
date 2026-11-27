package ua.edu.nuos.termwork7.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import ua.edu.nuos.termwork7.entity.Student;
import ua.edu.nuos.termwork7.repository.StudentRepository;
import ua.edu.nuos.termwork7.repository.UserRepository;

/**
 * Налаштування безпеки: вхід за email і паролем, доступ до розділів за ролями.
 * Неавторизованому користувачу доступна лише сторінка входу.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/login", "/css/**", "/js/**", "/error").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/teacher/**").hasRole("TEACHER")
                        .requestMatchers("/student/**").hasRole("STUDENT")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .usernameParameter("email")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .permitAll());
        return http.build();
    }

    /**
     * Пошук користувача за email під час входу.
     * Для студента додатково перевіряємо, чи він староста (is_headman).
     */
    @Bean
    public UserDetailsService userDetailsService(UserRepository userRepository, StudentRepository studentRepository) {
        return email -> userRepository.findByEmailIgnoreCase(email.trim())
                .map(user -> {
                    boolean headman = studentRepository.findByUserId(user.getId())
                            .map(Student::isHeadman)
                            .orElse(false);
                    return new AppUserDetails(user, headman);
                })
                .orElseThrow(() -> new UsernameNotFoundException("Користувача не знайдено"));
    }

    /** Паролі зберігаються лише як bcrypt-хеш (поле password_hash). */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
