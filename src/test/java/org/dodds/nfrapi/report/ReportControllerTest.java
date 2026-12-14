package org.dodds.nfrapi.report;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.dodds.nfrapi.authentication.JwtService;
import org.dodds.nfrapi.authentication.UserPrincipal;
import org.dodds.nfrapi.org.OrgAccessGuard;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReportController.class)
@AutoConfigureMockMvc(addFilters = false)   // skip JWT/security filters for now
@Import(ReportControllerTest.MethodSecurityConfig.class)
public class ReportControllerTest {

    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityConfig { }

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @MockitoBean
    ReportService reportService;

    @MockitoBean(name = "orgAccessGuard")
    OrgAccessGuard orgAccessGuard;

    @MockitoBean
    JwtService jwtService;   // JwtAuthenticationFilter is a @Component and needs it

    private final UUID userId = UUID.randomUUID();
    //private final String userEmail = "test.user@domain.com";

    @BeforeEach
    void setUp() {
        loginAs(userId, "test.user@domain.com");
        when(orgAccessGuard.isMember(any(), any())).thenReturn(true);
        when(orgAccessGuard.isAdmin(any(), any())).thenReturn(true);
    }
    
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(UUID id, String email) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        new UserPrincipal(id, email),
                        null,
                        List.of()
                )
        );
    }

    @Test
    void shouldGetAReport() throws Exception {
        var orgId = UUID.randomUUID();
        var reportId = UUID.randomUUID();
        var reportDto = ReportDto.builder().id(reportId).name("Report 1").build();

        when(reportService.getReport(orgId, reportId)).thenReturn(reportDto);

        mockMvc.perform((get("/organizations/{orgId}/reports/{id}", orgId, reportId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(reportId.toString()));
    }

    @Test
    void shouldGetAllReportsForAnOrg() throws Exception {
        var reportId = UUID.randomUUID();
        var orgId = UUID.randomUUID();
        var reportDto = ReportDto.builder().id(reportId).name("Report 1").build();

        when(reportService.getAllReportsForOrg(orgId, "name")).thenReturn(List.of(reportDto));

        mockMvc.perform((get("/organizations/{orgId}/reports", orgId).param("sort", "name")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(reportId.toString()));
    }

    @Test
    void shouldGetAllReportsForAnOrgDefaultSort() throws Exception {
        var reportId = UUID.randomUUID();
        var orgId = UUID.randomUUID();
        var reportDto = ReportDto.builder().id(reportId).name("Report 1").build();

        when(reportService.getAllReportsForOrg(orgId, "")).thenReturn(List.of(reportDto));

        mockMvc.perform((get("/organizations/{orgId}/reports", orgId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(reportId.toString()));
    }

    @Test
    void shouldNotGetAReportNotFound() throws Exception {
        var orgId = UUID.randomUUID();
        var reportId = UUID.randomUUID();

        when(reportService.getReport(orgId, reportId)).thenThrow(new ReportNotFoundException());

        mockMvc.perform((get("/organizations/{orgId}/reports/{id}", orgId, reportId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldCreateAReport() throws Exception {
        var request = CreateReportRequest.builder()
                        .name("report1")
                        .description("some description")
                        .build();

        var id = UUID.randomUUID();
        var orgId = UUID.randomUUID();
        var dto = ReportDto.builder()
                        .id(id)
                        .name("report1")
                        .description("some description")
                        .build();

        when(reportService.createReport(orgId, userId, request)).thenReturn(dto);

        mockMvc.perform((post("/organizations/{orgId}/reports", orgId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/organizations/" + orgId + "/reports/" + id)))
                .andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void shouldNotCreateAReportInvalidRequest() throws Exception {
        var orgId = UUID.randomUUID();
        var request = CreateReportRequest.builder().description("no name or user").build();
        mockMvc.perform(post("/organizations/{orgId}/reports", orgId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
        verify(reportService, never()).createReport(any(), any(), any());
    }

    @Test
    void shouldNotCreateAReportDuplicate() throws Exception {
        var request = CreateReportRequest.builder()
                .name("report1")
                .description("some description")
                .build();

        when(reportService.createReport(any(), any(),any())).thenThrow(new DuplicateReportException());

        mockMvc.perform((post("/organizations/{orgId}/reports", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldUpdateAReport() throws Exception {
        var request = UpdateReportRequest.builder()
                .name("report1")
                .description("some description changed")
                .build();

        var orgId = UUID.randomUUID();
        var reportId = UUID.randomUUID();
        var dto = ReportDto.builder()
                .id(reportId)
                .userId(userId)
                .name("report1")
                .description("some description changed")
                .build();

        when(reportService.updateReport(eq(orgId), eq(reportId), any())).thenReturn(dto);

        mockMvc.perform(put("/organizations/{orgId}/reports/{id}", orgId, reportId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(reportId.toString()));
    }

    @Test
    void shouldNotUpdateAReportNotFound() throws Exception {
        var request = UpdateReportRequest.builder()
                .name("report1")
                .description("some description changed")
                .build();

        var orgId = UUID.randomUUID();
        var reportId = UUID.randomUUID();

        when(reportService.updateReport(eq(orgId), eq(reportId), any())).thenThrow(new ReportNotFoundException());

        mockMvc.perform(put("/organizations/{orgId}/reports/{id}", orgId, reportId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldNotUpdateAReportBadRequest() throws Exception {
        var orgId = UUID.randomUUID();
        var reportId = UUID.randomUUID();
        var request = UpdateReportRequest.builder().build();

        mockMvc.perform(put("/organizations/{orgId}/reports/{reportId}", orgId, reportId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
        verify(reportService, never()).updateReport(any(), any(), any());
    }

    @Test
    void shouldDeleteReport() throws Exception {
        var reportId = UUID.randomUUID();
        var orgId = UUID.randomUUID();

        doNothing().when(reportService).deleteReport(reportId, userId);

        mockMvc.perform(delete("/organizations/{orgId}/reports/{id}", orgId, reportId))
                .andExpect(status().isNoContent());
        verify(reportService).deleteReport(any(), any());
    }

    @Test
    void shouldNotDeleteReportNotFound() throws Exception {
        var orgId = UUID.randomUUID();
        var reportId = UUID.randomUUID();

        doThrow(new ReportNotFoundException()).when(reportService).deleteReport(orgId, reportId);

        mockMvc.perform(delete("/organizations/{orgId}/reports/{id}", orgId, reportId))
                .andExpect(status().isNotFound());
        verify(reportService).deleteReport(any(), any());
    }

    @Test
    void shouldNotCreateAReportBlankName() throws Exception {
        var request = CreateReportRequest.builder()
                .name("")
                .description("some description")
                .build();

        mockMvc.perform((post("/organizations/{orgId}/reports", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
        verify(reportService, never()).createReport(any(), any(), any());
    }

    @Test
    void shouldNotUpdateAReportBlankName() throws Exception {
        var request = UpdateReportRequest.builder()
                .name("")
                .description("some description")
                .build();

        var orgId = UUID.randomUUID();
        var reportId = UUID.randomUUID();

        mockMvc.perform((put("/organizations/{orgId}/reports/{id}", orgId, reportId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
        verify(reportService, never()).updateReport(any(), any(), any());
    }

    @Test
    void shouldNotCreateAReportBlankDescription() throws Exception {
        var request = CreateReportRequest.builder()
                .name("report1")
                .description("")
                .build();

        mockMvc.perform((post("/organizations/{orgId}/reports", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("description: must not be blank"));

        verify(reportService, never()).createReport(any(), any(), any());
    }

    @Test
    void shouldNotUpdateAReportBlankDescription() throws Exception {
        var request = UpdateReportRequest.builder()
                .name("report1")
                .description("")
                .build();

        var orgId = UUID.randomUUID();
        var reportId = UUID.randomUUID();

        mockMvc.perform((put("/organizations/{orgId}/reports/{id}", orgId, reportId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
        verify(reportService, never()).updateReport(any(), any(), any());
    }

    @Test
    void shouldNotGetAReportForbidden() throws Exception {
        var orgId = UUID.randomUUID();
        var reportId = UUID.randomUUID();

        when(orgAccessGuard.isMember(eq(orgId), any())).thenReturn(false);

        mockMvc.perform((get("/organizations/{orgId}/reports/{id}", orgId, reportId)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reportService);
    }
}
