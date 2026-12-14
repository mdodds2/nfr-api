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
import org.springframework.security.access.prepost.PreAuthorize;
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
    public List<OrgDto> getAllOrgsForUser(
            @AuthenticationPrincipal UserPrincipal principal,
            @CurrentSecurityContext(expression = "authentication") Authentication authentication,
            @RequestParam(required = false, defaultValue = "", name = "sort") String sortBy ){
        return orgService.getAllOrganizations(principal.userId(), isSystemAdmin(authentication), sortBy);
    }

    @PreAuthorize("@orgAccessGuard.isMember(#orgId, authentication)")
    @GetMapping("/{orgId}")
    public OrgDto getOrgForUser(@PathVariable UUID orgId) {
        return orgService.getOrganization(orgId);
    }

    @PreAuthorize("@orgAccessGuard.isMember(#orgId, authentication)")
    @GetMapping("/{orgId}/members")
    public List<OrgMemberDto> getMembersForOrg(
            @PathVariable UUID orgId,
            @RequestParam(required = false, defaultValue = "name", name = "sort") String sortBy) {
        return orgService.getMembersForOrganization(orgId, sortBy);
    }

    @PreAuthorize("@orgAccessGuard.isAdmin(#orgId, authentication)")
    @PostMapping("/{orgId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public AddMemberResult addMemberToOrg(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID orgId,
            @Valid @RequestBody AddMemberToOrgRequest request) {
        return orgService.addMemberToOrganizationByEmail(orgId, principal.email(), request);
    }

    @PreAuthorize("@orgAccessGuard.isAdmin(#orgId, authentication)")
    @PatchMapping("/{orgId}/members/{targetUserId}")
    public OrgMemberDto updateMemberRole(
            @PathVariable UUID orgId,
            @PathVariable UUID targetUserId,
            @Valid @RequestBody UpdateMemberRoleRequest request) {
        return orgService.updateMemberRole(orgId, targetUserId, request);
    }

    @PreAuthorize("@orgAccessGuard.isAdmin(#orgId, authentication)")
    @DeleteMapping("/{orgId}/members/{targetUserId}")
    public ResponseEntity<Void> deleteMemberFromOrg(
            @PathVariable UUID orgId,
            @PathVariable UUID targetUserId) {
        orgService.removeMember(orgId, targetUserId);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("@orgAccessGuard.isAdmin(#orgId, authentication)")
    @GetMapping("/{orgId}/invitations")
    public List<InvitationDto> getInvitationsForOrg(
            @PathVariable UUID orgId,
            @RequestParam(name = "status", defaultValue = "PENDING") InvitationStatus status) {
        return invitationService.getInvitationsForOrganization(orgId, status);
    }

    @PreAuthorize("@orgAccessGuard.isAdmin(#orgId, authentication)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{orgId}/invitations/{inviteId}")
    public void revokeInvite(
            @PathVariable UUID inviteId,
            @PathVariable UUID orgId) {
        invitationService.revokeInvitation(inviteId, orgId);
    }

    @PreAuthorize("@orgAccessGuard.isAdmin(#orgId, authentication)")
    @PostMapping("/{orgId}/invitations/{inviteId}/resend")
    public InvitationDto resendInvite(
            @PathVariable UUID inviteId,
            @PathVariable UUID orgId) {
        return invitationService.resendInvitation(inviteId, orgId);
    }

    private boolean isSystemAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

}
