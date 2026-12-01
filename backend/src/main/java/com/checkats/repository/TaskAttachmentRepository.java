package com.checkats.repository;

import com.checkats.entity.TaskAttachment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TaskAttachmentRepository extends JpaRepository<TaskAttachment, Long> {

    @EntityGraph(attributePaths = {"uploadedBy"})
    List<TaskAttachment> findByTaskIdOrderByCreatedAtAscIdAsc(Long taskId);

    @EntityGraph(attributePaths = {"task", "assignee", "uploadedBy"})
    Optional<TaskAttachment> findDetailedById(Long id);

    long countByTaskIdAndAssigneeIsNull(Long taskId);

    long countByAssigneeId(Long assigneeId);
}
