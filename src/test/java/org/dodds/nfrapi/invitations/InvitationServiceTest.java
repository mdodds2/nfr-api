package org.dodds.nfrapi.invitations;

import org.dodds.nfrapi.common.TokenHasher;
import org.dodds.nfrapi.org.*;
import org.dodds.nfrapi.users.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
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

        String resultToken = invitationService.createInvitation(request, sender);

        verify(invitationRepository).save(invitationCaptor.capture());

        var saved = invitationCaptor.getValue();
        assertThat(resultToken).isEqualTo(token);
        assertThat(saved.getTokenHash()).isEqualTo(hashedToken);
        assertThat(saved.getEmail()).isEqualTo("test.user@domain.com");
        assertThat(saved.getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(saved.getSenderEmail()).isEqualTo(sender);
        assertThat(saved.getExpiration())
                .isBetween(LocalDateTime.now().plusDays(7).minusMinutes(1), LocalDateTime.now().plusDays(7));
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
