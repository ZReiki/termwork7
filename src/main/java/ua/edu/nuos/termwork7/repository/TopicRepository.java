package ua.edu.nuos.termwork7.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.nuos.termwork7.entity.Topic;
import java.util.List;

public interface TopicRepository extends JpaRepository<Topic, Long> {
    List<Topic> findByPeriodIdAndTeacherId(Long periodId, Long teacherId);
    List<Topic> findByPeriodIdAndStatus(Long periodId, String status);
}
