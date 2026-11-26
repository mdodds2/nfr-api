package org.dodds.nfrapi.invitations;

import lombok.RequiredArgsConstructor;
import org.dodds.nfrapi.common.TokenHasher;
import org.dodds.nfrapi.org.CreateInvitationRequest;
import org.dodds.nfrapi.org.OrgRepository;
import org.dodds.nfrapi.org.OrganizationNotFoundException;
import org.dodds.nfrapi.users.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

@RequiredArgsConstructor
@Service
@Transactional(readOnly = true)
public class InvitationService {

    private final InvitationMapper invitationMapper;
    private final InvitationRepository invitationRepository;
    private final OrgRepository orgRepository;
    private final TokenHasher tokenHasher;
    private final UserRepository userRepository;

    @Transactional
    public String createInvitation(CreateInvitationRequest request, String senderEmail) {
        if(! orgRepository.existsById(request.getOrgId())) {
            throw new OrganizationNotFoundException();
        }
        String token = tokenHasher.generateToken();
        var invitation = invitationMapper.toEntity(request);
        invitation.setEmail(request.getEmail().trim().toLowerCase(Locale.ROOT));
        invitation.setTokenHash(tokenHasher.hash(token));
        invitation.setStatus(InvitationStatus.PENDING);
        invitation.setExpiration(LocalDateTime.now().plusDays(7));
        invitation.setSenderEmail(senderEmail.trim().toLowerCase(Locale.ROOT));
        invitationRepository.save(invitation);
        return token;
    }

    public InvitationPreviewDto previewInvitation(String rawToken) {
        var invitation = requireValidInvitation(rawToken);
        var org = orgRepository.findById(invitation.getOrgId()).orElseThrow(OrganizationNotFoundException::new);
        var existingUser = userRepository.existsByEmail(invitation.getEmail());
        return new InvitationPreviewDto(
                org.getName(),
                invitation.getEmail(),
                invitation.getOrgRole(),
                invitation.getSenderEmail(),
                existingUser);
    }

    // step 4b, later:
    // @Transactional public void registerFromInvitation(RegisterInvitationRequest request)
    // @Transactional public void acceptInvitation(String rawToken, UUID userId, String userEmail)

    private Invitation requireValidInvitation(String rawToken) {
        var hashedToken = tokenHasher.hash(rawToken);
        var invitation = invitationRepository.findByTokenHash(hashedToken).orElseThrow(InvitationNotFoundException::new);
        if(invitation.getStatus() != InvitationStatus.PENDING || LocalDateTime.now().isAfter(invitation.getExpiration())) {
            throw new InvitationNotFoundException();
        }
        return invitation;
    }

}
