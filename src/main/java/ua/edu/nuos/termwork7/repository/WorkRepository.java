package ua.edu.nuos.termwork7.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.nuos.termwork7.entity.Work;
import java.util.List;

public interface WorkRepository extends JpaRepository<Work, Long> {
    boolean existsByPeriodIdAndStudentId(Long periodId, Long studentId);
    boolean existsByTopicId(Long topicId);
    long countByPeriodIdAndTeacherId(Long periodId, Long teacherId);
    List<Work> findByPeriodId(Long periodId);
    List<Work> findByPeriodIdAndTeacherId(Long periodId, Long teacherId);
}
