package ua.edu.nuos.termwork7.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.edu.nuos.termwork7.entity.*;
import ua.edu.nuos.termwork7.repository.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Заявки студентів: подання, скасування, розгляд власником періоду
 * (курсова — викладач, ВКР — куратор групи).
 * Тут перевіряються головні правила розподілу: ліміт місць, одна заявка на розгляді, одна тема на студента.
 */
@Service
public class SelectionService {

    private final DistributionPeriodRepository periodRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final TopicRepository topicRepository;
    private final SelectionRepository selectionRepository;
    private final TeacherQuotaRepository quotaRepository;
    private final WorkRepository workRepository;
    private final PeriodService periodService;

    public SelectionService(DistributionPeriodRepository periodRepository, StudentRepository studentRepository,
                            TeacherRepository teacherRepository, TopicRepository topicRepository,
                            SelectionRepository selectionRepository, TeacherQuotaRepository quotaRepository,
                            WorkRepository workRepository, PeriodService periodService) {
        this.periodService = periodService;
        this.periodRepository = periodRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.topicRepository = topicRepository;
        this.selectionRepository = selectionRepository;
        this.quotaRepository = quotaRepository;
        this.workRepository = workRepository;
    }

    // ---------- студент ----------

    public Student currentStudent(Long userId) {
        return studentRepository.findByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Профіль студента не знайдено"));
    }

    public List<Selection> findStudentSelections(Long periodId, Long studentId) {
        return selectionRepository.findByPeriodIdAndStudentIdOrderByCreatedAtDesc(periodId, studentId);
    }

    public Optional<Work> findStudentWork(Long periodId, Long studentId) {
        return workRepository.findByPeriodIdAndStudentId(periodId, studentId);
    }

    /** Короткий стан студента в періоді для списку на головній сторінці. */
    public String studentState(Long periodId, Long studentId) {
        if (workRepository.existsByPeriodIdAndStudentId(periodId, studentId)) {
            return "закріплено";
        }
        if (selectionRepository.existsByPeriodIdAndStudentIdAndStatus(periodId, studentId, SelectionStatus.PENDING)) {
            return "заявка на розгляді";
        }
        return findStudentSelections(periodId, studentId).isEmpty() ? "заявку не подано" : "заявку відхилено";
    }

    /**
     * Подання заявки. Три варіанти: тема зі списку (topicId), власна тема (proposedTitle)
     * або лише керівник (обидва поля порожні, тема узгоджується пізніше).
     */
    @Transactional
    public Selection submit(Long userId, Long periodId, Long teacherId, Long topicId, String proposedTitle) {
        Student student = currentStudent(userId);
        DistributionPeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Період розподілу не знайдено"));

        if (!student.getGroup().getId().equals(period.getGroup().getId())) {
            throw new AccessDeniedException("Період відкрито для іншої групи");
        }
        if (period.getStatus() != PeriodStatus.OPEN) {
            throw new IllegalStateException("Період розподілу не відкритий для подання заявок");
        }
        if (workRepository.existsByPeriodIdAndStudentId(periodId, student.getId())) {
            throw new IllegalStateException("За вами вже закріплено роботу в цьому періоді");
        }
        if (selectionRepository.existsByPeriodIdAndStudentIdAndStatus(periodId, student.getId(), SelectionStatus.PENDING)) {
            throw new IllegalStateException("У вас уже є заявка на розгляді. Скасуйте її, щоб подати нову");
        }

        Topic topic = null;
        if (topicId != null) {
            topic = topicRepository.findById(topicId)
                    .orElseThrow(() -> new IllegalArgumentException("Тему не знайдено"));
            if (!topic.getPeriod().getId().equals(periodId) || topic.getStatus() != TopicStatus.ACTIVE) {
                throw new IllegalStateException("Обрана тема недоступна");
            }
            if (workRepository.existsByTopicId(topicId)) {
                throw new IllegalStateException("Цю тему вже закріплено за іншим студентом");
            }
            teacherId = topic.getTeacher().getId(); // керівник визначається темою
        }
        if (teacherId == null && period.getWorkType() == WorkType.COURSEWORK) {
            // у курсовій один керівник — викладач, який відкрив період
            teacherId = quotaRepository.findByPeriodId(periodId).stream()
                    .map(q -> q.getTeacher().getId()).findFirst().orElse(null);
        }
        if (teacherId == null) {
            throw new IllegalArgumentException("Оберіть наукового керівника або тему");
        }

        TeacherQuota quota = quotaRepository.findByPeriodIdAndTeacherId(periodId, teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Обраний викладач не бере участі в цьому періоді"));
        if (workRepository.countByPeriodIdAndTeacherId(periodId, teacherId) >= quota.getMaxStudents()) {
            throw new IllegalStateException("Ліміт місць у обраного викладача вичерпано");
        }

        String title = UserService.blankToNull(proposedTitle);
        if (period.getWorkType() == WorkType.COURSEWORK && topic == null && title == null) {
            throw new IllegalArgumentException("Для курсової оберіть тему зі списку або запропонуйте свою");
        }
        if (topic == null && title != null && title.length() < 10) {
            throw new IllegalArgumentException("Назва власної теми має містити щонайменше 10 символів");
        }

        Selection selection = new Selection();
        selection.setPeriod(period);
        selection.setStudent(student);
        selection.setTeacher(quota.getTeacher());
        selection.setTopic(topic);
        selection.setProposedTitle(topic == null ? title : null);
        selection.setStatus(SelectionStatus.PENDING);
        return selectionRepository.save(selection);
    }

    /** Студент скасовує свою заявку, поки її не розглянули. Запис видаляється. */
    @Transactional
    public void cancel(Long userId, Long selectionId) {
        Student student = currentStudent(userId);
        Selection selection = selectionRepository.findById(selectionId)
                .orElseThrow(() -> new IllegalArgumentException("Заявку не знайдено"));
        if (!selection.getStudent().getId().equals(student.getId())) {
            throw new AccessDeniedException("Це заявка іншого студента");
        }
        if (selection.getStatus() != SelectionStatus.PENDING) {
            throw new IllegalStateException("Скасувати можна лише заявку на розгляді");
        }
        if (selection.getPeriod().getStatus() != PeriodStatus.OPEN) {
            throw new IllegalStateException("Період розподілу вже закрито");
        }
        selectionRepository.delete(selection);
    }

    // ---------- власник періоду ----------

    /** Заявки періоду на розгляді. Спершу ті, де студент уже вказав тему, потім решта (за часом подання). */
    public List<Selection> findPending(Long periodId) {
        List<Selection> list = new ArrayList<>(
                selectionRepository.findByPeriodIdAndStatusOrderByCreatedAtAsc(periodId, SelectionStatus.PENDING));
        list.sort(Comparator.comparing((Selection s) -> s.getTopic() == null && s.getProposedTitle() == null));
        return list;
    }

    public List<Work> findTeacherWorks(Long teacherUserId) {
        return workRepository.findByTeacherIdOrderByAssignedAtDesc(currentTeacher(teacherUserId).getId());
    }

    /**
     * Прийняття заявки власником періоду. Ліміт перевіряється тут, у транзакції з блокуванням рядка ліміту,
     * тому навіть два одночасні прийняття не перевищать кількість місць.
     */
    @Transactional
    public Work accept(Long userId, Long selectionId) {
        Selection selection = findPendingToDecide(userId, selectionId);
        Teacher teacher = selection.getTeacher();
        Long periodId = selection.getPeriod().getId();
        Long studentId = selection.getStudent().getId();

        TeacherQuota quota = quotaRepository.findForUpdate(periodId, teacher.getId())
                .orElseThrow(() -> new IllegalStateException("У керівника немає місць у цьому періоді"));
        if (workRepository.countByPeriodIdAndTeacherId(periodId, teacher.getId()) >= quota.getMaxStudents()) {
            throw new IllegalStateException("Неможливо прийняти заявку: місця керівника вичерпано");
        }
        if (workRepository.existsByPeriodIdAndStudentId(periodId, studentId)) {
            throw new IllegalStateException("За студентом уже закріплено роботу в цьому періоді");
        }

        // власна тема студента після схвалення стає звичайною темою керівника
        Topic topic = selection.getTopic();
        if (topic == null && selection.getProposedTitle() != null) {
            topic = new Topic();
            topic.setPeriod(selection.getPeriod());
            topic.setTeacher(teacher);
            topic.setProposedBy(selection.getStudent());
            topic.setTitle(selection.getProposedTitle());
            topic.setStatus(TopicStatus.ACTIVE);
            topic = topicRepository.save(topic);
            selection.setTopic(topic);
        }
        if (topic != null && workRepository.existsByTopicId(topic.getId())) {
            throw new IllegalStateException("Цю тему вже закріплено за іншим студентом");
        }

        selection.setStatus(SelectionStatus.ACCEPTED);
        selection.setDecidedAt(LocalDateTime.now());

        Work work = new Work();
        work.setPeriod(selection.getPeriod());
        work.setStudent(selection.getStudent());
        work.setTeacher(teacher);
        work.setTopic(topic);
        work.setSelection(selection);
        work.setStatus(WorkStatus.ASSIGNED);
        return workRepository.save(work);
    }

    @Transactional
    public void reject(Long userId, Long selectionId, String reason) {
        Selection selection = findPendingToDecide(userId, selectionId);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Вкажіть причину відмови");
        }
        selection.setStatus(SelectionStatus.REJECTED);
        selection.setRejectionReason(reason.trim());
        selection.setDecidedAt(LocalDateTime.now());
    }

    /** Заявку розглядає лише власник періоду: викладач для курсової, куратор групи для ВКР. */
    private Selection findPendingToDecide(Long userId, Long selectionId) {
        Selection selection = selectionRepository.findById(selectionId)
                .orElseThrow(() -> new IllegalArgumentException("Заявку не знайдено"));
        periodService.findManagedPeriod(userId, selection.getPeriod().getId());
        if (selection.getStatus() != SelectionStatus.PENDING) {
            throw new IllegalStateException("Заявку вже розглянуто");
        }
        return selection;
    }

    private Teacher currentTeacher(Long userId) {
        return teacherRepository.findByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Профіль викладача не знайдено"));
    }
}
