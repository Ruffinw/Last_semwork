package com.finwise.api.repository;

import com.finwise.api.domain.SpaceMember;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpaceMemberRepository extends JpaRepository<SpaceMember, UUID> {
    @EntityGraph(attributePaths = {"space", "space.owner", "user"})
    List<SpaceMember> findByUserEmailIgnoreCaseOrderByJoinedAtAsc(String email);

    @EntityGraph(attributePaths = {"space", "user"})
    Optional<SpaceMember> findBySpaceIdAndUserEmailIgnoreCase(UUID spaceId, String email);

    @EntityGraph(attributePaths = {"user"})
    List<SpaceMember> findBySpaceIdOrderByJoinedAtAsc(UUID spaceId);

    @EntityGraph(attributePaths = {"space", "space.owner", "user"})
    Optional<SpaceMember> findBySpaceIdAndUserId(UUID spaceId, UUID userId);

    boolean existsBySpaceIdAndUserId(UUID spaceId, UUID userId);

    long countBySpaceId(UUID spaceId);
}

