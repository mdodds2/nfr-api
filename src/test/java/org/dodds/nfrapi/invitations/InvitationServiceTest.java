package org.dodds.nfrapi.invitations;

import org.dodds.nfrapi.common.TokenHasher;
import org.dodds.nfrapi.org.*;
import org.dodds.nfrapi.users.DuplicateUserException;
import org.dodds.nfrapi.users.Role;
import org.dodds.nfrapi.users.User;
import org.dodds.nfrapi.users.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class InvitationServiceTest {

    private final String token = "TOKEN";
    private final String hashedToken = "HASHED";

    @Captor
    ArgumentCaptor<Invitation> invitationCaptor;

    @Captor
    ArgumentCaptor<User> userCaptor;

    @Captor
    ArgumentCaptor<InvitationIssuedEvent> eventCaptor;

    @Captor
    ArgumentCaptor<OrgMembership> membershipCaptor;

    @Mock
    OrgMembershipRepository membershipRepository;

    @Mock
    InvitationRepository invitationRepository;

    @Mock
    InvitationMapper invitationMapper;

    @Mock
    TokenHasher tokenHasher;

    @Mock
    OrgRepository orgRepository;

    @Mock
    UserRepository userRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @Mock
    PersonalOrgService personalOrgService;

    @Mock
    ApplicationEventPublisher eventPublisher;

    @InjectMocks
    InvitationService invitationService;

    @Test
    void shouldCreateAnInvitation() {
        var orgId = UUID.randomUUID();
        var sender = "sender@domain.com";

        var request = CreateInvitationRequest.builder()
                .orgId(orgId)
                .email("Test.User@Domain.com")
                .orgRole(OrgRole.MEMBER)
                .build();

        var mapped = Invitation.builder()
                .orgId(orgId)
                .email(request.getEmail())
                .orgRole(OrgRole.MEMBER)
                .build();

        when(orgRepository.existsById(orgId)).thenReturn(true);
        when(invitationMapper.toEntity(request)).thenReturn(mapped);
        when(tokenHasher.generateToken()).thenReturn(token);
        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByOrgIdAndEmailAndStatus(orgId, "test.user@domain.com", InvitationStatus.PENDING)).thenReturn(Optional.empty());
        invitationService.createInvitation(request, sender);

        verify(invitationRepository).save(invitationCaptor.capture());

        var saved = invitationCaptor.getValue();
        assertThat(saved.getTokenHash()).isEqualTo(hashedToken);
        assertThat(saved.getEmail()).isEqualTo("test.user@domain.com");
        assertThat(saved.getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(saved.getSenderEmail()).isEqualTo(sender);
        assertThat(saved.getExpiration()).isBetween(LocalDateTime.now().plusDays(7).minusMinutes(1), LocalDateTime.now().plusDays(7));

        verify(eventPublisher).publishEvent(eventCaptor.capture());
        var event = eventCaptor.getValue();
        assertThat(saved.getEmail()).isEqualTo(event.email());
        assertThat(saved.getOrgId()).isEqualTo(event.orgId());
        assertThat(event.rawToken()).isEqualTo(token);
    }

    @Test
    void shouldReissueExistingPendingInvitation() {
        var orgId = UUID.randomUUID();
        var sender = "new_sender@domain.com";
        var newHash = "NEW_HASH";

        var request = CreateInvitationRequest.builder()
                .orgId(orgId)
                .email("Test.User@Domain.com")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        var invitation = Invitation.builder()
                .id(UUID.randomUUID())
                .orgId(orgId)
                .orgRole(OrgRole.MEMBER)
                .expiration(LocalDateTime.now().plusDays(1L))
                .tokenHash("OLD_HASH")
                .status(InvitationStatus.PENDING)
                .email("test.user@domain.com")
                .senderEmail("old_sender@domain.com")
                .build();

        when(orgRepository.existsById(orgId)).thenReturn(true);
        when(invitationRepository.findByOrgIdAndEmailAndStatus(orgId, "test.user@domain.com", InvitationStatus.PENDING)).thenReturn(Optional.of(invitation));
        when(tokenHasher.generateToken()).thenReturn(token);
        when(tokenHasher.hash(token)).thenReturn(newHash);

        invitationService.createInvitation(request, sender);

        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(invitation.getTokenHash()).isEqualTo(newHash);
        assertThat(invitation.getExpiration()).isBetween(LocalDateTime.now().plusDays(7).minusMinutes(1), LocalDateTime.now().plusDays(7));
        assertThat(invitation.getOrgRole()).isEqualTo(OrgRole.ORG_ADMIN);
        assertThat(invitation.getSenderEmail()).isEqualTo(sender);

        verify(invitationRepository).save(invitation);
        verify(invitationMapper, never()).toEntity(any());

        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().rawToken()).isEqualTo(token);
        assertThat(eventCaptor.getValue().email()).isEqualTo("test.user@domain.com");
    }

    @Test
    void shouldNotCreateAnInvitationOrgNotFound() {
        var orgId = UUID.randomUUID();
        var sender = "sender@domain.com";

        var request = CreateInvitationRequest.builder()
                .orgId(orgId)
                .email("Test.User@Domain.com")
                .orgRole(OrgRole.MEMBER)
                .build();

        when(orgRepository.existsById(orgId)).thenReturn(false);

        assertThrows(OrganizationNotFoundException.class, () -> invitationService.createInvitation(request, sender));
        verify(invitationRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void shouldReturnAnInvitePreview() {
        var orgId = UUID.randomUUID();

        var org = Organization.builder()
                .id(orgId)
                .name("Test Organization")
                .slug("test-organization")
                .build();

        var invitation = pendingInvitation(orgId);

        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));
        when(orgRepository.findById(orgId)).thenReturn(Optional.of(org));
        when(userRepository.existsByEmail("test.user@domain.com")).thenReturn(false);

        var result = invitationService.previewInvitation(token);

        assertThat(result.orgName()).isEqualTo(org.getName());
        assertThat(result.email()).isEqualTo(invitation.getEmail());
        assertThat(result.orgRole()).isEqualTo(invitation.getOrgRole());
        assertThat(result.senderEmail()).isEqualTo(invitation.getSenderEmail());
        assertThat(result.existingUser()).isFalse();
    }

    @Test
    void shouldNotReturnAnInvitePreviewNotPending() {
        var orgId = UUID.randomUUID();

        var invitation = pendingInvitation(orgId);
        invitation.setStatus(InvitationStatus.REVOKED);

        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));

        assertThrows(InvitationNotFoundException.class, () -> invitationService.previewInvitation(token));
    }

    @Test
    void shouldNotReturnAnInvitePreviewExpired() {
        var orgId = UUID.randomUUID();

        var invitation = pendingInvitation(orgId);
        invitation.setExpiration(LocalDateTime.now().minusDays(1L));

        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));

        assertThrows(InvitationNotFoundException.class, () -> invitationService.previewInvitation(token));
    }

    @Test
    void shouldNotReturnAnInvitePreviewTokenNotFound() {
        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.empty());

        assertThrows(InvitationNotFoundException.class, () -> invitationService.previewInvitation(token));
    }

    @Test
    void shouldNotReturnAnInvitePreviewOrgNotFound() {
        var orgId = UUID.randomUUID();

        var invitation = pendingInvitation(orgId);

        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));
        when(orgRepository.findById(orgId)).thenReturn(Optional.empty());

        assertThrows(OrganizationNotFoundException.class, () -> invitationService.previewInvitation(token));
    }

    @Test
    void shouldReturnAnInvitePreviewExistingUser() {
        var orgId = UUID.randomUUID();

        var org = Organization.builder()
                .id(orgId)
                .name("Test Organization")
                .slug("test-organization")
                .build();

        var invitation = pendingInvitation(orgId);

        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));
        when(orgRepository.findById(orgId)).thenReturn(Optional.of(org));
        when(userRepository.existsByEmail("test.user@domain.com")).thenReturn(true);

        var result = invitationService.previewInvitation(token);

        assertThat(result.orgName()).isEqualTo(org.getName());
        assertThat(result.email()).isEqualTo(invitation.getEmail());
        assertThat(result.orgRole()).isEqualTo(invitation.getOrgRole());
        assertThat(result.senderEmail()).isEqualTo(invitation.getSenderEmail());
        assertThat(result.existingUser()).isTrue();
    }

    @Test
    void shouldRegisterFromInvitation() {
        var orgId = UUID.randomUUID();

        var request = RegisterInvitationRequest.builder()
                .token(token)
                .name("Test User")
                .password("super_secret")
                .build();

        var org = Organization.builder()
                .id(orgId)
                .name("Test Organization")
                .slug("test-organization")
                .build();

        var invitation = pendingInvitation(orgId);

        when(passwordEncoder.encode("super_secret")).thenReturn("ENCODED");
        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));
        when(userRepository.existsByEmail(invitation.getEmail())).thenReturn(false);
        when(orgRepository.getReferenceById(orgId)).thenReturn(org);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        invitationService.registerFromInvitation(request);

        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getEmail()).isEqualTo("test.user@domain.com");
        assertThat(userCaptor.getValue().getPassword()).isEqualTo("ENCODED");
        assertThat(userCaptor.getValue().getName()).isEqualTo("Test User");
        assertThat(userCaptor.getValue().getRole()).isEqualTo(Role.USER);

        verify(membershipRepository).save(membershipCaptor.capture());
        assertThat(membershipCaptor.getValue().getOrganization()).isEqualTo(org);
        assertThat(membershipCaptor.getValue().getUser()).isSameAs(userCaptor.getValue());
        assertThat(membershipCaptor.getValue().getOrgRole()).isEqualTo(OrgRole.MEMBER);

        verify(invitationRepository).save(any(Invitation.class));
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.ACCEPTED);

        verify(personalOrgService).createFor(userCaptor.getValue());
    }

    @Test
    void shouldRegisterFromInvitationAsOrgAdmin() {
        var orgId = UUID.randomUUID();

        var request = RegisterInvitationRequest.builder()
                .token(token)
                .name("Test User")
                .password("super_secret")
                .build();

        var org = Organization.builder()
                .id(orgId)
                .name("Test Organization")
                .slug("test-organization")
                .build();

        var invitation = pendingInvitation(orgId);
        invitation.setOrgRole(OrgRole.ORG_ADMIN);

        when(passwordEncoder.encode("super_secret")).thenReturn("ENCODED");
        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));
        when(userRepository.existsByEmail(invitation.getEmail())).thenReturn(false);
        when(orgRepository.getReferenceById(orgId)).thenReturn(org);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        invitationService.registerFromInvitation(request);

        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getRole()).isEqualTo(Role.USER);

        verify(membershipRepository).save(membershipCaptor.capture());
        assertThat(membershipCaptor.getValue().getOrganization()).isEqualTo(org);
        assertThat(membershipCaptor.getValue().getUser()).isSameAs(userCaptor.getValue());
        assertThat(membershipCaptor.getValue().getOrgRole()).isEqualTo(OrgRole.ORG_ADMIN);
    }

    @Test
    void shouldNotRegisterFromInvitationDuplicateUser() {
        var request = RegisterInvitationRequest.builder()
                .token(token)
                .name("Test User")
                .password("super_secret")
                .build();

        var orgId = UUID.randomUUID();
        var invitation = pendingInvitation(orgId);

        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));
        when(userRepository.existsByEmail(invitation.getEmail())).thenReturn(true);

        assertThrows(DuplicateUserException.class, () -> invitationService.registerFromInvitation(request));

        verify(userRepository, never()).save(any(User.class));
        verify(membershipRepository, never()).save(any(OrgMembership.class));
        verify(invitationRepository, never()).save(any(Invitation.class));
        verify(personalOrgService, never()).createFor(any());
    }

    @Test
    void shouldAcceptInvitation() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var userEmail = "test.user@domain.com";

        var org = Organization.builder()
                .id(orgId)
                .name("Test Organization")
                .slug("test-organization")
                .build();

        var user = User.builder()
                .id(userId)
                .name("Test User")
                .email(userEmail)
                .role(Role.USER)
                .build();

        var invitation = pendingInvitation(orgId);

        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));
        when(membershipRepository.existsByOrganizationIdAndUserId(orgId, userId)).thenReturn(false);
        when(orgRepository.getReferenceById(orgId)).thenReturn(org);
        when(userRepository.getReferenceById(userId)).thenReturn(user);

        invitationService.acceptInvitation(token, userId, userEmail);

        verify(membershipRepository).save(membershipCaptor.capture());
        assertThat(membershipCaptor.getValue().getOrganization()).isSameAs(org);
        assertThat(membershipCaptor.getValue().getUser()).isSameAs(user);
        assertThat(membershipCaptor.getValue().getOrgRole()).isEqualTo(OrgRole.MEMBER);

        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.ACCEPTED);
    }

    @Test
    void shouldAcceptInvitationAlreadyAMember() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var userEmail = "test.user@domain.com";

        var invitation = pendingInvitation(orgId);

        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));
        when(membershipRepository.existsByOrganizationIdAndUserId(orgId, userId)).thenReturn(true);

        invitationService.acceptInvitation(token, userId, userEmail);

        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.ACCEPTED);
        verify(membershipRepository, never()).save(any());
    }

    @Test
    void shouldAcceptInvitationEmailCaseDiffers() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var userEmail = "test.user@domain.com";

        var org = Organization.builder()
                .id(orgId)
                .name("Test Organization")
                .slug("test-organization")
                .build();

        var user = User.builder()
                .id(userId)
                .name("Test User")
                .email(userEmail)
                .role(Role.USER)
                .build();

        var invitation = pendingInvitation(orgId);

        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));
        when(membershipRepository.existsByOrganizationIdAndUserId(orgId, userId)).thenReturn(false);
        when(orgRepository.getReferenceById(orgId)).thenReturn(org);
        when(userRepository.getReferenceById(userId)).thenReturn(user);

        invitationService.acceptInvitation(token, userId, "TEST.USER@domain.com");

        verify(membershipRepository).save(membershipCaptor.capture());
        assertThat(membershipCaptor.getValue().getOrganization()).isSameAs(org);
        assertThat(membershipCaptor.getValue().getUser()).isSameAs(user);
        assertThat(membershipCaptor.getValue().getOrgRole()).isEqualTo(OrgRole.MEMBER);

        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.ACCEPTED);
    }

    @Test
    void shouldNotAcceptInvitationEmailMismatch() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var userEmail = "mismatch.email@domain.com";

        var invitation = pendingInvitation(orgId);

        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));

        assertThrows(InvitationEmailMismatchException.class, () -> invitationService.acceptInvitation(token, userId, userEmail));
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING);
        verify(membershipRepository, never()).save(any());
    }

    @Test
    void shouldReturnAListOfInvitationsForAnOrg() {
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();

        var invitation = Invitation.builder()
                .id(inviteId)
                .orgId(orgId)
                .build();

        var invitationDto = InvitationDto.builder()
                .id(inviteId)
                .orgId(orgId)
                .build();

        when(invitationRepository.findByOrgIdAndStatus(orgId, InvitationStatus.PENDING)).thenReturn(List.of(invitation));
        when(invitationMapper.toDto(invitation)).thenReturn(invitationDto);

        var result = invitationService.getInvitationsForOrganization(orgId, InvitationStatus.PENDING);

        assertThat(result).containsExactly(invitationDto);
    }

    @Test
    void shouldRevokeInvitation() {
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();
        var invitation = pendingInvitation(orgId);

        when(invitationRepository.findByIdAndOrgId(inviteId, orgId)).thenReturn(Optional.of(invitation));

        invitationService.revokeInvitation(inviteId, orgId);

        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.REVOKED);
        verify(invitationRepository).save(invitation);
    }

    @Test
    void shouldNotRevokeInvitationOrgMismatch() {
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();

        when(invitationRepository.findByIdAndOrgId(inviteId, orgId)).thenReturn(Optional.empty());

        assertThrows(InvitationNotFoundException.class, () -> invitationService.revokeInvitation(inviteId, orgId));
        verify(invitationRepository, never()).save(any());
    }

    @Test
    void shouldNotRevokeInvitationStatusNotPending() {
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();
        var invitation = pendingInvitation(orgId);
        invitation.setStatus(InvitationStatus.ACCEPTED);

        when(invitationRepository.findByIdAndOrgId(inviteId, orgId)).thenReturn(Optional.of(invitation));

        assertThrows(InvitationNotPendingException.class, () -> invitationService.revokeInvitation(inviteId, orgId));
        verify(invitationRepository, never()).save(any());
    }

    @Test
    void shouldNotRevokeInvitationInviteNotFound() {
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();

        when(invitationRepository.findByIdAndOrgId(inviteId, orgId)).thenReturn(Optional.empty());

        assertThrows(InvitationNotFoundException.class, () -> invitationService.revokeInvitation(inviteId, orgId));
        verify(invitationRepository, never()).save(any());
    }

    @Test
    void shouldResendInvitation() {
        var inviteId = UUID.randomUUID();
        var orgId = UUID.randomUUID();
        var newHash = "NEW_HASH";

        var invite = pendingInvitation(orgId);

        var inviteDto = InvitationDto.builder()
                .id(UUID.randomUUID())
                .orgId(orgId)
                .email("test.user@domain.com")
                .orgRole(OrgRole.MEMBER)
                .expiration(LocalDateTime.now().plusDays(7L))
                .status(InvitationStatus.PENDING)
                .senderEmail("sender@domain.com")
                .build();

        when(invitationRepository.findByIdAndOrgId(inviteId, orgId)).thenReturn(Optional.of(invite));
        when(invitationMapper.toDto(invite)).thenReturn(inviteDto);
        when(tokenHasher.generateToken()).thenReturn(token);
        when(tokenHasher.hash(token)).thenReturn(newHash);

        var result = invitationService.resendInvitation(inviteId, orgId);

        verify(invitationRepository).save(invitationCaptor.capture());

        var saved = invitationCaptor.getValue();
        assertThat(saved.getTokenHash()).isEqualTo(newHash);
        assertThat(saved.getExpiration()).isBetween(LocalDateTime.now().plusDays(7).minusMinutes(1), LocalDateTime.now().plusDays(7));
        assertThat(saved.getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(saved.getEmail()).isEqualTo("test.user@domain.com");
        assertThat(saved.getOrgId()).isEqualTo(orgId);
        assertThat(saved.getOrgRole()).isEqualTo(OrgRole.MEMBER);

        assertThat(result).isEqualTo(inviteDto);

        verify(eventPublisher).publishEvent(eventCaptor.capture());
        var event = eventCaptor.getValue();
        assertThat(event.rawToken()).isEqualTo(token);
        assertThat(event.email()).isEqualTo("test.user@domain.com");
        assertThat(event.orgId()).isEqualTo(orgId);
    }

    @Test
    void shouldNotResendInvitationNotFound() {
        var inviteId = UUID.randomUUID();
        var orgId = UUID.randomUUID();

        when(invitationRepository.findByIdAndOrgId(inviteId, orgId)).thenReturn(Optional.empty());

        assertThrows(InvitationNotFoundException.class, () -> invitationService.resendInvitation(inviteId, orgId));
        verify(invitationRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void shouldNotResendInvitationOrgMismatch() {
        var inviteId = UUID.randomUUID();
        var orgId = UUID.randomUUID();

        when(invitationRepository.findByIdAndOrgId(inviteId, orgId)).thenReturn(Optional.empty());

        assertThrows(InvitationNotFoundException.class, () -> invitationService.resendInvitation(inviteId, orgId));
        verify(invitationRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void shouldNotResendInvitationNotPending() {
        var inviteId = UUID.randomUUID();
        var orgId = UUID.randomUUID();

        var invite = pendingInvitation(orgId);
        invite.setStatus(InvitationStatus.REVOKED);

        when(invitationRepository.findByIdAndOrgId(inviteId, orgId)).thenReturn(Optional.of(invite));

        assertThrows(InvitationNotPendingException.class, () -> invitationService.resendInvitation(inviteId, orgId));
        verify(invitationRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void shouldNotAcceptInvitationExpired() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var invitation = pendingInvitation(orgId);
        invitation.setExpiration(LocalDateTime.now().minusDays(1L));

        when(tokenHasher.hash(token)).thenReturn(hashedToken);
        when(invitationRepository.findByTokenHash(hashedToken)).thenReturn(Optional.of(invitation));

        assertThrows(InvitationNotFoundException.class, () -> invitationService.acceptInvitation(token, userId, invitation.getEmail()));
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING);
        verify(membershipRepository, never()).save(any());


    }

    private Invitation pendingInvitation(UUID orgId) {
        return Invitation.builder()
                .id(UUID.randomUUID())
                .orgId(orgId)
                .email("test.user@domain.com")
                .orgRole(OrgRole.MEMBER)
                .tokenHash(hashedToken)
                .expiration(LocalDateTime.now().plusDays(7L))
                .status(InvitationStatus.PENDING)
                .senderEmail("sender@domain.com")
                .build();
    }
}
