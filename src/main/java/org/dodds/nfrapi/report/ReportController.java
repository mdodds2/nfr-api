package org.dodds.nfrapi.report;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.dodds.nfrapi.authentication.UserPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.UUID;

@PreAuthorize("@orgAccessGuard.isMember(#orgId, authentication)")
@RestController
@AllArgsConstructor
@RequestMapping("/organizations/{orgId}/reports")
@Tag(name = "Reports", description = "Reports controller description")
public class ReportController {

    private final ReportService reportService;

    @PostMapping
    public ResponseEntity<ReportDto> createReport(
            @PathVariable UUID orgId,
            @Valid @RequestBody CreateReportRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            UriComponentsBuilder uriBuilder) {
        var reportDto = reportService.createReport(orgId, userPrincipal.userId(), request);
        var uri = uriBuilder.path("/organizations/{orgId}/reports/{reportId}").buildAndExpand(orgId, reportDto.getId()).toUri();
        return ResponseEntity.created(uri).body(reportDto);
    }

    @GetMapping
    public List<ReportDto> getAllReportsForOrg(
            @PathVariable UUID orgId,
            @RequestParam(required = false, defaultValue = "", name = "sort") String sortBy) {
        return reportService.getAllReportsForOrg(orgId, sortBy);
    }

    @GetMapping("/{reportId}")
    public ReportDto getReport(
            @PathVariable UUID orgId,
            @PathVariable UUID reportId) {
        return reportService.getReport(orgId, reportId);
    }

    @PutMapping("/{reportId}")
    public ReportDto updateReport(
            @PathVariable UUID orgId,
            @PathVariable UUID reportId,
            @Valid @RequestBody UpdateReportRequest request) {
        return reportService.updateReport(orgId, reportId, request);
    }

    @PreAuthorize("@orgAccessGuard.isAdmin(#orgId, authentication)")
    @DeleteMapping("/{reportId}")
    public ResponseEntity<Void> deleteReport(
            @PathVariable UUID orgId,
            @PathVariable UUID reportId) {
        reportService.deleteReport(orgId, reportId);
        return ResponseEntity.noContent().build();
    }

}
