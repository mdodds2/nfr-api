package org.dodds.nfrapi.report;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReportRepository extends JpaRepository<Report, UUID> {
    boolean existsByOrgIdAndName(UUID userId, String name);
    List<Report> findAllByUserId(UUID userId, Sort sortBy);
    List<Report> findAllByOrgId(UUID orgId, Sort sortBy);
    Optional<Report> findByIdAndOrgId(UUID id, UUID orgId);
    boolean existsByReportRequirementsId(UUID requirementId);
    boolean existsByOrgIdAndNameAndIdNot(UUID orgId, String name, UUID id);
    void deleteByOrgId(UUID orgId);
}
