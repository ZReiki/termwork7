package ua.edu.nuos.termwork7.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.edu.nuos.termwork7.entity.*;
import ua.edu.nuos.termwork7.repository.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Періоди розподілу: створення, закриття, теми, місця керівників, таблиця розподілу.
 * Власник періоду: для курсової — викладач, який його відкрив; для ВКР — куратор групи.
 */
@Service
public class PeriodService {

    /** Рядок таблиці розподілу: один студент групи і його стан у періоді. */
    public record DistributionRow(Student student, Teacher teacher, Topic topic, String state) {
    }

    /** Місця викладача в періоді разом із кількістю зайнятих. */
    public record QuotaInfo(TeacherQuota quota, long taken) {
        public long free() {
            return Math.max(0, quota.getMaxStudents() - taken);
        }
    }

    private final DistributionPeriodRepository periodRepository;
    private final AcademicGroupRepository groupRepository;
    private final TeacherRepository teacherRepository;
    private final TeacherQuotaRepository quotaRepository;
    private final TopicRepository topicRepository;
    private final StudentRepository studentRepository;
    private final SelectionRepository selectionRepository;
    private final WorkRepository workRepository;

    public PeriodService(DistributionPeriodRepository periodRepository, AcademicGroupRepository groupRepository,
                         TeacherRepository teacherRepository, TeacherQuotaRepository quotaRepository,
                         TopicRepository topicRepository, StudentRepository studentRepository,
                         SelectionRepository selectionRepository, WorkRepository workRepository) {
        this.periodRepository = periodRepository;
        this.groupRepository = groupRepository;
        this.teacherRepository = teacherRepository;
        this.quotaRepository = quotaRepository;
        this.topicRepository = topicRepository;
        this.studentRepository = studentRepository;
        this.selectionRepository = selectionRepository;
        this.workRepository = workRepository;
    }

    // ---------- читання ----------

    public DistributionPeriod findPeriod(Long periodId) {
        return periodRepository.findById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Період розподілу не знайдено"));
    }

    public List<DistributionPeriod> findGroupPeriods(Long groupId) {
        return periodRepository.findByGroupIdOrderByStartDateDesc(groupId);
    }

    /** Періоди, якими керує викладач: свої курсові та ВКР груп, де він куратор. */
    public List<DistributionPeriod> findManagedPeriods(Long userId) {
        return periodRepository.findAll().stream()
                .filter(p -> canManage(p, userId))
                .sorted((a, b) -> b.getStartDate().compareTo(a.getStartDate()))
                .toList();
    }

    /** Місця всіх керівників періоду з кількістю вільних. */
    public List<QuotaInfo> findQuotas(Long periodId) {
        return quotaRepository.findByPeriodId(periodId).stream()
                .map(q -> new QuotaInfo(q, workRepository.countByPeriodIdAndTeacherId(periodId, q.getTeacher().getId())))
                .toList();
    }

    public List<Topic> findTopics(Long periodId) {
        return topicRepository.findByPeriodIdOrderByIdAsc(periodId);
    }

    /** Активні теми періоду, які ще ні за ким не закріплені. */
    public List<Topic> findFreeTopics(Long periodId) {
        return topicRepository.findByPeriodIdAndStatusOrderByTitleAsc(periodId, TopicStatus.ACTIVE).stream()
                .filter(t -> !workRepository.existsByTopicId(t.getId()))
                .toList();
    }

    /** Таблиця розподілу: усі студенти групи, їхні керівники й теми. */
    public List<DistributionRow> buildDistribution(Long periodId) {
        DistributionPeriod period = findPeriod(periodId);
        List<DistributionRow> rows = new ArrayList<>();
        for (Student student : studentRepository.findByGroupIdOrderByUserLastNameAsc(period.getGroup().getId())) {
            Optional<Work> work = workRepository.findByPeriodIdAndStudentId(periodId, student.getId());
            if (work.isPresent()) {
                rows.add(new DistributionRow(student, work.get().getTeacher(), work.get().getTopic(), "закріплено"));
            } else if (selectionRepository.existsByPeriodIdAndStudentIdAndStatus(periodId, student.getId(),
                    SelectionStatus.PENDING)) {
                rows.add(new DistributionRow(student, null, null, "заявка на розгляді"));
            } else {
                rows.add(new DistributionRow(student, null, null, "не обрано"));
            }
        }
        return rows;
    }

    /**
     * Чи є користувач власником періоду.
     * Курсова: викладач, який відкрив період (у нього єдиний ліміт місць у періоді).
     * ВКР: куратор групи.
     */
    public boolean canManage(DistributionPeriod period, Long userId) {
        Optional<Teacher> teacher = teacherRepository.findByUserId(userId);
        if (teacher.isEmpty()) {
            return false;
        }
        if (period.getWorkType() == WorkType.QUALIFICATION) {
            return period.getGroup().getCurator().getId().equals(teacher.get().getId());
        }
        return quotaRepository.findByPeriodIdAndTeacherId(period.getId(), teacher.get().getId()).isPresent();
    }

    /** Період, який може відкрити лише його власник. Для інших — сторінка 403. */
    public DistributionPeriod findManagedPeriod(Long userId, Long periodId) {
        DistributionPeriod period = findPeriod(periodId);
        if (!canManage(period, userId)) {
            throw new AccessDeniedException("Керувати цим періодом може лише його власник");
        }
        return period;
    }

    // ---------- зміни ----------

    /**
     * Створення періоду. Період одразу відкритий.
     * Курсову може відкрити будь-який викладач для будь-якої групи; ліміт місць програма ставить сама
     * (кількість студентів групи). ВКР відкриває лише куратор для своєї групи, місця керівників він задає потім.
     */
    @Transactional
    public DistributionPeriod createPeriod(Long userId, Long groupId, WorkType type, String title,
                                           String academicYear, LocalDateTime start, LocalDateTime end) {
        Teacher teacher = currentTeacher(userId);
        AcademicGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("Групу не знайдено"));
        if (title == null || title.isBlank() || academicYear == null || academicYear.isBlank()
                || start == null || end == null) {
            throw new IllegalArgumentException("Заповніть назву, навчальний рік і дати періоду");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Дата завершення має бути пізніше дати початку");
        }
        if (type == WorkType.QUALIFICATION) {
            if (!group.getCurator().getId().equals(teacher.getId())) {
                throw new AccessDeniedException("Період ВКР відкриває лише куратор цієї групи");
            }
            if (periodRepository.existsByGroupIdAndWorkTypeAndStatus(groupId, type, PeriodStatus.OPEN)) {
                throw new IllegalStateException("У групи вже є відкритий період ВКР");
            }
        }

        DistributionPeriod period = new DistributionPeriod();
        period.setGroup(group);
        period.setWorkType(type);
        period.setTitle(title.trim());
        period.setAcademicYear(academicYear.trim());
        period.setStartDate(start);
        period.setEndDate(end);
        period.setStatus(PeriodStatus.OPEN);
        periodRepository.save(period);

        if (type == WorkType.COURSEWORK) {
            int groupSize = studentRepository.findByGroupIdOrderByUserLastNameAsc(groupId).size();
            saveQuota(period, teacher, Math.max(1, groupSize));
        }
        return period;
    }

    /** Закриття періоду. Заявки, які ще на розгляді, автоматично відхиляються. */
    @Transactional
    public void closePeriod(Long userId, Long periodId) {
        DistributionPeriod period = findManagedPeriod(userId, periodId);
        if (period.getStatus() != PeriodStatus.OPEN) {
            throw new IllegalStateException("Період уже закрито");
        }
        period.setStatus(PeriodStatus.CLOSED);
        for (Selection selection : selectionRepository.findByPeriodIdAndStatus(periodId, SelectionStatus.PENDING)) {
            selection.setStatus(SelectionStatus.REJECTED);
            selection.setRejectionReason("Період розподілу закрито");
            selection.setDecidedAt(LocalDateTime.now());
        }
    }

    /** Куратор задає (або змінює) кількість місць викладача у періоді ВКР. */
    @Transactional
    public void setQuota(Long userId, Long periodId, Long teacherId, Integer maxStudents) {
        DistributionPeriod period = findManagedPeriod(userId, periodId);
        if (period.getWorkType() != WorkType.QUALIFICATION) {
            throw new IllegalStateException("Місця керівників задаються лише для ВКР");
        }
        checkOpen(period);
        checkLimit(maxStudents);
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Викладача не знайдено"));
        Optional<TeacherQuota> existing = quotaRepository.findByPeriodIdAndTeacherId(periodId, teacherId);
        if (existing.isPresent()) {
            long taken = workRepository.countByPeriodIdAndTeacherId(periodId, teacherId);
            if (maxStudents < taken) {
                throw new IllegalArgumentException("Місць не може бути менше, ніж уже закріплено студентів (" + taken + ")");
            }
            existing.get().setMaxStudents(maxStudents);
        } else {
            saveQuota(period, teacher, maxStudents);
        }
    }

    /**
     * Власник періоду додає тему. У курсовій тема належить самому викладачу,
     * у ВКР куратор обирає керівника, до якого належить тема.
     */
    @Transactional
    public Topic addTopic(Long userId, Long periodId, Long teacherId, String title, String description) {
        DistributionPeriod period = findManagedPeriod(userId, periodId);
        checkOpen(period);
        checkTitle(title);
        if (period.getWorkType() == WorkType.COURSEWORK || teacherId == null) {
            teacherId = currentTeacher(userId).getId();
        }
        TeacherQuota quota = quotaRepository.findByPeriodIdAndTeacherId(periodId, teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Спершу задайте цьому викладачу кількість місць"));
        Topic topic = new Topic();
        topic.setPeriod(period);
        topic.setTeacher(quota.getTeacher());
        topic.setTitle(title.trim());
        topic.setDescription(UserService.blankToNull(description));
        topic.setStatus(TopicStatus.ACTIVE);
        return topicRepository.save(topic);
    }

    /** Тему не видаляємо, а переносимо в архів: її вже могли обирати в заявках. */
    @Transactional
    public void archiveTopic(Long userId, Long topicId) {
        Topic topic = topicRepository.findById(topicId)
                .orElseThrow(() -> new IllegalArgumentException("Тему не знайдено"));
        findManagedPeriod(userId, topic.getPeriod().getId());
        if (workRepository.existsByTopicId(topicId)) {
            throw new IllegalStateException("Тему вже закріплено за студентом");
        }
        topic.setStatus(TopicStatus.ARCHIVED);
    }

    /**
     * Власник періоду сам закріплює студента, який не подав заявку.
     * Тему можна обрати зі списку вільних або вписати нову.
     * Для курсової керівник — сам викладач, для ВКР куратор обирає керівника.
     */
    @Transactional
    public Work assignManually(Long userId, Long periodId, Long studentId, Long teacherId,
                               Long topicId, String newTopicTitle) {
        DistributionPeriod period = findManagedPeriod(userId, periodId);
        if (period.getWorkType() == WorkType.COURSEWORK) {
            teacherId = currentTeacher(userId).getId();
        }
        if (teacherId == null) {
            throw new IllegalArgumentException("Оберіть керівника");
        }
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("Студента не знайдено"));
        if (!student.getGroup().getId().equals(period.getGroup().getId())) {
            throw new IllegalArgumentException("Студент не з групи цього періоду");
        }
        if (workRepository.existsByPeriodIdAndStudentId(periodId, studentId)) {
            throw new IllegalStateException("За студентом уже закріплено роботу в цьому періоді");
        }
        TeacherQuota quota = quotaRepository.findForUpdate(periodId, teacherId)
                .orElseThrow(() -> new IllegalArgumentException("У викладача немає місць у цьому періоді"));
        if (workRepository.countByPeriodIdAndTeacherId(periodId, teacherId) >= quota.getMaxStudents()) {
            throw new IllegalStateException("Місця викладача вичерпано");
        }

        Topic topic = null;
        if (topicId != null) {
            topic = topicRepository.findById(topicId)
                    .orElseThrow(() -> new IllegalArgumentException("Тему не знайдено"));
            if (!topic.getPeriod().getId().equals(periodId) || workRepository.existsByTopicId(topicId)) {
                throw new IllegalStateException("Ця тема недоступна");
            }
        } else if (UserService.blankToNull(newTopicTitle) != null) {
            checkTitle(newTopicTitle);
            topic = new Topic();
            topic.setPeriod(period);
            topic.setTeacher(quota.getTeacher());
            topic.setTitle(newTopicTitle.trim());
            topic.setStatus(TopicStatus.ACTIVE);
            topic = topicRepository.save(topic);
        }

        // заявки студента, які ще на розгляді, більше не потрібні
        for (Selection s : selectionRepository.findByPeriodIdAndStudentIdAndStatus(periodId, studentId,
                SelectionStatus.PENDING)) {
            s.setStatus(SelectionStatus.REJECTED);
            s.setRejectionReason("Студента закріплено вручну");
            s.setDecidedAt(LocalDateTime.now());
        }
        Work work = new Work();
        work.setPeriod(period);
        work.setStudent(student);
        work.setTeacher(quota.getTeacher());
        work.setTopic(topic);
        work.setStatus(WorkStatus.ASSIGNED);
        return workRepository.save(work);
    }

    // ---------- допоміжні методи ----------

    private void saveQuota(DistributionPeriod period, Teacher teacher, Integer maxStudents) {
        TeacherQuota quota = new TeacherQuota();
        quota.setPeriod(period);
        quota.setTeacher(teacher);
        quota.setMaxStudents(maxStudents);
        quotaRepository.save(quota);
    }

    private void checkOpen(DistributionPeriod period) {
        if (period.getStatus() != PeriodStatus.OPEN) {
            throw new IllegalStateException("Період закрито, змінювати його не можна");
        }
    }

    private void checkLimit(Integer maxStudents) {
        if (maxStudents == null || maxStudents < 1) {
            throw new IllegalArgumentException("Кількість місць має бути цілим числом не менше 1");
        }
    }

    static void checkTitle(String title) {
        if (title == null || title.trim().length() < 10) {
            throw new IllegalArgumentException("Назва теми має містити щонайменше 10 символів");
        }
    }

    private Teacher currentTeacher(Long userId) {
        return teacherRepository.findByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Профіль викладача не знайдено"));
    }
}
