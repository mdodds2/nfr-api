package org.dodds.nfrapi.org;

import org.dodds.nfrapi.invitations.InvitationDto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OrgRepository extends JpaRepository<Organization, UUID> {
}
