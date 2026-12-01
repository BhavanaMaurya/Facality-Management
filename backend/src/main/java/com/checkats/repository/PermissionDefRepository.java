package com.checkats.repository;

import com.checkats.entity.PermissionDef;
import com.checkats.entity.enums.Permission;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PermissionDefRepository extends JpaRepository<PermissionDef, Permission> {
}
