package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.domain.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * JPA repository for {@link UserRole} persistence.
 */
public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {

    List<UserRole> findByUserId(UUID userId);

    void deleteByUserId(UUID userId);
}
