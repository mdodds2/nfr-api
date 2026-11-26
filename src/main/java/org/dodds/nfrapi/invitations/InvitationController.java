package org.dodds.nfrapi.invitations;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RequiredArgsConstructor
@RestController
@RequestMapping("/invitations")
@Tag(name = "Invitation", description = "Organization invitations: preview, register, accept")
public class InvitationController {

    private final InvitationService invitationService;

    @GetMapping
    public InvitationPreviewDto getInvitationByToken(
        @RequestParam(name = "token") String token) {
        return invitationService.previewInvitation(token);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public void registerFromInvitation(@Valid @RequestBody RegisterInvitationRequest request) {
        invitationService.registerFromInvitation(request);
    }

}
