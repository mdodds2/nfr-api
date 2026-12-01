package org.dodds.nfrapi.invitations;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dodds.nfrapi.email.EmailService;
import org.dodds.nfrapi.org.OrgRepository;
import org.dodds.nfrapi.org.OrganizationNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@RequiredArgsConstructor
@Component
@Slf4j
public class InvitationEventSubscriber {

    @Value("${app.frontend-url}")
    private String frontendUrl;

    private final OrgRepository orgRepository;
    private final EmailService emailService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInvitationIssued(InvitationIssuedEvent event) {
        try {
            var org = orgRepository.findById(event.orgId()).orElseThrow(OrganizationNotFoundException::new);
            emailService.sendInvitation(event.email(), org.getName(), frontendUrl + "/invite?token=" + event.rawToken());
        }
        catch(Exception ex) {
            log.error("Failed to send invitation email to {} for org {}", event.email(), event.orgId(), ex);
        }
    }

}
