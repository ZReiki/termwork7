package ua.edu.nuos.termwork7.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.nuos.termwork7.entity.*;

import java.util.List;
import java.util.Optional;

public interface WorkRepository extends JpaRepository<Work, Long> {

    List<Work> findByPeriodId(Long periodId);

    List<Work> findByTeacherIdOrderByAssignedAtDesc(Long teacherId);

    Optional<Work> findByPeriodIdAndStudentId(Long periodId, Long studentId);

    /** Скільки студентів уже закріплено за викладачем у періоді (для перевірки ліміту). */
    long countByPeriodIdAndTeacherId(Long periodId, Long teacherId);

    boolean existsByPeriodIdAndStudentId(Long periodId, Long studentId);

    boolean existsByTopicId(Long topicId);

    boolean existsByStudentId(Long studentId);
}
