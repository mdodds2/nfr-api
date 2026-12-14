package org.dodds.nfrapi.report;

import org.dodds.nfrapi.requirement.*;
import org.dodds.nfrapi.users.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    ReportRepository reportRepository;

    @Mock
    RequirementRepository requirementRepository;

    @Mock
    UserRepository userRepository;

    @Mock
    ReportMapper reportMapper;

    @Mock
    RequirementMapper requirementMapper;

    @Mock
    MeasurementMapper measurementMapper;

    @InjectMocks
    ReportService reportService;

    @DisplayName("Should create a mock report without error")
    @Test
    void shouldCreateAReport() {

        // Arrange
        var userId = UUID.randomUUID();
        var orgId = UUID.randomUUID();
        var requirementId = UUID.randomUUID();
        var requirement = Requirement.builder().id(requirementId).title("Requirement 1").build();
        var requirementsDto = List.of(RequirementDto.builder().id(requirementId).title("Title 1").build());

        var measurement = Measurement.builder().id(UUID.randomUUID()).requirementId(requirementId).measurementMethod("method").build();
        var measurementDto = MeasurementDto.builder().id(UUID.randomUUID()).requirementId(requirementId).measurementMethod("method").build();
        var measurementsDto = List.of(measurementDto);

        CreateReportRequest request = CreateReportRequest.builder()
                .name("project name")
                .description("project description")
                .requirementIds(List.of(requirementId))
                .measurements(measurementsDto)
                .build();

        Report report = Report.builder().name(request.getName()).build();

        ReportDto dto = ReportDto.builder().
                id(UUID.randomUUID()).
                userId(userId).
                name(request.getName()).
                description(request.getDescription()).
                active(true).
                requirements(requirementsDto).
                measurements(measurementsDto).build();

        when(reportRepository.existsByOrgIdAndName(orgId, request.getName())).thenReturn(false);
        when(requirementRepository.findAllById(any())).thenReturn(List.of(requirement));
        when(reportMapper.toEntity(request)).thenReturn(report);
        when(reportMapper.toDto(report)).thenReturn(dto);
        when(measurementMapper.toEntity(measurementDto)).thenReturn(measurement);

        // Act
        ReportDto result = reportService.createReport(orgId, userId, request);

        // Assert
        assertEquals(request.getName(), result.getName());
        assertEquals(userId, result.getUserId());

        var captor = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getMeasurements()).hasSize(1);
    }

    @DisplayName("shouldThrowDuplicateReportWhenNameExistsForUser")
    @Test
    void shouldThrowDuplicateReportWhenNameExistsForUser() {
        // Arrange
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        CreateReportRequest request = CreateReportRequest.builder()
                .name("project name")
                .description("project description")
                .requirementIds(List.of())
                .measurements(List.of())
                .build();

        when(reportRepository.existsByOrgIdAndName(any(), any())).thenReturn(true);

        // Act

        // Assert
        assertThrows(DuplicateReportException.class, () -> reportService.createReport(orgId, userId, request));
        verify(reportRepository, never()).saveAndFlush(any());
    }

    @DisplayName("Should return a report")
    @Test
    void shouldReturnReportWhenIdExists() {
        UUID reportId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        Requirement requirement = Requirement.builder().id(UUID.randomUUID()).build();
        Measurement measurement = Measurement.builder().id(UUID.randomUUID()).build();
        Report report = Report.builder()
                .id(reportId)
                .userId(UUID.randomUUID())
                .name("report name")
                .reportRequirements(Set.of(requirement))
                .measurements(Set.of(measurement)).build();

        RequirementDto requirementDto = RequirementDto.builder().id(requirement.getId()).build();
        MeasurementDto measurementDto = new MeasurementDto(/* fill in its fields */);

        when(reportRepository.findByIdAndOrgId(reportId, orgId)).thenReturn(Optional.of(report));
        when(reportMapper.toDto(report)).thenReturn(ReportDto.builder().id(UUID.randomUUID()).build());
        when(requirementMapper.toDto(requirement)).thenReturn(requirementDto);
        when(measurementMapper.toDto(measurement)).thenReturn(measurementDto);
        ReportDto result = reportService.getReport(orgId, reportId);

        assertThat(result.getRequirements()).containsExactly(requirementDto);
        assertThat(result.getMeasurements()).containsExactly(measurementDto);
    }

    @DisplayName("Get report - not found")
    @Test
    void getReportNotFound() {
        // Arrange
        UUID orgId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        when(reportRepository.findByIdAndOrgId(reportId, orgId)).thenReturn(Optional.empty());

        // Act

        // Assert
        assertThrows(ReportNotFoundException.class, () -> reportService.getReport(orgId, reportId));
    }

    @DisplayName("Create report with an unknown requirement id")
    @Test
    void createReportWithAnUnknownRequirementId() {
        // Arrange
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UUID unknownReqtId = UUID.randomUUID();
        CreateReportRequest request = CreateReportRequest.builder()
                .name("project name")
                .description("project description")
                .requirementIds(List.of(unknownReqtId))
                .measurements(List.of())
                .build();

        Report report = Report.builder().name(request.getName()).build();

        when(reportRepository.existsByOrgIdAndName(any(), any())).thenReturn(false);
        when(reportMapper.toEntity(request)).thenReturn(report);

        // Act + Assert
        assertThrows(RequirementNotFoundException.class, () -> reportService.createReport(orgId, userId, request));
        verify(reportRepository, never()).saveAndFlush(any());
    }

    @DisplayName("Delete report - report found")
    @Test
    void deleteReportFound() {
        // Arrange
        UUID orgId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        Report report = Report.builder()
                .id(reportId)
                .userId(UUID.randomUUID())
                .name("report name")
                .build();

        when(reportRepository.findByIdAndOrgId(reportId, orgId)).thenReturn(Optional.of(report));

        // Act
        reportService.deleteReport(orgId, reportId);

        // Assert
        verify(reportRepository).delete(report);
    }

    @DisplayName("Delete report - report not found")
    @Test
    void deleteReportNotFound() {
        // Arrange
        UUID reportId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        Report report = Report.builder()
                .id(reportId)
                .name("report name")
                .build();

        when(reportRepository.findByIdAndOrgId(reportId, orgId)).thenReturn(Optional.empty());

        // Act

        // Assert
        assertThrows(ReportNotFoundException.class, () -> reportService.deleteReport(orgId, reportId));
        verify(reportRepository, never()).delete(report);
    }

    @Test
    void shouldUpdateReport() {
        // Arrange
        var reportId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var orgId = UUID.randomUUID();
        var requirementId = UUID.randomUUID();
        var requirement = Requirement.builder().id(requirementId).title("Requirement 1").build();
        var requirementsDto = List.of(RequirementDto.builder().id(requirementId).title("Title 1").build());

        var measurement = Measurement.builder().id(UUID.randomUUID()).requirementId(requirementId).measurementMethod("method").build();
        var measurementDto = MeasurementDto.builder().id(UUID.randomUUID()).requirementId(requirementId).measurementMethod("method").build();
        var measurementsDto = List.of(measurementDto);

        Report report = Report.builder()
                .id(reportId)
                .userId(userId)
                .name("report name")
                .build();

        UpdateReportRequest request = UpdateReportRequest.builder()
                .name("report name")
                .description("reportDescription")
                .requirementIds(List.of(requirementId))
                .measurements(measurementsDto)
                .build();

        ReportDto reportDto = ReportDto.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .name("report name")
                .description("report description")
                .active(true)
                .requirements(requirementsDto)
                .measurements(measurementsDto)
                .build();

        when(reportRepository.existsByOrgIdAndNameAndIdNot(orgId, "report name", reportId)).thenReturn(false);
        when(reportRepository.findByIdAndOrgId(reportId, orgId)).thenReturn(Optional.of(report));
        when(requirementRepository.findAllById(any())).thenReturn(List.of(requirement));
        when(reportMapper.toDto(report)).thenReturn(reportDto);
        when(measurementMapper.toEntity(measurementDto)).thenReturn(measurement);

        // Act
        ReportDto result = reportService.updateReport(orgId, reportId, request);

        // Assert
        assertEquals(userId, result.getUserId());
        verify(reportMapper).update(request, report);
        verify(reportRepository).save(report);
    }

    @DisplayName("Update report - report not found")
    @Test
    void shouldNotUpdateReportNotFound() {
        // Arrange
        var reportId = UUID.randomUUID();
        var orgId = UUID.randomUUID();
        var report = Report.builder()
                .id(reportId)
                .name("report name")
                .build();
        var request = UpdateReportRequest.builder()
                .name("report name")
                .description("reportDescription")
                .requirementIds(new ArrayList<>())
                .measurements(new ArrayList<>())
                .build();

        when(reportRepository.findByIdAndOrgId(reportId, orgId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ReportNotFoundException.class, () -> reportService.updateReport(orgId, reportId, request));
        verify(reportRepository, never()).save(report);
    }

    @Test
    void shouldGetAllReportsSortedByName() {
        var orgId = UUID.randomUUID();
        var requirement = Requirement.builder().id(UUID.randomUUID()).build();
        var measurement = Measurement.builder().id(UUID.randomUUID()).build();
        var report = Report.builder()
                .id(UUID.randomUUID())
                .name("report")
                .reportRequirements(Set.of(requirement))
                .measurements(Set.of(measurement))
                .build();
        var reportDto = ReportDto.builder().id(report.getId()).name("report").build();
        var requirementDto = RequirementDto.builder().id(requirement.getId()).build();
        var measurementDto = MeasurementDto.builder().id(measurement.getId()).build();

        when(reportRepository.findAllByOrgId(orgId, Sort.by("name"))).thenReturn(List.of(report));
        when(reportMapper.toDto(report)).thenReturn(reportDto);
        when(requirementMapper.toDto(requirement)).thenReturn(requirementDto);
        when(measurementMapper.toDto(measurement)).thenReturn(measurementDto);

        var result = reportService.getAllReportsForOrg(orgId, "name");

        assertThat(result).containsExactly(reportDto);
        assertThat(reportDto.getRequirements()).containsExactly(requirementDto);
        assertThat(reportDto.getMeasurements()).containsExactly(measurementDto);
     }

    @Test
    void shouldGetAllReportsSortedByCreatedAt() {
        var orgId = UUID.randomUUID();
        var requirement = Requirement.builder().id(UUID.randomUUID()).build();
        var measurement = Measurement.builder().id(UUID.randomUUID()).build();
        var report = Report.builder()
                .id(UUID.randomUUID())
                .name("report")
                .reportRequirements(Set.of(requirement))
                .measurements(Set.of(measurement))
                .build();
        var reportDto = ReportDto.builder().id(report.getId()).name("report").build();
        var requirementDto = RequirementDto.builder().id(requirement.getId()).build();
        var measurementDto = MeasurementDto.builder().id(measurement.getId()).build();

        when(reportRepository.findAllByOrgId(orgId, Sort.by("createdAt"))).thenReturn(List.of(report));
        when(reportMapper.toDto(report)).thenReturn(reportDto);
        when(requirementMapper.toDto(requirement)).thenReturn(requirementDto);
        when(measurementMapper.toDto(measurement)).thenReturn(measurementDto);

        var result = reportService.getAllReportsForOrg(orgId, "createdAt");

        assertThat(result).containsExactly(reportDto);
        assertThat(reportDto.getRequirements()).containsExactly(requirementDto);
        assertThat(reportDto.getMeasurements()).containsExactly(measurementDto);
    }

    @Test
    void shouldGetAllReportsSortedByOther() {
        var requirement = Requirement.builder().id(UUID.randomUUID()).build();
        var measurement = Measurement.builder().id(UUID.randomUUID()).build();
        var report = Report.builder()
                .id(UUID.randomUUID())
                .name("report")
                .reportRequirements(Set.of(requirement))
                .measurements(Set.of(measurement))
                .build();
        var reportDto = ReportDto.builder().id(report.getId()).name("report").build();
        var requirementDto = RequirementDto.builder().id(requirement.getId()).build();
        var measurementDto = MeasurementDto.builder().id(measurement.getId()).build();

        when(reportRepository.findAllByOrgId(any(), eq(Sort.by("name")))).thenReturn(List.of(report));
        when(reportMapper.toDto(report)).thenReturn(reportDto);
        when(requirementMapper.toDto(requirement)).thenReturn(requirementDto);
        when(measurementMapper.toDto(measurement)).thenReturn(measurementDto);

        var result = reportService.getAllReportsForOrg(UUID.randomUUID(), "other");

        assertThat(result).containsExactly(reportDto);
        assertThat(reportDto.getRequirements()).containsExactly(requirementDto);
        assertThat(reportDto.getMeasurements()).containsExactly(measurementDto);
    }

    @Test
    void shouldGetAllReportsSortedByNull() {
        var orgId = UUID.randomUUID();
        var requirement = Requirement.builder().id(UUID.randomUUID()).build();
        var measurement = Measurement.builder().id(UUID.randomUUID()).build();
        var report = Report.builder()
                .id(UUID.randomUUID())
                .name("report")
                .reportRequirements(Set.of(requirement))
                .measurements(Set.of(measurement))
                .build();
        var reportDto = ReportDto.builder().id(report.getId()).name("report").build();
        var requirementDto = RequirementDto.builder().id(requirement.getId()).build();
        var measurementDto = MeasurementDto.builder().id(measurement.getId()).build();

        when(reportRepository.findAllByOrgId(orgId, Sort.by("name"))).thenReturn(List.of(report));
        when(reportMapper.toDto(report)).thenReturn(reportDto);
        when(requirementMapper.toDto(requirement)).thenReturn(requirementDto);
        when(measurementMapper.toDto(measurement)).thenReturn(measurementDto);

        var result = reportService.getAllReportsForOrg(orgId, null);

        assertThat(result).containsExactly(reportDto);
        assertThat(reportDto.getRequirements()).containsExactly(requirementDto);
        assertThat(reportDto.getMeasurements()).containsExactly(measurementDto);
    }

    @Test
    void shouldNotCreateReportDuplicateName() {
        var orgId = UUID.randomUUID();
        var request = CreateReportRequest.builder().name("Dup").build();

        when(reportRepository.existsByOrgIdAndName(orgId, "Dup")).thenReturn(true);

        assertThrows(DuplicateReportException.class,
                () -> reportService.createReport(orgId, UUID.randomUUID(), request));
        verify(reportRepository, never()).saveAndFlush(any());
        verifyNoInteractions(reportMapper, requirementRepository);
    }

    @Test
    void shouldNotUpdateReportDuplicateName() {
        var orgId = UUID.randomUUID();
        var reportId = UUID.randomUUID();
        var request = UpdateReportRequest.builder().name("Dup").build();

        when(reportRepository.existsByOrgIdAndNameAndIdNot(orgId, "Dup", reportId)).thenReturn(true);

        assertThrows(DuplicateReportException.class,
                () -> reportService.updateReport(orgId, reportId, request));
        verify(reportRepository, never()).findByIdAndOrgId(any(), any());
        verify(reportRepository, never()).save(any());
    }
}
