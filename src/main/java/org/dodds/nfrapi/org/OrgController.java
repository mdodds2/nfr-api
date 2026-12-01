package org.dodds.nfrapi.org;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.dodds.nfrapi.authentication.UserPrincipal;
import org.dodds.nfrapi.invitations.InvitationDto;
import org.dodds.nfrapi.invitations.InvitationService;
import org.dodds.nfrapi.invitations.InvitationStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.annotation.CurrentSecurityContext;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@AllArgsConstructor
@RequestMapping("/organizations")
@Tag(name = "Orgs", description = "Orgs controller description")
public class OrgController {

    private final OrgService orgService;
    private final InvitationService invitationService;

    @GetMapping
    public Iterable<OrgDto> getAllOrgsForUser(
            @AuthenticationPrincipal UserPrincipal principal,
            @CurrentSecurityContext(expression = "authentication") Authentication authentication,
            @RequestParam(required = false, defaultValue = "", name = "sort") String sortBy ){

        var isAdmin = isAdmin(authentication);
        return orgService.getAllOrganizations(principal.userId(), isAdmin, sortBy);
    }

    @GetMapping("/{id}")
    public OrgDto getOrgForUser(@PathVariable UUID id, @AuthenticationPrincipal UserPrincipal principal) {
        return orgService.getOrganization(id, principal.userId());
    }

    @GetMapping("/{orgId}/members")
    public List<OrgMemberDto> getMembersForOrg(
            @AuthenticationPrincipal UserPrincipal principal,
            @CurrentSecurityContext(expression = "authentication") Authentication authentication,
            @PathVariable UUID orgId,
            @RequestParam(required = false, defaultValue = "name", name = "sort") String sortBy) {

        var isAdmin = isAdmin(authentication);
        return orgService.getMembersForOrganization(orgId, principal.userId(), isAdmin, sortBy);
    }

    @PostMapping("/{orgId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public AddMemberResult addMemberToOrg(
            @AuthenticationPrincipal UserPrincipal principal,
            @CurrentSecurityContext(expression = "authentication") Authentication authentication,
            @PathVariable UUID orgId,
            @Valid @RequestBody AddMemberToOrgRequest request) {
        return orgService.addMemberToOrganizationByEmail(orgId, principal.userId(), principal.email(), isAdmin(authentication), request);
    }

    @PatchMapping("/{orgId}/members/{targetUserId}")
    public OrgMemberDto updateMemberRole(
            @AuthenticationPrincipal UserPrincipal principal,
            @CurrentSecurityContext(expression = "authentication") Authentication authentication,
            @PathVariable UUID orgId,
            @PathVariable UUID targetUserId,
            @Valid @RequestBody UpdateMemberRoleRequest request) {
        return orgService.updateMemberRole(orgId, targetUserId, principal.userId(), isAdmin(authentication), request);
    }

    @DeleteMapping("/{orgId}/members/{userId}")
    public ResponseEntity<Void> deleteMemberFromOrg(
            @AuthenticationPrincipal UserPrincipal principal,
            @CurrentSecurityContext(expression = "authentication") Authentication authentication,
            @PathVariable UUID orgId,
            @PathVariable UUID userId) {
        orgService.removeMember(orgId, userId, principal.userId(), isAdmin(authentication));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{orgId}/invitations")
    public List<InvitationDto> getInvitationsForOrg(
            @AuthenticationPrincipal UserPrincipal principal,
            @CurrentSecurityContext(expression = "authentication") Authentication authentication,
            @PathVariable UUID orgId,
            @RequestParam(name = "status", defaultValue = "PENDING") InvitationStatus status) {
        return invitationService.getInvitationsForOrganization(orgId, status, principal.userId(), isAdmin(authentication));
    }

    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{orgId}/invitations/{inviteId}")
    public void revokeInvite(
            @AuthenticationPrincipal UserPrincipal principal,
            @CurrentSecurityContext(expression = "authentication") Authentication authentication,
            @PathVariable UUID inviteId,
            @PathVariable UUID orgId) {
        invitationService.revokeInvitation(inviteId, orgId, principal.userId(), isAdmin(authentication));
    }

    @PostMapping("/{orgId}/invitations/{inviteId}/resend")
    public InvitationDto resendInvite(
            @AuthenticationPrincipal UserPrincipal principal,
            @CurrentSecurityContext(expression = "authentication") Authentication authentication,
            @PathVariable UUID inviteId,
            @PathVariable UUID orgId) {
        return invitationService.resendInvitation(inviteId, orgId, principal.userId(), isAdmin(authentication));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

}
