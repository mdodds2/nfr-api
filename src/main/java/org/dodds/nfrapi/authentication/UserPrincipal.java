package org.dodds.nfrapi.authentication;

import java.util.UUID;

public record UserPrincipal(UUID userId, String email) {
}
