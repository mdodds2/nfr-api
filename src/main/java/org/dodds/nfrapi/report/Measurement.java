package org.dodds.nfrapi.report;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "measurements")
public class Measurement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @Column(name = "requirementId")
    private UUID requirementId;

    @Column(name = "targetValue")
    private String targetValue;

    @Column(name = "thresholdValue")
    private String thresholdValue;

    @Column(name = "unit")
    private String unit;

    @Column(name = "measurement_method")
    private String measurementMethod;

    @Column(name = "stimulus")
    private String trigger;

    @Column(name = "context")
    private String context;

    @Column(name = "system_response")
    private String systemResponse;

    @Column(name = "owner")
    private String owner;

    @Column(name = "acceptance_criteria")
    private String acceptanceCriteria;

    @Column(name = "notes")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdMoment;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedMoment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id")
    private Report report;
}
