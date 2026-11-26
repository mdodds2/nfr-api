package org.dodds.nfrapi.invitations;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.dodds.nfrapi.org.OrgRole;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvitationDto {
    private UUID id;
    private UUID orgId;
    private String email;
    private OrgRole orgRole;
    private LocalDateTime expiration;
    private InvitationStatus status;
    private String senderEmail;
}
