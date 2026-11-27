package ua.edu.nuos.termwork7.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ua.edu.nuos.termwork7.entity.TeacherQuota;
import java.util.Optional;

public interface TeacherQuotaRepository extends JpaRepository<TeacherQuota, Long> {

    Optional<TeacherQuota> findByPeriodIdAndTeacherId(Long periodId, Long teacherId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT q FROM TeacherQuota q WHERE q.period.id = :periodId AND q.teacher.id = :teacherId")
    Optional<TeacherQuota> findLockedByPeriodIdAndTeacherId(
        @Param("periodId") Long periodId,
        @Param("teacherId") Long teacherId
    );
}
