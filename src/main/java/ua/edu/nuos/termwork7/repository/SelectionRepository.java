package ua.edu.nuos.termwork7.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.nuos.termwork7.entity.*;

import java.util.List;

public interface SelectionRepository extends JpaRepository<Selection, Long> {

    List<Selection> findByPeriodIdAndStatusOrderByCreatedAtAsc(Long periodId, SelectionStatus status);

    List<Selection> findByPeriodIdAndStudentIdOrderByCreatedAtDesc(Long periodId, Long studentId);

    List<Selection> findByPeriodIdAndStudentIdAndStatus(Long periodId, Long studentId, SelectionStatus status);

    List<Selection> findByPeriodIdAndStatus(Long periodId, SelectionStatus status);

    /** Правило: у студента в періоді не більше однієї заявки на розгляді. */
    boolean existsByPeriodIdAndStudentIdAndStatus(Long periodId, Long studentId, SelectionStatus status);
}
