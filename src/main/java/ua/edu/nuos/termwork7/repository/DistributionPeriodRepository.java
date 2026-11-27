package ua.edu.nuos.termwork7.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.nuos.termwork7.entity.DistributionPeriod;
import java.util.List;

public interface DistributionPeriodRepository extends JpaRepository<DistributionPeriod, Long> {
    List<DistributionPeriod> findByGroupId(Long groupId);
}
