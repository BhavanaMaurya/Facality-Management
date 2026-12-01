package com.checkats.repository;

import com.checkats.entity.TaskComment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    @EntityGraph(attributePaths = {"author"})
    List<TaskComment> findByAssigneeIdOrderByCreatedAtAscIdAsc(Long assigneeId);

    /** Rows of [assigneeId, number of comments (status changes excluded)]. */
    @Query("""
            select c.assignee.id, count(c) from TaskComment c
            where c.assignee.id in :assigneeIds and c.status is null group by c.assignee.id""")
    List<Object[]> countCommentsByAssignee(@Param("assigneeIds") Collection<Long> assigneeIds);
}
