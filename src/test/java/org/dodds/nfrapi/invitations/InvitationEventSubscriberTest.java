package org.dodds.nfrapi.invitations;

import org.dodds.nfrapi.email.EmailService;
import org.dodds.nfrapi.org.OrgRepository;
import org.dodds.nfrapi.org.Organization;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class InvitationEventSubscriberTest {

    @Mock
    EmailService emailService;

    @Mock
    OrgRepository orgRepository;

    @InjectMocks
    InvitationEventSubscriber subscriber;

    @Test
    void shouldSendInvitationEmail() {
        var email = "test.user@domain.com";
        var orgId = UUID.randomUUID();
        var token = "TOKEN";

        var org = Organization.builder()
                .id(orgId)
                .name("Test Organization")
                .slug("test-organization")
                .build();

        when(orgRepository.findById(orgId)).thenReturn(Optional.of(org));
        var issuedEvent = new InvitationIssuedEvent(email, orgId, token);

        subscriber.onInvitationIssued(issuedEvent);

        verify(emailService).sendInvitation(eq(email), eq(org.getName()), contains("/invite?token=" + token));
    }

    @Test
    void shouldNotThrowWhenOrgNotFound() {
        var email = "test.user@domain.com";
        var orgId = UUID.randomUUID();
        var token = "TOKEN";

        when(orgRepository.findById(orgId)).thenReturn(Optional.empty());
        var issuedEvent = new InvitationIssuedEvent(email, orgId, token);

        assertDoesNotThrow(() -> subscriber.onInvitationIssued(issuedEvent));

        verifyNoInteractions(emailService);
    }

    @Test
    void shouldNotThrowWhenEmailFails() {
        var email = "test.user@domain.com";
        var orgId = UUID.randomUUID();
        var token = "TOKEN";
        var org = Organization.builder().id(orgId).name("Test Organization").slug("test-organization").build();

        when(orgRepository.findById(orgId)).thenReturn(Optional.of(org));
        doThrow(new RuntimeException("boom")).when(emailService).sendInvitation(anyString(), anyString(), anyString());

        assertDoesNotThrow(() -> subscriber.onInvitationIssued(new InvitationIssuedEvent(email, orgId, token)));

        verify(emailService).sendInvitation(eq(email), eq("Test Organization"), contains("/invite?token=" + token));
    }
}
