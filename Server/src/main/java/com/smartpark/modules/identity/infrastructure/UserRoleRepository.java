package com.smartpark.modules.identity.infrastructure;

import com.smartpark.modules.identity.domain.UserRoleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface UserRoleRepository extends JpaRepository<UserRoleEntity, UUID> {
    List<UserRoleEntity> findByUserIdAndStatus(UUID userId, String status);
}
