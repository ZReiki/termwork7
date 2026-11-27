package ua.edu.nuos.termwork7.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.nuos.termwork7.entity.*;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Integer> {

    Optional<Role> findByCode(String code);
}
