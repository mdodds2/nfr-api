package org.dodds.nfrapi.org;

import org.dodds.nfrapi.users.Role;
import org.dodds.nfrapi.users.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PersonalOrgServiceTest {

    @Mock
    OrgRepository orgRepository;

    @Mock
    OrgMembershipRepository membershipRepository;

    @InjectMocks
    PersonalOrgService personalOrgService;

    @Test
    void shouldCreateFor() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .name("Test User")
                .email("test.user@domain.com")
                .role(Role.USER)
                .build();

        personalOrgService.createFor(user);

        assertPersonalOrg(user, "Test's Personal Workspace", "test-personal-workspace");
    }

    @Test
    void shouldCreateForEndsInS() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .name("Chris User")
                .email("chris.user@domain.com")
                .role(Role.USER)
                .build();

        personalOrgService.createFor(user);

        assertPersonalOrg(user, "Chris' Personal Workspace", "chris-personal-workspace-");
    }

    @Test
    void shouldCreateForEmptySlug() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .name("$$$$$ User")
                .email("chris.user@domain.com")
                .role(Role.USER)
                .build();

        personalOrgService.createFor(user);

        assertPersonalOrg(user, "$$$$$'s Personal Workspace", "user-personal-workspace-");
    }

    @Test
    void shouldCreateForWithDeterministicSlug() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .name("Test User")
                .email("test.user@domain.com")
                .role(Role.USER)
                .build();

        personalOrgService.createFor(user);
        personalOrgService.createFor(user);

        var orgCaptor = ArgumentCaptor.forClass(Organization.class);
        verify(orgRepository, times(2)).save(orgCaptor.capture());
        var orgs = orgCaptor.getAllValues();
        var expectedSuffix = user.getId().toString().substring(0, 8);
        assertThat(orgs.get(0).getSlug()).isEqualTo("test-personal-workspace-" + expectedSuffix);
    }

    private void assertPersonalOrg(User user, String name, String slug) {
        var orgCaptor = ArgumentCaptor.forClass(Organization.class);
        verify(orgRepository).save(orgCaptor.capture());
        var org = orgCaptor.getValue();
        assertThat(org.getOwnerUserId()).isEqualTo(user.getId());
        assertThat(org.isPersonal()).isTrue();
        assertThat(org.getName()).isEqualTo(name);
        assertThat(org.getSlug()).startsWith(slug);

        var memCaptor = ArgumentCaptor.forClass(OrgMembership.class);
        verify(membershipRepository).save(memCaptor.capture());
        assertThat(memCaptor.getValue().getOrgRole()).isEqualTo(OrgRole.ORG_ADMIN);
        assertThat(memCaptor.getValue().getOrganization()).isSameAs(org);
        assertThat(memCaptor.getValue().getUser()).isSameAs(user);
    }
}
