package org.dodds.nfrapi.report;

import lombok.AllArgsConstructor;
import org.dodds.nfrapi.requirement.*;
import org.dodds.nfrapi.users.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@AllArgsConstructor
@Service
@Transactional(readOnly = true)
public class ReportService {

    private final ReportRepository reportRepository;
    private final ReportMapper reportMapper;
    private final MeasurementMapper measurementMapper;
    private final RequirementRepository requirementRepository;
    private final RequirementMapper requirementMapper;
    private final UserRepository userRepository;

    public List<ReportDto> getAllReportsForOrg(UUID orgId, String sortBy) {
        if (sortBy == null || !Set.of("name", "createdAt").contains(sortBy))
            sortBy = "name";

        return reportRepository.findAllByOrgId(orgId, Sort.by(sortBy)).stream()
                .map(this::toFullDto)
                .toList();
    }

    public ReportDto getReport(UUID orgId, UUID reportId) {
        var report = reportRepository.findByIdAndOrgId(reportId, orgId)
                .orElseThrow(ReportNotFoundException::new);
        return toFullDto(report);
    }

    @Transactional
    public ReportDto createReport(UUID orgId, UUID userId, CreateReportRequest request) {
        if(reportRepository.existsByOrgIdAndName(orgId, request.getName())) {
            throw new DuplicateReportException();
        }
        var report = reportMapper.toEntity(request);

        report.setOrgId(orgId);
        report.setUserId(userId);
        report.setReportRequirements(loadRequirements(request.getRequirementIds()));
        request.getMeasurements().forEach(m -> {
            var measure = measurementMapper.toEntity(m);
            measure.setReport(report);
            report.getMeasurements().add(measure);
        });
        reportRepository.saveAndFlush(report);
        return toFullDto(report);
    }

    @Transactional
    public ReportDto updateReport(UUID orgId, UUID reportId, UpdateReportRequest request) {
        if(reportRepository.existsByOrgIdAndNameAndIdNot(orgId, request.getName(), reportId))
            throw new DuplicateReportException();

        var report = reportRepository.findByIdAndOrgId(reportId, orgId).orElseThrow(ReportNotFoundException::new);
        reportMapper.update(request, report);

        report.setReportRequirements(loadRequirements(request.getRequirementIds()));

        report.getMeasurements().clear();
        request.getMeasurements().forEach(m -> {
            var measure = measurementMapper.toEntity(m);
            measure.setReport(report);
            report.getMeasurements().add(measure);
        });

        reportRepository.save(report);
        return toFullDto(report);
    }

    @Transactional
    public void deleteReport(UUID orgId, UUID reportId) {
        var report = reportRepository.findByIdAndOrgId(reportId, orgId)
                .orElseThrow(ReportNotFoundException::new);
        reportRepository.delete(report);
    }

    private Set<Requirement> loadRequirements(Collection<UUID> ids) {
        var uniqueIds = new HashSet<>(ids);
        var requirements = requirementRepository.findAllById(uniqueIds);
        if (requirements.size() != uniqueIds.size()) {
            throw new RequirementNotFoundException();
        }
        return new HashSet<>(requirements);
    }

    private ReportDto toFullDto(Report report) {
        ReportDto dto = reportMapper.toDto(report);

        if (report.getUserId() != null) {
            userRepository.findById(report.getUserId()).ifPresent(u -> dto.setUserName(u.getName()));
        }

        var requirementDtos = report.getReportRequirements().stream()
                .map(requirementMapper::toDto)
                .toList();
        dto.setRequirements(requirementDtos);

        var measurementDtos = report.getMeasurements().stream()
                .map(measurementMapper::toDto)
                .toList();
        dto.setMeasurements(measurementDtos);

        return dto;
    }

}
