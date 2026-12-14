package org.dodds.nfrapi.org;

import lombok.RequiredArgsConstructor;
import org.dodds.nfrapi.users.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.Locale;

@RequiredArgsConstructor
@Service
@Transactional(readOnly = true)
public class PersonalOrgService {

    private final OrgRepository orgRepository;
    private final OrgMembershipRepository membershipRepository;

    @Transactional
    public void createFor(User user) {
        var firstName = user.getName().trim().split("\\s+", 2)[0];
        var base = slugBase(firstName);
        var personalOrg = Organization.builder()
                .name("%s'%s Personal Workspace".formatted(firstName, firstName.endsWith("s") ? "" : "s"))
                .slug("%s-personal-workspace-%s".formatted(base, user.getId().toString().substring(0, 8)))
                .ownerUserId(user.getId())
                .build();
        orgRepository.save(personalOrg);

        var personalOrgMembership = OrgMembership.builder()
                .user(user)
                .organization(personalOrg)
                .orgRole(OrgRole.ORG_ADMIN)
                .build();
        membershipRepository.save(personalOrgMembership);
    }

    private static String slugBase(String firstName) {
        var slug = Normalizer.normalize(firstName, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-");
        slug = slug.substring(0, Math.min(slug.length(), 20)).replaceAll("^-|-$", "");
        return slug.isBlank() ? "user" : slug;
    }
}
