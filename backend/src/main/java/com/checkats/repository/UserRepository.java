package com.checkats.repository;

import com.checkats.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    @EntityGraph(attributePaths = {"role", "department"})
    Optional<User> findByMobile(String mobile);

    @EntityGraph(attributePaths = {"role", "department"})
    Optional<User> findDetailedById(Long id);

    @Override
    @EntityGraph(attributePaths = {"role", "department"})
    Page<User> findAll(Specification<User> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"role", "department"})
    List<User> findAll(Specification<User> spec, Sort sort);

    boolean existsByMobile(String mobile);

    boolean existsByMobileAndIdNot(String mobile, Long id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByDepartmentIdAndRoleIdAndActiveTrueAndIdNot(Long departmentId, Long roleId, Long id);

    boolean existsByDepartmentId(Long departmentId);

    long countByRoleId(Long roleId);

    boolean existsByRoleIdAndDepartmentIsNull(Long roleId);

    /** Departments that have more than one active user with the role. */
    @Query("""
            select u.department.id from User u
            where u.role.id = :roleId and u.active = true and u.department is not null
            group by u.department.id having count(u) > 1""")
    List<Long> findDepartmentsWithSeveralActiveHolders(@Param("roleId") Long roleId);

    /** Rows of [roleId, count]. */
    @Query("select u.role.id, count(u) from User u group by u.role.id")
    List<Object[]> countGroupedByRole();

    /** Rows of [departmentId, role category, count]. */
    @Query("""
            select u.department.id, u.role.category, count(u) from User u
            where u.department is not null
            group by u.department.id, u.role.category""")
    List<Object[]> countGroupedByDepartmentAndCategory();

    List<User> findByActiveTrueAndRoleIdIn(Collection<Long> roleIds);

    List<User> findByActiveTrueAndRoleIdInAndDepartmentId(Collection<Long> roleIds, Long departmentId);

    /** Active holders of one-per-department roles, highest rank first: the first one per department is its head (HOD). */
    @Query("""
            select u from User u join fetch u.role r join fetch u.department
            where u.active = true and r.onePerDepartment = true
            order by r.level, u.id""")
    List<User> findDepartmentHeads();
}
