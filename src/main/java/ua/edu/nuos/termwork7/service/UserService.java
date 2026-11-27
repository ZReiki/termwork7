package ua.edu.nuos.termwork7.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.edu.nuos.termwork7.entity.Role;
import ua.edu.nuos.termwork7.entity.Teacher;
import ua.edu.nuos.termwork7.entity.User;
import ua.edu.nuos.termwork7.repository.AcademicGroupRepository;
import ua.edu.nuos.termwork7.repository.RoleRepository;
import ua.edu.nuos.termwork7.repository.TeacherRepository;
import ua.edu.nuos.termwork7.repository.UserRepository;

import java.util.List;

/**
 * Облікові записи викладачів (кабінет адміністратора).
 * Куратор = викладач, за яким закріплено групу. Роль curator видається й забирається автоматично,
 * коли адміністратор призначає куратора групи (див. GroupService).
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final TeacherRepository teacherRepository;
    private final AcademicGroupRepository groupRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, RoleRepository roleRepository,
                       TeacherRepository teacherRepository, AcademicGroupRepository groupRepository,
                       PasswordEncoder passwordEncoder) {
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.teacherRepository = teacherRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Teacher> findAllTeachers() {
        return teacherRepository.findAllByOrderByUserLastNameAsc();
    }

    public Teacher findTeacher(Long teacherId) {
        return teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Викладача не знайдено"));
    }

    /** Створює обліковий запис викладача. */
    @Transactional
    public Teacher createTeacher(String email, String password, String lastName, String firstName, String middleName,
                                 String academicTitle, String degree) {
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Пароль має містити щонайменше 6 символів");
        }
        User user = createUser(email, password, lastName, firstName, middleName, Role.TEACHER);
        Teacher teacher = new Teacher();
        teacher.setUser(user);
        teacher.setAcademicTitle(blankToNull(academicTitle));
        teacher.setDegree(blankToNull(degree));
        return teacherRepository.save(teacher);
    }

    /** Редагування даних викладача. Порожній пароль означає «не змінювати». */
    @Transactional
    public void updateTeacher(Long teacherId, String email, String password, String lastName, String firstName,
                              String middleName, String academicTitle, String degree) {
        Teacher teacher = findTeacher(teacherId);
        User user = teacher.getUser();
        String cleanEmail = email.trim();
        if (!user.getEmail().equalsIgnoreCase(cleanEmail) && userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new IllegalArgumentException("Користувач з таким email уже існує");
        }
        user.setEmail(cleanEmail);
        user.setLastName(lastName.trim());
        user.setFirstName(firstName.trim());
        user.setMiddleName(blankToNull(middleName));
        if (password != null && !password.isBlank()) {
            if (password.length() < 6) {
                throw new IllegalArgumentException("Пароль має містити щонайменше 6 символів");
            }
            user.setPasswordHash(passwordEncoder.encode(password));
        }
        teacher.setAcademicTitle(blankToNull(academicTitle));
        teacher.setDegree(blankToNull(degree));
    }

    /** Блокування або розблокування облікового запису (поле is_active). */
    @Transactional
    public void toggleActive(Long teacherId) {
        User user = findTeacher(teacherId).getUser();
        user.setActive(!user.isActive());
    }

    /**
     * Видалення викладача. Якщо викладач уже куратор групи, має теми, заявки чи студентів,
     * база не дасть його видалити (зовнішні ключі) — тоді його можна лише заблокувати.
     */
    @Transactional
    public void deleteTeacher(Long teacherId) {
        Teacher teacher = findTeacher(teacherId);
        if (groupRepository.existsByCuratorId(teacherId)) {
            throw new IllegalStateException("Викладач є куратором групи. Спершу призначте групі іншого куратора");
        }
        User user = teacher.getUser();
        teacherRepository.delete(teacher);
        userRepository.delete(user);
        userRepository.flush();
    }

    /** Спільний метод створення користувача з однією роллю. Використовується і для студентів. */
    @Transactional
    public User createUser(String email, String password, String lastName, String firstName, String middleName,
                           String roleCode) {
        if (email == null || email.isBlank() || lastName == null || lastName.isBlank()
                || firstName == null || firstName.isBlank()) {
            throw new IllegalArgumentException("Заповніть email, прізвище та ім'я");
        }
        if (userRepository.existsByEmailIgnoreCase(email.trim())) {
            throw new IllegalArgumentException("Користувач з таким email уже існує");
        }
        User user = new User();
        user.setEmail(email.trim());
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setLastName(lastName.trim());
        user.setFirstName(firstName.trim());
        user.setMiddleName(blankToNull(middleName));
        user.getRoles().add(findRole(roleCode));
        return userRepository.save(user);
    }

    /** Роль curator є в того, за ким закріплена хоча б одна група. */
    @Transactional
    public void refreshCuratorRole(Teacher teacher) {
        User user = teacher.getUser();
        if (groupRepository.existsByCuratorId(teacher.getId())) {
            user.getRoles().add(findRole(Role.CURATOR));
        } else {
            user.getRoles().removeIf(r -> r.getCode().equals(Role.CURATOR));
        }
    }

    private Role findRole(String code) {
        return roleRepository.findByCode(code)
                .orElseThrow(() -> new IllegalStateException("У таблиці roles немає ролі " + code));
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
