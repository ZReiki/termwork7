package ua.edu.nuos.termwork7.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.nuos.termwork7.entity.*;

import java.util.List;

public interface DistributionPeriodRepository extends JpaRepository<DistributionPeriod, Long> {

    List<DistributionPeriod> findByGroupIdOrderByStartDateDesc(Long groupId);

    List<DistributionPeriod> findByGroupIdAndStatusOrderByStartDateDesc(Long groupId, PeriodStatus status);

    /** Правило: у групи не більше одного відкритого періоду кожного типу. */
    boolean existsByGroupIdAndWorkTypeAndStatus(Long groupId, WorkType workType, PeriodStatus status);
}
