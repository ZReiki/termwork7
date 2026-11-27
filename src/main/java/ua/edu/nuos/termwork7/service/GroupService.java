package ua.edu.nuos.termwork7.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.edu.nuos.termwork7.entity.*;
import ua.edu.nuos.termwork7.repository.*;

import java.util.List;

/**
 * Групи та студенти (кабінет адміністратора).
 * Адміністратор створює групу, призначає їй куратора, додає, блокує й видаляє студентів, призначає старосту.
 */
@Service
public class GroupService {

    private final AcademicGroupRepository groupRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final WorkRepository workRepository;
    private final UserRepository userRepository;
    private final UserService userService;

    public GroupService(AcademicGroupRepository groupRepository, StudentRepository studentRepository,
                        TeacherRepository teacherRepository, WorkRepository workRepository,
                        UserRepository userRepository, UserService userService) {
        this.groupRepository = groupRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.workRepository = workRepository;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    public List<AcademicGroup> findAllGroups() {
        return groupRepository.findAllByOrderByNameAsc();
    }

    public AcademicGroup findGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("Групу не знайдено"));
    }

    /** Групи, які курує викладач (для форми створення періоду ВКР). */
    public List<AcademicGroup> findCuratorGroups(Long curatorUserId) {
        return teacherRepository.findByUserId(curatorUserId)
                .map(t -> groupRepository.findByCuratorIdOrderByNameAsc(t.getId()))
                .orElse(List.of());
    }

    public List<Student> findStudents(Long groupId) {
        return studentRepository.findByGroupIdOrderByUserLastNameAsc(groupId);
    }

    /** Нова група. Обраний викладач стає її куратором і отримує роль curator. */
    @Transactional
    public AcademicGroup createGroup(String name, Integer admissionYear, String specialtyCode,
                                     String departmentName, Long curatorTeacherId) {
        if (name == null || name.isBlank() || admissionYear == null) {
            throw new IllegalArgumentException("Вкажіть шифр групи та рік вступу");
        }
        if (groupRepository.existsByNameIgnoreCase(name.trim())) {
            throw new IllegalArgumentException("Група з таким шифром уже існує");
        }
        AcademicGroup group = new AcademicGroup();
        group.setName(name.trim());
        group.setAdmissionYear(admissionYear);
        group.setSpecialtyCode(UserService.blankToNull(specialtyCode));
        group.setDepartmentName(UserService.blankToNull(departmentName));
        group.setCurator(userService.findTeacher(curatorTeacherId));
        groupRepository.save(group);
        userService.refreshCuratorRole(group.getCurator());
        return group;
    }

    /** Зміна куратора групи. Роль curator оновлюється в обох викладачів. */
    @Transactional
    public void changeCurator(Long groupId, Long curatorTeacherId) {
        AcademicGroup group = findGroup(groupId);
        Teacher previous = group.getCurator();
        group.setCurator(userService.findTeacher(curatorTeacherId));
        groupRepository.flush();
        userService.refreshCuratorRole(previous);
        userService.refreshCuratorRole(group.getCurator());
    }

    /** Створює обліковий запис студента одразу в групі. */
    @Transactional
    public Student addStudent(Long groupId, String email, String password, String lastName, String firstName,
                              String middleName, String studentCardNo) {
        AcademicGroup group = findGroup(groupId);
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Пароль має містити щонайменше 6 символів");
        }
        User user = userService.createUser(email, password, lastName, firstName, middleName, Role.STUDENT);
        Student student = new Student();
        student.setUser(user);
        student.setGroup(group);
        student.setStudentCardNo(UserService.blankToNull(studentCardNo));
        return studentRepository.save(student);
    }

    /** Блокування або розблокування студента (поле is_active). */
    @Transactional
    public void toggleStudentActive(Long studentId) {
        User user = findStudent(studentId).getUser();
        user.setActive(!user.isActive());
    }

    /** Видалення студента. Студента із закріпленою роботою видалити не можна, його можна лише заблокувати. */
    @Transactional
    public void deleteStudent(Long studentId) {
        Student student = findStudent(studentId);
        if (workRepository.existsByStudentId(studentId)) {
            throw new IllegalStateException("За студентом уже закріплено роботу. Видалити не можна, можна заблокувати");
        }
        User user = student.getUser();
        studentRepository.delete(student);
        userRepository.delete(user);
    }

    /** Призначає старосту. Попередній староста групи втрачає цю позначку (правило «один староста на групу»). */
    @Transactional
    public void setHeadman(Long studentId) {
        Student student = findStudent(studentId);
        for (Student other : studentRepository.findByGroupIdAndHeadmanTrue(student.getGroup().getId())) {
            other.setHeadman(false);
        }
        student.setHeadman(true);
    }

    public Student findStudent(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("Студента не знайдено"));
    }
}
