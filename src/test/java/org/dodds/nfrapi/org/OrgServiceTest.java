package org.dodds.nfrapi.org;

import org.dodds.nfrapi.invitations.InvitationService;
import org.dodds.nfrapi.users.Role;
import org.dodds.nfrapi.users.User;
import org.dodds.nfrapi.users.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrgServiceTest {

    @Mock
    InvitationService invitationService;

    @Mock
    OrgRepository orgRepository;

    @Mock
    OrgMembershipRepository membershipRepository;

    @Mock
    UserRepository userRepository;

    @Mock
    OrgMapper orgMapper;

    @Mock
    OrgMembershipMapper membershipMapper;

    @InjectMocks
    OrgService orgService;

    @Test
    void shouldRetrieveAnOrg() {
        // Arrange
        var orgId = UUID.randomUUID();
        var org = Organization.builder()
                .id(orgId)
                .name("Unit Test Organization")
                .slug("unit-test-organization")
                .build();
        var dto = OrgDto.builder()
                .id(orgId)
                .name(org.getName())
                .slug(org.getSlug())
                .build();

        when(orgMapper.toDto(org)).thenReturn(dto);
        when(orgRepository.findById(orgId)).thenReturn(Optional.of(org));

        // Act
        OrgDto result = orgService.getOrganization(orgId);

        // Assert
        assertEquals(dto, result);
        verify(orgRepository).findById(orgId);
    }

    @Test
    void shouldNotRetrieveAnOrgMissingOrg() {
        // Arrange
        var orgId = UUID.randomUUID();
        when(orgRepository.findById(orgId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(OrganizationNotFoundException.class, () -> orgService.getOrganization(orgId));
    }

    @Test
    void shouldRetrieveOrgsForAUserSortedByName() {
        // Arrange
        var userId = UUID.randomUUID();
        var user = User.builder().id(userId).name("Test User").build();
        var org = Organization.builder().id(UUID.randomUUID()).name("Unit Test Organization1").slug("unit-test-organization1").build();
        var dto = OrgDto.builder().id(org.getId()).name(org.getName()).slug(org.getSlug()).build();
        var membership = OrgMembership.builder().id(UUID.randomUUID()).organization(org).orgRole(OrgRole.MEMBER).user(user).build();

        when(orgMapper.toDto(org)).thenReturn(dto);
        when(membershipRepository.findByUserId(userId, Sort.by("organization.name"))).thenReturn(List.of(membership));

        // Act
        var result = orgService.getAllOrganizations(userId, false, "name");

        // Assert
        assertThat(result).containsExactly(dto);
    }

    @Test
    void shouldRetrieveOrgsForAUserSortedBySlug() {
        // Arrange
        var userId = UUID.randomUUID();
        var user = User.builder().id(userId).name("Test User").build();
        var org = Organization.builder().id(UUID.randomUUID()).name("Unit Test Organization1").slug("unit-test-organization1").build();
        var dto = OrgDto.builder().id(org.getId()).name(org.getName()).slug(org.getSlug()).build();
        var membership = OrgMembership.builder().id(UUID.randomUUID()).organization(org).orgRole(OrgRole.MEMBER).user(user).build();

        when(orgMapper.toDto(org)).thenReturn(dto);
        when(membershipRepository.findByUserId(userId, Sort.by("organization.slug"))).thenReturn(List.of(membership));

        // Act
        var result = orgService.getAllOrganizations(userId, false, "slug");

        // Assert
        assertThat(result).containsExactly(dto);
    }

    @Test
    void shouldRetrieveOrgsForPlatformAdmin() {
        // Arrange
        var userId = UUID.randomUUID();
        var org = Organization.builder().id(UUID.randomUUID()).name("Unit Test Organization1").slug("unit-test-organization1").build();
        var dto = OrgDto.builder().id(org.getId()).name(org.getName()).slug(org.getSlug()).build();

        when(orgMapper.toDto(org)).thenReturn(dto);
        when(orgRepository.findAll(Sort.by("name"))).thenReturn(List.of(org));

        // Act
        var result = orgService.getAllOrganizations(userId, true, "name");

        // Assert
        assertThat(result).containsExactly(dto);
        verify(membershipRepository, never()).findByUserId(any(), any());
    }

    @Test
    void shouldNotRetrieveOrgsNotAMember() {
        // Arrange
        var userId = UUID.randomUUID();
        when(membershipRepository.findByUserId(userId, Sort.by("organization.name"))).thenReturn(List.of());

        // Act
        var result = orgService.getAllOrganizations(userId, false, "name");

        // Assert
        assertThat(result).isEmpty();
        verify(orgMapper, never()).toDto(any());
    }

    @Test
    void shouldRetrieveMembersSortedByName() {
        // Arrange
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();

        var member = OrgMembership.builder()
                        .id(userId)
                        .organization(Organization.builder().id(orgId).build())
                        .user(User.builder().id(userId).role(Role.ADMIN).build())
                        .build();

        var members = List.of(member);

        var memberDto = OrgMemberDto.builder()
                        .userId(userId)
                        .name("Test User")
                        .email("test.user@domain.com")
                        .orgRole(OrgRole.MEMBER)
                        .build();

        when(membershipRepository.findByOrganizationId(orgId, Sort.by("user.name"))).thenReturn(members);
        when(membershipMapper.toMemberDto(member)).thenReturn(memberDto);

        // Act
        var result = orgService.getMembersForOrganization(orgId, "name");

        // Assert
        assertThat(result).contains(memberDto);
    }

    @Test
    void shouldRetrieveMembersSortedByEmail() {
        // Arrange
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();

        var member = OrgMembership.builder()
                .id(userId)
                .organization(Organization.builder().id(orgId).build())
                .user(User.builder().id(userId).role(Role.ADMIN).build())
                .build();

        var members = List.of(member);

        var memberDto = OrgMemberDto.builder()
                .userId(userId)
                .name("Test User")
                .email("test.user@domain.com")
                .orgRole(OrgRole.MEMBER)
                .build();

        when(membershipRepository.findByOrganizationId(orgId, Sort.by("user.email"))).thenReturn(members);
        when(membershipMapper.toMemberDto(member)).thenReturn(memberDto);

        // Act
        var result = orgService.getMembersForOrganization(orgId, "email");

        // Assert
        assertThat(result).contains(memberDto);
    }

    @Test
    void shouldAddMemberToOrganizationByEmail() {
        // Arrange
        var orgId = UUID.randomUUID();
        var callerEmail = "test.user@domain.com";
        var newUserId = UUID.randomUUID();

        var request = AddMemberToOrgRequest.builder()
                .email("test.user@domain.com")
                .orgRole(OrgRole.MEMBER)
                .build();

        var user = User.builder()
                .id(newUserId)
                .name("Test User")
                .email("test.user@domain.com")
                .role(Role.ADMIN)
                .build();

        var org = Organization.builder()
                .id(orgId)
                .name("TEST ORGANIZATION")
                .slug("test-organization")
                .build();

        var orgMembershipId = UUID.randomUUID();
        var orgMembership = OrgMembership.builder()
                .organization(org)
                .orgRole(OrgRole.MEMBER)
                .id(orgMembershipId)
                .build();

        var orgMemberDto = OrgMemberDto.builder()
                .userId(newUserId)
                .name("TEST USER")
                .email("test.user@domain.com")
                .orgRole(OrgRole.MEMBER)
                .build();

        var addMemberResult = AddMemberResult.builder()
                .status(AddMemberResult.ResponseStatus.ADDED)
                .email(callerEmail)
                .member(orgMemberDto)
                .build();

        when(orgRepository.findById(orgId)).thenReturn(Optional.of(org));
        when(userRepository.findByEmail(request.getEmail())).thenReturn(Optional.of(user));
        when(membershipRepository.existsByOrganizationIdAndUserId(orgId, newUserId)).thenReturn(false);
        when(membershipRepository.save(any(OrgMembership.class))).thenReturn(orgMembership);
        when(membershipMapper.toMemberDto(orgMembership)).thenReturn(orgMemberDto);

        // Act
        var result = orgService.addMemberToOrganizationByEmail(orgId, callerEmail, request);

        // Assert
        assertThat(result).isEqualTo(addMemberResult);
    }

    @Test
    void shouldInviteAMemberToOrganizationByEmail() {
        // Arrange
        var orgId = UUID.randomUUID();
        var org = Organization.builder()
                .id(orgId)
                .name("TEST ORGANIZATION")
                .slug("test-organization")
                .build();

        var callerEmail = "test.admin@domain.com";

        var request = AddMemberToOrgRequest.builder()
                .email("test.user@domain.com")
                .orgRole(OrgRole.MEMBER)
                .build();

        var addMemberResult = AddMemberResult.builder()
                .status(AddMemberResult.ResponseStatus.INVITED)
                .email("test.user@domain.com")
                .build();

        when(orgRepository.findById(orgId)).thenReturn(Optional.of(org));
        when(userRepository.findByEmail(request.getEmail())).thenReturn(Optional.empty());

        // Act
        var result = orgService.addMemberToOrganizationByEmail(orgId, callerEmail, request);

        // Assert
        assertThat(result).isEqualTo(addMemberResult);

        var captor = ArgumentCaptor.forClass(CreateInvitationRequest.class);
        verify(invitationService).createInvitation(captor.capture(), eq(callerEmail));
        assertThat(captor.getValue().getEmail()).isEqualTo("test.user@domain.com");
        assertThat(captor.getValue().getOrgId()).isEqualTo(orgId);
        assertThat(captor.getValue().getOrgRole()).isEqualTo(OrgRole.MEMBER);
        verify(membershipRepository, never()).save(any());
    }

    @Test
    void shouldAddMemberToOrganizationByEmailWithOrgAdminRole() {
        // Arrange
        var orgId = UUID.randomUUID();
        var callerEmail = "test.user@domain.com";
        var newUserId = UUID.randomUUID();

        var request = AddMemberToOrgRequest.builder()
                .email("test.user@domain.com")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        var user = User.builder()
                .id(newUserId)
                .name("Test User")
                .email("test.user@domain.com")
                .role(Role.USER)
                .build();

        var org = Organization.builder()
                .id(orgId)
                .name("TEST ORGANIZATION")
                .slug("test-organization")
                .build();

        var orgMembershipId = UUID.randomUUID();
        var orgMembership = OrgMembership.builder()
                .user(user)
                .organization(org)
                .orgRole(OrgRole.ORG_ADMIN)
                .id(orgMembershipId)
                .build();

        var orgMemberDto = OrgMemberDto.builder()
                .userId(newUserId)
                .name("TEST USER")
                .email("test.user@domain.com")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        var addMemberResult = AddMemberResult.builder()
                .status(AddMemberResult.ResponseStatus.ADDED)
                .email(callerEmail)
                .member(orgMemberDto)
                .build();

        when(orgRepository.findById(orgId)).thenReturn(Optional.of(org));
        when(userRepository.findByEmail(request.getEmail())).thenReturn(Optional.of(user));
        when(membershipRepository.existsByOrganizationIdAndUserId(orgId, newUserId)).thenReturn(false);
        when(membershipRepository.save(any(OrgMembership.class))).thenReturn(orgMembership);
        when(membershipMapper.toMemberDto(orgMembership)).thenReturn(orgMemberDto);

        // Act
        var result = orgService.addMemberToOrganizationByEmail(orgId, callerEmail, request);

        // Assert
        assertThat(result).isEqualTo(addMemberResult);
    }

    @Test
    void shouldNotAddMemberToOrganizationByEmailOrgNotFound() {
        // Arrange
        var orgId = UUID.randomUUID();
        var request = AddMemberToOrgRequest.builder()
                .email("test.user@domain.com")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        when(orgRepository.findById(orgId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(OrganizationNotFoundException.class,
                () -> orgService.addMemberToOrganizationByEmail(orgId, "caller@domain.com", request));
        verify(membershipRepository, never()).save(any());
    }

    @Test
    void shouldNotAddMemberToOrganizationByEmailUserExistsInOrg() {
        // Arrange
        var orgId = UUID.randomUUID();
        var newUserId = UUID.randomUUID();

        var user = User.builder()
                .id(newUserId)
                .name("Test User")
                .email("test.user@domain.com")
                .role(Role.USER)
                .build();

        var request = AddMemberToOrgRequest.builder()
                .email("test.user@domain.com")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        var org = Organization.builder()
                .id(orgId)
                .name("TEST ORGANIZATION")
                .slug("test-organization")
                .build();

        when(orgRepository.findById(orgId)).thenReturn(Optional.of(org));
        when(userRepository.findByEmail(request.getEmail())).thenReturn(Optional.of(user));
        when(membershipRepository.existsByOrganizationIdAndUserId(orgId, user.getId())).thenReturn(true);

        // Act && Assert
        assertThrows(UserExistsInOrganizationException.class, () -> orgService.addMemberToOrganizationByEmail(orgId, "test.user@domain.com", request));
        verify(membershipRepository, never()).save(any());
    }

    @Test
    void shouldPromoteMemberToOrgAdmin() {
        // Arrange
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var request = UpdateMemberRoleRequest.builder()
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        var user = User.builder()
                .id(targetUserId)
                .name("Test User")
                .email("test.user@domain.com")
                .role(Role.USER)
                .build();

        var org = Organization.builder()
                .id(orgId)
                .name("TEST ORGANIZATION")
                .slug("test-organization")
                .build();

        var orgMembershipId = UUID.randomUUID();
        var orgMembership = OrgMembership.builder()
                .user(user)
                .organization(org)
                .orgRole(OrgRole.ORG_ADMIN)
                .id(orgMembershipId)
                .build();

        var orgMemberDto = OrgMemberDto.builder()
                .userId(targetUserId)
                .name("TEST USER")
                .email("test.user@domain.com")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        var targetMembership = OrgMembership.builder().organization(org).orgRole(OrgRole.MEMBER).build();
        when(membershipRepository.findByOrganizationIdAndUserId(orgId, targetUserId)).thenReturn(Optional.of(targetMembership));
        when(membershipRepository.save(any(OrgMembership.class))).thenReturn(orgMembership);
        when(membershipMapper.toMemberDto(orgMembership)).thenReturn(orgMemberDto);

        // Act
        var result = orgService.updateMemberRole(orgId, targetUserId, request);

        // Assert
        assertThat(result).isEqualTo(orgMemberDto);
    }

    @Test
    void shouldDemoteOrgAdminWhenOthersRemain() {
        // Arrange
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var request = UpdateMemberRoleRequest.builder()
                .orgRole(OrgRole.MEMBER)
                .build();

        var user = User.builder()
                .id(targetUserId)
                .name("Test User")
                .email("test.user@domain.com")
                .role(Role.USER)
                .build();

        var org = Organization.builder()
                .id(orgId)
                .name("TEST ORGANIZATION")
                .slug("test-organization")
                .build();

        var orgMembershipId = UUID.randomUUID();
        var orgMembership = OrgMembership.builder()
                .id(orgMembershipId)
                .user(user)
                .organization(org)
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        var orgMemberDto = OrgMemberDto.builder()
                .userId(targetUserId)
                .name("TEST USER")
                .email("test.user@domain.com")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, targetUserId)).thenReturn(Optional.of(orgMembership));
        when(membershipRepository.save(any(OrgMembership.class))).thenReturn(orgMembership);
        when(membershipMapper.toMemberDto(orgMembership)).thenReturn(orgMemberDto);
        when(membershipRepository.countByOrganizationIdAndOrgRole(orgId, OrgRole.ORG_ADMIN)).thenReturn(2L);

        // Act
        var result = orgService.updateMemberRole(orgId, targetUserId, request);

        // Assert
        assertThat(result).isEqualTo(orgMemberDto);

    }

    @Test
    void shouldNotUpdateAMemberRoleLastOrgAdmin() {
        // Arrange
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var request = UpdateMemberRoleRequest.builder()
                .orgRole(OrgRole.MEMBER)
                .build();

        var user = User.builder()
                .id(targetUserId)
                .name("Test User")
                .email("test.user@domain.com")
                .role(Role.USER)
                .build();

        var org = Organization.builder()
                .id(orgId)
                .name("TEST ORGANIZATION")
                .slug("test-organization")
                .build();

        var orgMembershipId = UUID.randomUUID();
        var orgMembership = OrgMembership.builder()
                .user(user)
                .organization(org)
                .orgRole(OrgRole.ORG_ADMIN)
                .id(orgMembershipId)
                .build();

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, targetUserId)).thenReturn(Optional.of(orgMembership));
        when(membershipRepository.countByOrganizationIdAndOrgRole(orgId, OrgRole.ORG_ADMIN)).thenReturn(1L);

        // Act

        // Assert
        assertThrows(LastOrgAdminException.class, () -> orgService.updateMemberRole(orgId, targetUserId, request));
        verify(membershipRepository, never()).save(any());
    }

    @Test
    void shouldNotUpdateAMemberNotFound() {
        // Arrange
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var request = UpdateMemberRoleRequest.builder()
                .orgRole(OrgRole.MEMBER)
                .build();

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, targetUserId)).thenReturn(Optional.empty());

        // Act

        // Assert
        assertThrows(MemberNotFoundException.class, () -> orgService.updateMemberRole(orgId, targetUserId, request));
        verify(membershipRepository, never()).save(any());
    }

    @Test
    void shouldRemoveMember() {
        // Arrange
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var org = Organization.builder()
                .id(orgId)
                .name("Unit Test Organization1")
                .slug("unit-test-organization1")
                .build();

        var orgMembership = OrgMembership.builder()
                .organization(org)
                .orgRole(OrgRole.MEMBER)
                .build();

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, targetUserId)).thenReturn(Optional.of(orgMembership));

        // Act
        orgService.removeMember(orgId, targetUserId);

        //Assert
        verify(membershipRepository).delete(orgMembership);
    }

    @Test
    void shouldRemoveOrgAdmin() {
        // Arrange
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var org = Organization.builder()
                .id(orgId)
                .name("Unit Test Organization1")
                .slug("unit-test-organization1")
                .build();

        var orgMembership = OrgMembership.builder()
                .organization(org)
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, targetUserId)).thenReturn(Optional.of(orgMembership));
        when(membershipRepository.countByOrganizationIdAndOrgRole(orgId, OrgRole.ORG_ADMIN)).thenReturn(2L);

        // Act
        orgService.removeMember(orgId, targetUserId);

        //Assert
        verify(membershipRepository).delete(orgMembership);
    }

    @Test
    void shouldNotRemoveMemberOrgLastAdmin() {
        // Arrange
        var orgId = UUID.randomUUID();
        var callerId = UUID.randomUUID();

        var org = Organization.builder()
                .id(orgId)
                .name("Unit Test Organization1")
                .slug("unit-test-organization1")
                .build();

        var orgMembership = OrgMembership.builder()
                .organization(org)
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, callerId)).thenReturn(Optional.of(orgMembership));
        when(membershipRepository.countByOrganizationIdAndOrgRole(orgId, OrgRole.ORG_ADMIN)).thenReturn(1L);

        // Act

        //Assert
        assertThrows(LastOrgAdminException.class, () -> orgService.removeMember(orgId, callerId));
        verify(membershipRepository, never()).delete(any());
    }

    @Test
    void shouldNotAddMemberToPersonalOrg() {
        var orgId = UUID.randomUUID();
        var callerEmail = "caller@domain.com";
        var request = AddMemberToOrgRequest.builder()
                .email(callerEmail)
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        var org = Organization.builder().id(orgId).ownerUserId(UUID.randomUUID()).build();
        when(orgRepository.findById(orgId)).thenReturn(Optional.of(org));

        assertThrows(PersonalOrgMembershipException.class,
                () -> orgService.addMemberToOrganizationByEmail(orgId, callerEmail, request));
        verifyNoInteractions(invitationService);
        verify(membershipRepository, never()).save(any());
    }

    @Test
    void shouldUpdateOrgAdminToOrgAdminWithoutCountCheck() {
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var org = Organization.builder()
                .id(orgId)
                .name("Unit Test Organization1")
                .slug("unit-test-organization1")
                .build();

        var adminMembership = OrgMembership.builder()
                .organization(org)
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        var dto = OrgMemberDto.builder()
                .orgRole(OrgRole.ORG_ADMIN)
                .userId(UUID.randomUUID())
                .email("test.user@domain.com")
                .name("Test User")
                .build();

        var adminRequest = UpdateMemberRoleRequest.builder()
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        // target is ORG_ADMIN, request is ORG_ADMIN
        when(membershipRepository.findByOrganizationIdAndUserId(orgId, targetUserId))
                .thenReturn(Optional.of(adminMembership));
        when(membershipRepository.save(adminMembership)).thenReturn(adminMembership);
        when(membershipMapper.toMemberDto(adminMembership)).thenReturn(dto);

        var result = orgService.updateMemberRole(orgId, targetUserId, adminRequest);

        assertThat(result).isEqualTo(dto);
        verify(membershipRepository, never()).countByOrganizationIdAndOrgRole(any(), any());
    }
}