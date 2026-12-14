package org.dodds.nfrapi.invitations;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {
    Optional<Invitation> findByTokenHash(String tokenHash);
    List<Invitation> findByOrgIdAndStatus(UUID orgId, InvitationStatus status);
    Optional<Invitation> findByOrgIdAndEmailAndStatus(UUID orgId, String email, InvitationStatus status);
    Optional<Invitation> findByIdAndOrgId(UUID id, UUID orgId);
}
