package ua.edu.nuos.termwork7;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import ua.edu.nuos.termwork7.entity.PeriodStatus;
import ua.edu.nuos.termwork7.entity.SelectionStatus;
import ua.edu.nuos.termwork7.repository.*;
import ua.edu.nuos.termwork7.service.SelectionService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Функціональні тести для таблиці 4.4. Працюють на тестових даних із db/data.sql.
 * Кожен тест виконується в транзакції, яка після нього відкочується, тому тести не заважають один одному.
 *
 * Дані, на які спираються тести:
 * період 1 — курсова групи 4141, викладач Бондаренко (ліміт 12, закріплено 5);
 * період 2 — ВКР групи 4141, куратор Коваленко, заявки до різних керівників; період 5 — закритий;
 * студент 1 — староста 4141, студент 10 — без заявок, студент 30 — деактивований.
 */
@SpringBootTest
@Import(TestSchemaConfig.class)
@AutoConfigureMockMvc
@Transactional
class FunctionalTests {

    private static final String ADMIN = "admin@nuos.edu.ua";
    private static final String TEACHER = "n.bondarenko@nuos.edu.ua";   // викладач дисципліни, не куратор
    private static final String OTHER_TEACHER = "i.melnyk@nuos.edu.ua";  // куратор іншої групи (4142)
    private static final String CURATOR = "o.kovalenko@nuos.edu.ua";     // куратор групи 4141
    private static final String SUPERVISOR = "o.kravchenko@nuos.edu.ua"; // керівник у ВКР, але не куратор

    @Autowired private MockMvc mvc;
    @Autowired private UserDetailsService userDetailsService;
    @Autowired private UserRepository userRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private SelectionRepository selectionRepository;
    @Autowired private WorkRepository workRepository;
    @Autowired private TeacherQuotaRepository quotaRepository;
    @Autowired private SelectionService selectionService;
    @Autowired private DistributionPeriodRepository periodRepository;
    @Autowired private TopicRepository topicRepository;

    /** Виконати запит від імені користувача з тестових даних. */
    private RequestPostProcessor as(String email) {
        return SecurityMockMvcRequestPostProcessors.user(userDetailsService.loadUserByUsername(email));
    }

    private String studentEmail(long studentId) {
        return studentRepository.findById(studentId).orElseThrow().getUser().getEmail();
    }

    private Long userId(String email) {
        return userRepository.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private Long pendingId(long periodId, long studentId) {
        return selectionRepository.findByPeriodIdAndStudentIdAndStatus(periodId, studentId, SelectionStatus.PENDING)
                .get(0).getId();
    }

    // ---------- вхід і доступ ----------

    @Test
    @DisplayName("ТС-01. Сторінка входу доступна без авторизації, інші сторінки ні")
    void loginPageIsPublic() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/teacher/periods")).andExpect(redirectedUrl("/login"));
    }

    @Test
    @DisplayName("ТС-02. Вхід з правильним паролем успішний, з неправильним ні")
    void login() throws Exception {
        mvc.perform(formLogin("/login").user("email", ADMIN).password("admin123"))
                .andExpect(authenticated().withRoles("ADMIN"));
        mvc.perform(formLogin("/login").user("email", ADMIN).password("wrong"))
                .andExpect(unauthenticated());
    }

    @Test
    @DisplayName("ТС-03. Заблокований користувач не може увійти")
    void blockedUserCannotLogIn() throws Exception {
        mvc.perform(formLogin("/login").user("email", studentEmail(30)).password("password123"))
                .andExpect(unauthenticated());
    }

    @Test
    @DisplayName("ТС-04. Студент не може відкрити сторінки адміністратора й викладача")
    void studentCannotOpenOtherCabinets() throws Exception {
        mvc.perform(get("/admin/teachers").with(as(studentEmail(2)))).andExpect(status().isForbidden());
        mvc.perform(get("/teacher/periods").with(as(studentEmail(2)))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ТС-05. Викладач не може відкрити чужий період і його експорт")
    void teacherCannotOpenOtherPeriod() throws Exception {
        mvc.perform(get("/teacher/periods/1").with(as(OTHER_TEACHER))).andExpect(status().isForbidden());
        mvc.perform(get("/teacher/periods/1/export.csv").with(as(OTHER_TEACHER))).andExpect(status().isForbidden());
        // керівник у ВКР не керує періодом — це робить куратор
        mvc.perform(get("/teacher/periods/2").with(as(SUPERVISOR))).andExpect(status().isForbidden());
        mvc.perform(get("/teacher/periods/2").with(as(CURATOR))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("ТС-06. Студент не може відкрити період іншої групи")
    void studentCannotOpenOtherGroupPeriod() throws Exception {
        mvc.perform(get("/student/periods/3").with(as(studentEmail(1)))).andExpect(status().isForbidden());
    }

    // ---------- адміністратор ----------

    @Test
    @DisplayName("ТС-07. Адміністратор додає викладача, і той може увійти")
    void adminCreatesTeacher() throws Exception {
        mvc.perform(post("/admin/teachers").with(as(ADMIN)).with(csrf())
                        .param("email", "new.teacher@nuos.edu.ua").param("password", "secret1")
                        .param("lastName", "Новенко").param("firstName", "Петро"))
                .andExpect(flash().attribute("successMessage", "Викладача додано"));
        mvc.perform(formLogin("/login").user("email", "new.teacher@nuos.edu.ua").password("secret1"))
                .andExpect(authenticated().withRoles("TEACHER"));
    }

    @Test
    @DisplayName("ТС-08. Призначений куратором групи викладач отримує роль куратора")
    void groupCuratorGetsRole() throws Exception {
        mvc.perform(post("/admin/groups").with(as(ADMIN)).with(csrf())
                        .param("name", "4143").param("admissionYear", "2022").param("curatorId", "4"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(formLogin("/login").user("email", TEACHER).password("password123"))
                .andExpect(authenticated().withRoles("CURATOR", "TEACHER"));
    }

    @Test
    @DisplayName("ТС-09. Адміністратор додає студента в групу, а після блокування той не може увійти")
    void adminAddsAndBlocksStudent() throws Exception {
        mvc.perform(post("/admin/groups/1/students").with(as(ADMIN)).with(csrf())
                        .param("email", "new.student@stud.nuos.edu.ua").param("password", "secret1")
                        .param("lastName", "Студенко").param("firstName", "Ольга"))
                .andExpect(flash().attribute("successMessage", "Студента додано"));
        mvc.perform(formLogin("/login").user("email", "new.student@stud.nuos.edu.ua").password("secret1"))
                .andExpect(authenticated().withRoles("STUDENT"));

        Long id = studentRepository.findByUserId(userId("new.student@stud.nuos.edu.ua")).orElseThrow().getId();
        mvc.perform(post("/admin/students/" + id + "/toggle-active").with(as(ADMIN)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        mvc.perform(formLogin("/login").user("email", "new.student@stud.nuos.edu.ua").password("secret1"))
                .andExpect(unauthenticated());
    }

    @Test
    @DisplayName("ТС-10. Новий староста групи — попередній втрачає позначку")
    void adminChangesHeadman() throws Exception {
        mvc.perform(post("/admin/students/2/headman").with(as(ADMIN)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(studentRepository.findByGroupIdAndHeadmanTrue(1L))
                .extracting(s -> s.getId()).containsExactly(2L);
    }

    // ---------- періоди ----------

    @Test
    @DisplayName("ТС-11. Викладач відкриває курсовий період, ліміт дорівнює кількості студентів групи")
    void teacherOpensCourseworkPeriod() throws Exception {
        mvc.perform(post("/teacher/periods").with(as(TEACHER)).with(csrf())
                        .param("workType", "COURSEWORK").param("groupId", "3").param("title", "Курсова з ООП")
                        .param("academicYear", "2026/2027").param("startDate", "2026-12-01").param("endDate", "2026-12-20"))
                .andExpect(status().is3xxRedirection());
        var period = periodRepository.findByGroupIdOrderByStartDateDesc(3L).stream()
                .filter(p -> p.getTitle().equals("Курсова з ООП")).findFirst().orElseThrow();
        assertThat(period.getStatus()).isEqualTo(PeriodStatus.OPEN);
        assertThat(quotaRepository.findByPeriodIdAndTeacherId(period.getId(), 4L).orElseThrow().getMaxStudents())
                .isEqualTo(studentRepository.findByGroupIdOrderByUserLastNameAsc(3L).size());
    }

    @Test
    @DisplayName("ТС-12. Період ВКР може відкрити лише куратор своєї групи")
    void onlyCuratorOpensQualificationPeriod() throws Exception {
        mvc.perform(post("/teacher/periods").with(as(TEACHER)).with(csrf())
                        .param("workType", "QUALIFICATION").param("groupId", "1").param("title", "ВКР")
                        .param("academicYear", "2026/2027").param("startDate", "2026-12-01").param("endDate", "2027-01-20"))
                .andExpect(status().isForbidden());
    }

    // ---------- заявки ----------

    @Test
    @DisplayName("ТС-13. Студент подає заявку на тему зі списку")
    void studentSubmitsSelection() throws Exception {
        mvc.perform(post("/student/periods/1/selections").with(as(studentEmail(10))).with(csrf())
                        .param("mode", "LIST").param("topicId", "9"))
                .andExpect(flash().attribute("successMessage", "Заявку подано на розгляд"));
        assertThat(selectionRepository.existsByPeriodIdAndStudentIdAndStatus(1L, 10L, SelectionStatus.PENDING)).isTrue();
    }

    @Test
    @DisplayName("ТС-14. Друга заявка в тому ж періоді не приймається")
    void secondPendingSelectionIsRefused() throws Exception {
        // у студента 6 уже є заявка на розгляді в періоді 1
        mvc.perform(post("/student/periods/1/selections").with(as(studentEmail(6))).with(csrf())
                        .param("mode", "LIST").param("topicId", "9"))
                .andExpect(flash().attribute("errorMessage", "У вас уже є заявка на розгляді. Скасуйте її, щоб подати нову"));
        assertThat(selectionRepository.findByPeriodIdAndStudentIdAndStatus(1L, 6L, SelectionStatus.PENDING)).hasSize(1);
    }

    @Test
    @DisplayName("ТС-15. Заявку в закритому періоді подати не можна")
    void closedPeriodRefusesSelections() {
        assertThatThrownBy(() -> selectionService.submit(userId(studentEmail(10)), 5L, 6L, null, null))
                .hasMessage("Період розподілу не відкритий для подання заявок");
    }

    @Test
    @DisplayName("ТС-16. Студент скасовує свою заявку на розгляді")
    void studentCancelsSelection() throws Exception {
        Long selectionId = pendingId(1, 6);
        mvc.perform(post("/student/selections/" + selectionId + "/cancel").with(as(studentEmail(6))).with(csrf())
                        .param("periodId", "1"))
                .andExpect(flash().attribute("successMessage", "Заявку скасовано"));
        assertThat(selectionRepository.findById(selectionId)).isEmpty();
    }

    @Test
    @DisplayName("ТС-17. Викладач приймає заявку на курсову, і за студентом закріплюється робота")
    void teacherAcceptsSelection() throws Exception {
        mvc.perform(post("/teacher/periods/1/selections/" + pendingId(1, 6) + "/accept").with(as(TEACHER)).with(csrf()))
                .andExpect(flash().attribute("successMessage", "Заявку прийнято, студента закріплено"));
        assertThat(workRepository.existsByPeriodIdAndStudentId(1L, 6L)).isTrue();
    }

    @Test
    @DisplayName("ТС-18. Прийняти заявку понад ліміт місць не можна")
    void limitCannotBeExceeded() {
        // ліміт викладача в періоді 1 зменшуємо до кількості вже закріплених студентів (5)
        quotaRepository.findByPeriodIdAndTeacherId(1L, 4L).orElseThrow().setMaxStudents(5);
        Long selectionId = pendingId(1, 6);
        assertThatThrownBy(() -> selectionService.accept(userId(TEACHER), selectionId))
                .hasMessage("Неможливо прийняти заявку: місця керівника вичерпано");
        assertThat(workRepository.countByPeriodIdAndTeacherId(1L, 4L)).isEqualTo(5);
    }

    @Test
    @DisplayName("ТС-19. Заявки на ВКР розглядає куратор; заявки з темою стоять першими")
    void curatorDecidesQualificationSelections() throws Exception {
        var pending = selectionService.findPending(2L);
        assertThat(pending.get(pending.size() - 1).getTopic()).isNull();
        assertThat(pending.get(pending.size() - 1).getProposedTitle()).isNull();

        // студент 7 подав заявку до керівника Кравченко; сам керівник її не приймає, приймає куратор
        Long selectionId = pendingId(2, 7);
        assertThatThrownBy(() -> selectionService.accept(userId(SUPERVISOR), selectionId))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        mvc.perform(post("/teacher/periods/2/selections/" + selectionId + "/accept").with(as(CURATOR)).with(csrf()))
                .andExpect(flash().attribute("successMessage", "Заявку прийнято, студента закріплено"));
        assertThat(workRepository.findByPeriodIdAndStudentId(2L, 7L).orElseThrow().getTeacher().getId()).isEqualTo(6L);
    }

    @Test
    @DisplayName("ТС-20. Власна тема студента після прийняття стає темою викладача")
    void acceptedOwnTopicBecomesTopic() {
        // студент 8 запропонував власну тему в періоді 1
        var work = selectionService.accept(userId(TEACHER), pendingId(1, 8));
        assertThat(work.getTopic().getTitle()).isEqualTo("Вебзастосунок для пошуку попутників між містами");
        assertThat(work.getTopic().getProposedBy().getId()).isEqualTo(8L);
    }

    @Test
    @DisplayName("ТС-21. Викладач сам призначає тему студенту, який не подав заявку")
    void teacherAssignsTopicManually() throws Exception {
        mvc.perform(post("/teacher/periods/1/assign").with(as(TEACHER)).with(csrf())
                        .param("studentId", "10").param("newTopicTitle", "Вебсервіс обліку бібліотечного фонду"))
                .andExpect(flash().attribute("successMessage", "Студента закріплено"));
        var work = workRepository.findByPeriodIdAndStudentId(1L, 10L).orElseThrow();
        assertThat(work.getTeacher().getId()).isEqualTo(4L);
        assertThat(work.getTopic().getTitle()).isEqualTo("Вебсервіс обліку бібліотечного фонду");
    }

    @Test
    @DisplayName("ТС-22. Таблиця розподілу вивантажується у CSV і XLSX")
    void exportWorks() throws Exception {
        String csv = mvc.perform(get("/teacher/periods/1/export.csv").with(as(TEACHER)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(csv).contains("Студент;Група;Науковий керівник;Тема роботи;Стан").contains("4141");
        mvc.perform(get("/teacher/periods/1/export.xlsx").with(as(TEACHER)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"rozpodil-1.xlsx\""));
    }

    @Test
    @DisplayName("ТС-23. Усі сторінки кабінетів відкриваються для своїх ролей")
    void allPagesRender() throws Exception {
        String[][] pages = {
                {ADMIN, "/admin/teachers", "/admin/teachers/1", "/admin/groups", "/admin/groups/1"},
                {CURATOR, "/teacher/periods", "/teacher/periods/2", "/teacher/periods/2?tab=topics",
                        "/teacher/periods/2?tab=seats", "/teacher/periods/2?tab=table"},
                {TEACHER, "/teacher/periods", "/teacher/periods/1", "/teacher/periods/1?tab=topics",
                        "/teacher/periods/1?tab=table", "/teacher/periods/3?tab=requests"},
                {SUPERVISOR, "/teacher/periods"},
                {studentEmail(1), "/student", "/student/periods/1", "/student/periods/2", "/student/periods/5"},
                {studentEmail(2), "/student/periods/1", "/student/periods/2"},
        };
        for (String[] role : pages) {
            for (int i = 1; i < role.length; i++) {
                mvc.perform(get(role[i]).with(as(role[0]))).andExpect(status().isOk());
            }
        }
        mvc.perform(get("/login")).andExpect(status().isOk());
    }
}
