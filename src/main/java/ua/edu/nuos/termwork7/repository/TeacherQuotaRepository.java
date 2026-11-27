package ua.edu.nuos.termwork7.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import ua.edu.nuos.termwork7.entity.TeacherQuota;

import java.util.List;
import java.util.Optional;

public interface TeacherQuotaRepository extends JpaRepository<TeacherQuota, Long> {

    List<TeacherQuota> findByPeriodId(Long periodId);

    List<TeacherQuota> findByTeacherId(Long teacherId);

    Optional<TeacherQuota> findByPeriodIdAndTeacherId(Long periodId, Long teacherId);

    /**
     * Те саме, але з блокуванням рядка до кінця транзакції (select ... for update).
     * Два викладачі чи два запити не зможуть одночасно зайняти останнє місце.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from TeacherQuota q where q.period.id = :periodId and q.teacher.id = :teacherId")
    Optional<TeacherQuota> findForUpdate(Long periodId, Long teacherId);
}
