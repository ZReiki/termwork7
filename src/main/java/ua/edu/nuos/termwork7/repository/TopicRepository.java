package ua.edu.nuos.termwork7.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.nuos.termwork7.entity.*;

import java.util.List;

public interface TopicRepository extends JpaRepository<Topic, Long> {

    List<Topic> findByPeriodIdOrderByIdAsc(Long periodId);

    List<Topic> findByPeriodIdAndStatusOrderByTitleAsc(Long periodId, TopicStatus status);
}
