package com.checkats.repository;

import com.checkats.entity.LeaveType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LeaveTypeRepository extends JpaRepository<LeaveType, Long> {

    @Override
    @EntityGraph(attributePaths = "quotas")
    List<LeaveType> findAll(Sort sort);

    @EntityGraph(attributePaths = "quotas")
    List<LeaveType> findByActive(boolean active, Sort sort);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
