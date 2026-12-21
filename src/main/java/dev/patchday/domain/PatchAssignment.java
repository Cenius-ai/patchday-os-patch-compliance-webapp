package dev.patchday.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/** The join row that says "this erratum is (or was) due on this host". */
@Entity
@Table(name = "patch_assignment",
        uniqueConstraints = @UniqueConstraint(name = "uk_patch_host_errata", columnNames = {"host_id", "errata_id"}))
public class PatchAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "host_id", nullable = false)
    private Host host;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "errata_id", nullable = false)
    private Errata errata;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PatchStatus status = PatchStatus.PENDING;

    @Column(name = "assigned_at", nullable = false)
    private Instant assignedAt = Instant.now();

    @Column(name = "applied_at")
    private Instant appliedAt;

    public PatchAssignment() {
    }

    public PatchAssignment(Host host, Errata errata, PatchStatus status, Instant assignedAt) {
        this.host = host;
        this.errata = errata;
        this.status = status;
        this.assignedAt = assignedAt;
        if (status == PatchStatus.APPLIED) {
            this.appliedAt = assignedAt;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Host getHost() {
        return host;
    }

    public void setHost(Host host) {
        this.host = host;
    }

    public Errata getErrata() {
        return errata;
    }

    public void setErrata(Errata errata) {
        this.errata = errata;
    }

    public PatchStatus getStatus() {
        return status;
    }

    public void setStatus(PatchStatus status) {
        this.status = status;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public void setAssignedAt(Instant assignedAt) {
        this.assignedAt = assignedAt;
    }

    public Instant getAppliedAt() {
        return appliedAt;
    }

    public void setAppliedAt(Instant appliedAt) {
        this.appliedAt = appliedAt;
    }
}
