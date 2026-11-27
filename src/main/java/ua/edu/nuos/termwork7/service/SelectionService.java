package ua.edu.nuos.termwork7.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.edu.nuos.termwork7.entity.*;
import ua.edu.nuos.termwork7.enums.*;
import ua.edu.nuos.termwork7.repository.*;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class SelectionService {

    private final DistributionPeriodRepository periodRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final TopicRepository topicRepository;
    private final SelectionRepository selectionRepository;
    private final TeacherQuotaRepository quotaRepository;
    private final WorkRepository workRepository;

    public SelectionService(
        DistributionPeriodRepository periodRepository,
        StudentRepository studentRepository,
        TeacherRepository teacherRepository,
        TopicRepository topicRepository,
        SelectionRepository selectionRepository,
        TeacherQuotaRepository quotaRepository,
        WorkRepository workRepository
    ) {
        this.periodRepository = periodRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.topicRepository = topicRepository;
        this.selectionRepository = selectionRepository;
        this.quotaRepository = quotaRepository;
        this.workRepository = workRepository;
    }

    @PreAuthorize("hasRole('STUDENT')")
    @Transactional
    public Selection submitSelection(Long userId, Long periodId, Long teacherId, Long topicId, String proposedTitle) {
        Student student = studentRepository.findByUserId(userId)
            .orElseThrow(() -> new IllegalStateException("Профіль студента не знайдено"));

        DistributionPeriod period = periodRepository.findById(periodId)
            .orElseThrow(() -> new IllegalArgumentException("Період розподілу не знайдено"));

        if (!PeriodStatus.OPEN.name().equalsIgnoreCase(period.getStatus())) {
            throw new IllegalStateException("Період розподілу не відкритий для подання заявок");
        }

        if (!student.getGroup().getId().equals(period.getGroup().getId())) {
            throw new AccessDeniedException("Період відкрито для іншої академічної групи");
        }

        if (workRepository.existsByPeriodIdAndStudentId(periodId, student.getId())) {
            throw new IllegalStateException("За вами вже закріплено роботу в цьому періоді");
        }

        if (selectionRepository.existsByPeriodIdAndStudentIdAndStatus(periodId, student.getId(), SelectionStatus.PENDING.name())) {
            throw new IllegalStateException("У вас уже є активна заявка на розгляді в цьому періоді");
        }

        Teacher teacher = teacherRepository.findById(teacherId)
            .orElseThrow(() -> new IllegalArgumentException("Викладача не знайдено"));

        Topic topic = null;
        String cleanProposedTitle = (proposedTitle != null && !proposedTitle.isBlank()) ? proposedTitle.trim() : null;

        if (topicId != null) {
            topic = topicRepository.findById(topicId)
                .orElseThrow(() -> new IllegalArgumentException("Тему не знайдено"));

            if (!topic.getPeriod().getId().equals(periodId) || !topic.getTeacher().getId().equals(teacherId)) {
                throw new IllegalArgumentException("Обрана тема не відповідає періоду або викладачу");
            }
            if (!TopicStatus.ACTIVE.name().equalsIgnoreCase(topic.getStatus())) {
                throw new IllegalStateException("Обрана тема недоступна");
            }
            if (workRepository.existsByTopicId(topic.getId())) {
                throw new IllegalStateException("Обрану тему вже закріплено за іншим студентом");
            }
            cleanProposedTitle = null;
        }

        // Перевірка ліміту місць для кваліфікаційних робіт або заданої квоти
        quotaRepository.findByPeriodIdAndTeacherId(periodId, teacherId).ifPresent(quota -> {
            if (quota.getMaxStudents() != null) {
                long assignedCount = workRepository.countByPeriodIdAndTeacherId(periodId, teacherId);
                if (assignedCount >= quota.getMaxStudents()) {
                    throw new IllegalStateException("Ліміт місць у обраного викладача вичерпано");
                }
            }
        });

        Selection selection = new Selection();
        selection.setPeriod(period);
        selection.setStudent(student);
        selection.setTeacher(teacher);
        selection.setTopic(topic);
        selection.setProposedTitle(cleanProposedTitle);
        selection.setStatus(SelectionStatus.PENDING.name());

        return selectionRepository.save(selection);
    }

    @PreAuthorize("hasAnyRole('TEACHER', 'CURATOR')")
    @Transactional
    public Work acceptSelection(Long currentUserId, Long selectionId) {
        Teacher currentTeacher = teacherRepository.findByUserId(currentUserId)
            .orElseThrow(() -> new AccessDeniedException("Профіль викладача не знайдено"));

        Selection selection = selectionRepository.findById(selectionId)
            .orElseThrow(() -> new IllegalArgumentException("Заявку не знайдено"));

        if (!selection.getTeacher().getId().equals(currentTeacher.getId())) {
            throw new AccessDeniedException("Ви можете розглядати лише заявки, подані до вас");
        }

        if (!SelectionStatus.PENDING.name().equalsIgnoreCase(selection.getStatus())) {
            throw new IllegalStateException("Заявку вже опрацьовано");
        }

        Long periodId = selection.getPeriod().getId();
        Long teacherId = currentTeacher.getId();
        Long studentId = selection.getStudent().getId();

        // Блокуємо запис квоти викладача в періоді на час транзакції (SELECT ... FOR UPDATE)
        TeacherQuota quota = quotaRepository.findLockedByPeriodIdAndTeacherId(periodId, teacherId)
            .orElse(null);

        if (quota != null && quota.getMaxStudents() != null) {
            long assignedCount = workRepository.countByPeriodIdAndTeacherId(periodId, teacherId);
            if (assignedCount >= quota.getMaxStudents()) {
                throw new IllegalStateException("Неможливо прийняти заявку: вичерпано ліміт місць викладача");
            }
        }

        if (workRepository.existsByPeriodIdAndStudentId(periodId, studentId)) {
            throw new IllegalStateException("За студентом уже закріплено роботу в цьому періоді");
        }

        Topic topicToAssign = selection.getTopic();
        if (topicToAssign == null && selection.getProposedTitle() != null) {
            Topic createdTopic = new Topic();
            createdTopic.setPeriod(selection.getPeriod());
            createdTopic.setTeacher(currentTeacher);
            createdTopic.setProposedByStudent(selection.getStudent());
            createdTopic.setTitle(selection.getProposedTitle());
            createdTopic.setStatus(TopicStatus.ACTIVE.name());
            topicToAssign = topicRepository.save(createdTopic);
            selection.setTopic(topicToAssign);
        }

        if (topicToAssign != null && workRepository.existsByTopicId(topicToAssign.getId())) {
            throw new IllegalStateException("Цю тему вже закріплено за іншим студентом");
        }

        LocalDateTime now = LocalDateTime.now();
        selection.setStatus(SelectionStatus.ACCEPTED.name());
        selection.setDecidedAt(now);
        selectionRepository.save(selection);

        Work work = new Work();
        work.setPeriod(selection.getPeriod());
        work.setStudent(selection.getStudent());
        work.setTeacher(currentTeacher);
        work.setTopic(topicToAssign);
        work.setSelection(selection);
        work.setStatus(WorkStatus.ASSIGNED.name());
        work.setAssignedAt(now);
        Work savedWork = workRepository.save(work);

        // Відхиляємо інші очікуючі заявки цього ж студента в межах періоду
        List<Selection> otherPending = selectionRepository
            .findByPeriodIdAndStudentIdAndStatusAndIdNot(
                periodId, studentId, SelectionStatus.PENDING.name(), selection.getId()
            );
        for (Selection other : otherPending) {
            other.setStatus(SelectionStatus.REJECTED.name());
            other.setRejectionReason("Студента вже закріплено за іншою заявкою в цьому періоді");
            other.setDecidedAt(now);
        }
        selectionRepository.saveAll(otherPending);

        return savedWork;
    }

    @PreAuthorize("hasAnyRole('TEACHER', 'CURATOR')")
    @Transactional
    public void rejectSelection(Long currentUserId, Long selectionId, String reason) {
        Teacher currentTeacher = teacherRepository.findByUserId(currentUserId)
            .orElseThrow(() -> new AccessDeniedException("Профіль викладача не знайдено"));

        Selection selection = selectionRepository.findById(selectionId)
            .orElseThrow(() -> new IllegalArgumentException("Заявку не знайдено"));

        if (!selection.getTeacher().getId().equals(currentTeacher.getId())) {
            throw new AccessDeniedException("Ви можете відхиляти лише заявки, подані до вас");
        }

        if (!SelectionStatus.PENDING.name().equalsIgnoreCase(selection.getStatus())) {
            throw new IllegalStateException("Заявку вже опрацьовано");
        }

        selection.setStatus(SelectionStatus.REJECTED.name());
        selection.setRejectionReason(reason != null && !reason.isBlank() ? reason.trim() : "Причину не вказано");
        selection.setDecidedAt(LocalDateTime.now());
        selectionRepository.save(selection);
    }
}
