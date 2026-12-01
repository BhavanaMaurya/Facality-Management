package com.checkats.repository;

import com.checkats.entity.Role;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findFirstBySystemTrue();

    List<Role> findByActive(boolean active, Sort sort);

    /** Roles that may be assigned by someone of the given level. */
    List<Role> findByActiveTrueAndSystemFalseAndLevelGreaterThanOrderByLevelAscNameAsc(int level);

    /** Roles ranked above the given level; holders of inactive roles keep their permissions. */
    List<Role> findByLevelLessThan(int level);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
