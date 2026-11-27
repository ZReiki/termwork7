package ua.edu.nuos.termwork7.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.nuos.termwork7.entity.Selection;
import java.util.List;

public interface SelectionRepository extends JpaRepository<Selection, Long> {
    boolean existsByPeriodIdAndStudentIdAndStatus(Long periodId, Long studentId, String status);
    List<Selection> findByPeriodIdAndTeacherIdAndStatus(Long periodId, Long teacherId, String status);
    List<Selection> findByPeriodIdAndStudentIdAndStatusAndIdNot(
        Long periodId, Long studentId, String status, Long idNot
    );
}
