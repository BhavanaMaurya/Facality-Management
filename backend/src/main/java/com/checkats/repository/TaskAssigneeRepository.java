package com.checkats.repository;

import com.checkats.entity.TaskAssignee;
import com.checkats.entity.enums.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TaskAssigneeRepository extends JpaRepository<TaskAssignee, Long>, JpaSpecificationExecutor<TaskAssignee> {

    @EntityGraph(attributePaths = {"task", "task.createdBy", "user", "user.role", "user.department"})
    Optional<TaskAssignee> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"user", "user.role", "user.department"})
    List<TaskAssignee> findByTaskIdOrderByUserFullNameAsc(Long taskId);

    @Override
    @EntityGraph(attributePaths = {"task", "task.createdBy", "task.createdBy.role", "task.createdBy.department", "user"})
    Page<TaskAssignee> findAll(Specification<TaskAssignee> spec, Pageable pageable);

    boolean existsByTaskIdAndUserId(Long taskId, Long userId);

    /** Rows of [taskId, status, count]. */
    @Query("select a.task.id, a.status, count(a) from TaskAssignee a where a.task.id in :taskIds group by a.task.id, a.status")
    List<Object[]> countByTaskAndStatus(@Param("taskIds") Collection<Long> taskIds);

    /** Rows of [taskId, count] of open work past the due date. */
    @Query("""
            select a.task.id, count(a) from TaskAssignee a
            where a.task.id in :taskIds and a.status in :open and a.task.dueDate < :today
            group by a.task.id""")
    List<Object[]> countOverdueByTask(@Param("taskIds") Collection<Long> taskIds,
                                      @Param("open") Collection<TaskStatus> open, @Param("today") LocalDate today);

    /** Open work past its due date whose assignee has not been reminded yet. */
    @Query("""
            select a from TaskAssignee a join fetch a.task t join fetch a.user u
            where a.status in :open and t.dueDate < :today and a.overdueNotifiedAt is null and u.active = true""")
    List<TaskAssignee> findOverdueToRemind(@Param("open") Collection<TaskStatus> open, @Param("today") LocalDate today);

    long countByUserIdAndStatusIn(Long userId, Collection<TaskStatus> statuses);

    @Query("""
            select count(a) from TaskAssignee a
            where a.user.id = :userId and a.status in :open and a.task.dueDate < :today""")
    long countOverdueForUser(@Param("userId") Long userId, @Param("open") Collection<TaskStatus> open,
                             @Param("today") LocalDate today);

    @Query("""
            select count(a) from TaskAssignee a
            where a.user.id = :userId and a.status in :open and a.task.dueDate between :from and :to""")
    long countDueBetweenForUser(@Param("userId") Long userId, @Param("open") Collection<TaskStatus> open,
                                @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select count(a) from TaskAssignee a where a.task.createdBy.id = :userId and a.status = :status")
    long countForCreatorByStatus(@Param("userId") Long userId, @Param("status") TaskStatus status);

    @Query("""
            select count(a) from TaskAssignee a
            where a.task.createdBy.id = :userId and a.status in :open and a.task.dueDate < :today""")
    long countOverdueForCreator(@Param("userId") Long userId, @Param("open") Collection<TaskStatus> open,
                                @Param("today") LocalDate today);

    /** Bulk delete; the database cascades to the assignment's comments and files. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TaskAssignee a where a.id = :id")
    int deleteAssignment(@Param("id") Long id);
}
