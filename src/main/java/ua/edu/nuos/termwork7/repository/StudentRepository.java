package ua.edu.nuos.termwork7.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.nuos.termwork7.entity.*;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByUserId(Long userId);

    List<Student> findByGroupIdOrderByUserLastNameAsc(Long groupId);

    List<Student> findByGroupIdAndHeadmanTrue(Long groupId);
}
