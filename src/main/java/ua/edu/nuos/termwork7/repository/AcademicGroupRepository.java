package ua.edu.nuos.termwork7.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.nuos.termwork7.entity.AcademicGroup;
import java.util.List;

public interface AcademicGroupRepository extends JpaRepository<AcademicGroup, Long> {
    List<AcademicGroup> findByCuratorId(Long curatorTeacherId);
}
