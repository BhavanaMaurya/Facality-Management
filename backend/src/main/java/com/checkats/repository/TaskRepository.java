package com.checkats.repository;

import com.checkats.entity.Task;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    @EntityGraph(attributePaths = {"createdBy", "createdBy.role", "createdBy.department", "targetDepartment", "targetRole"})
    Optional<Task> findDetailedById(Long id);

    @Override
    @EntityGraph(attributePaths = {"createdBy", "createdBy.role", "createdBy.department", "targetDepartment", "targetRole"})
    Page<Task> findAll(Specification<Task> spec, Pageable pageable);

    /** Bulk delete; the database cascades to assignees, comments and attachments. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Task t where t.id = :id")
    int deleteTask(@Param("id") Long id);
}
