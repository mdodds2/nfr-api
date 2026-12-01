package org.dodds.nfrapi.invitations;

import lombok.RequiredArgsConstructor;
import org.dodds.nfrapi.common.TokenHasher;
import org.dodds.nfrapi.org.*;
import org.dodds.nfrapi.users.DuplicateUserException;
import org.dodds.nfrapi.users.Role;
import org.dodds.nfrapi.users.User;
import org.dodds.nfrapi.users.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RequiredArgsConstructor
@Service
@Transactional(readOnly = true)
public class InvitationService {

    private final InvitationMapper invitationMapper;
    private final InvitationRepository invitationRepository;
    private final OrgRepository orgRepository;
    private final TokenHasher tokenHasher;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final OrgMembershipRepository membershipRepository;
    private final OrgAccessGuard orgAccessGuard;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void createInvitation(CreateInvitationRequest request, String senderEmail) {
        if(! orgRepository.existsById(request.getOrgId())) {
            throw new OrganizationNotFoundException();
        }
        var email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        var sender = senderEmail.trim().toLowerCase(Locale.ROOT);
        var resend = invitationRepository.findByOrgIdAndEmailAndStatus(request.getOrgId(), email, InvitationStatus.PENDING);
        if(resend.isPresent()) {
            var invitation = resend.get();
            invitation.setSenderEmail(sender);
            invitation.setOrgRole(request.getOrgRole());
            reissue(invitation);
            return;
        }

        var token = tokenHasher.generateToken();
        var invitation = invitationMapper.toEntity(request);
        invitation.setEmail(email);
        invitation.setTokenHash(tokenHasher.hash(token));
        invitation.setStatus(InvitationStatus.PENDING);
        invitation.setExpiration(LocalDateTime.now().plusDays(7));
        invitation.setSenderEmail(sender);
        invitationRepository.save(invitation);
        publishInvitationIssuedEvent(invitation, token);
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

    @Transactional
    public void registerFromInvitation(RegisterInvitationRequest request) {
        var invitation = requireValidInvitation(request.getToken());

        if(userRepository.existsByEmail(invitation.getEmail()))
            throw new DuplicateUserException();

        var user = User.builder()
                .name(request.getName())
                .email(invitation.getEmail())
                .role(Role.USER)
                .password(passwordEncoder.encode(request.getPassword()))
                .build();

        var orgMembership = OrgMembership.builder()
                .user(user)
                .organization(orgRepository.getReferenceById(invitation.getOrgId()))
                .orgRole(invitation.getOrgRole())
                .build();

        invitation.setStatus(InvitationStatus.ACCEPTED);

        userRepository.save(user);
        membershipRepository.save(orgMembership);
        invitationRepository.save(invitation);  // managed entity, included for readability
    }

    @Transactional
    public void acceptInvitation(String rawToken, UUID userId, String userEmail) {
        var invitation = requireValidInvitation(rawToken);
        var loginEmail = userEmail.trim().toLowerCase(Locale.ROOT);
        if(! loginEmail.equals(invitation.getEmail()) ) {
            throw new InvitationEmailMismatchException();
        }

        invitation.setStatus(InvitationStatus.ACCEPTED);

        if(! membershipRepository.existsByOrganizationIdAndUserId(invitation.getOrgId(), userId)) {
            var user = userRepository.getReferenceById(userId);
            var org = orgRepository.getReferenceById(invitation.getOrgId());
            var orgMembership = OrgMembership.builder()
                    .orgRole(invitation.getOrgRole())
                    .organization(org)
                    .user(user)
                    .build();

            membershipRepository.save(orgMembership);
        }
    }

    public List<InvitationDto> getInvitationsForOrganization(UUID orgId, InvitationStatus status, UUID callerId, boolean isAdmin) {
        orgAccessGuard.requireOrgAccess(orgId, callerId, isAdmin);
        var invitations = invitationRepository.findByOrgIdAndStatus(orgId, status);
        return invitations.stream().map(invitationMapper::toDto).toList();
    }

    @Transactional
    public void revokeInvitation(UUID inviteId, UUID orgId, UUID callerId, boolean isAdmin) {
        orgAccessGuard.requireOrgAccess(orgId, callerId, isAdmin);
        var invitation = invitationRepository.findById(inviteId).orElseThrow(InvitationNotFoundException::new);
        if(!invitation.getOrgId().equals(orgId)) {
            throw new InvitationNotFoundException();
        }
        if(invitation.getStatus() != InvitationStatus.PENDING) {
            throw new InvitationNotPendingException();
        }
        invitation.setStatus(InvitationStatus.REVOKED);
        invitationRepository.save(invitation);  // Optional but included for clarity
    }

    @Transactional
    public InvitationDto resendInvitation(UUID inviteId, UUID orgId, UUID callerId, boolean isAdmin) {
        orgAccessGuard.requireOrgAccess(orgId, callerId, isAdmin);
        var invitation = invitationRepository.findById(inviteId).orElseThrow(InvitationNotFoundException::new);
        if(!invitation.getOrgId().equals(orgId)) {
            throw new InvitationNotFoundException();
        }
        if(invitation.getStatus() != InvitationStatus.PENDING) {
            throw new InvitationNotPendingException();
        }
        return invitationMapper.toDto(reissue(invitation));
    }

    private Invitation reissue(Invitation invitation) {
        var token = tokenHasher.generateToken();
        invitation.setTokenHash(tokenHasher.hash(token));
        invitation.setExpiration(LocalDateTime.now().plusDays(7L));
        invitation.setStatus(InvitationStatus.PENDING);
        invitationRepository.save(invitation);  // Optional but included for clarity
        publishInvitationIssuedEvent(invitation, token);
        return invitation;
    }

    private Invitation requireValidInvitation(String rawToken) {
        var hashedToken = tokenHasher.hash(rawToken);
        var invitation = invitationRepository.findByTokenHash(hashedToken).orElseThrow(InvitationNotFoundException::new);
        if(invitation.getStatus() != InvitationStatus.PENDING || LocalDateTime.now().isAfter(invitation.getExpiration())) {
            throw new InvitationNotFoundException();
        }
        return invitation;
    }

    private void publishInvitationIssuedEvent(Invitation invitation, String token) {
        eventPublisher.publishEvent(
                new InvitationIssuedEvent(invitation.getEmail(), invitation.getOrgId(), token)
        );
    }
}
