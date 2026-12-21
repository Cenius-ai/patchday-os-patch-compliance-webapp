package dev.patchday.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/** A vendor advisory (RHSA, USN, SUSE-SU) that hosts may need patched. */
@Entity
@Table(name = "errata")
public class Errata {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "advisory_id", nullable = false, unique = true, length = 40)
    private String advisoryId;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 400)
    private String synopsis;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "patch_type", nullable = false, length = 20)
    private PatchType patchType;

    @Column(name = "issued_at", nullable = false)
    private LocalDate issuedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Errata() {
    }

    public Errata(String advisoryId, String title, String synopsis, Severity severity,
                  PatchType patchType, LocalDate issuedAt) {
        this.advisoryId = advisoryId;
        this.title = title;
        this.synopsis = synopsis;
        this.severity = severity;
        this.patchType = patchType;
        this.issuedAt = issuedAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAdvisoryId() {
        return advisoryId;
    }

    public void setAdvisoryId(String advisoryId) {
        this.advisoryId = advisoryId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSynopsis() {
        return synopsis;
    }

    public void setSynopsis(String synopsis) {
        this.synopsis = synopsis;
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    public PatchType getPatchType() {
        return patchType;
    }

    public void setPatchType(PatchType patchType) {
        this.patchType = patchType;
    }

    public LocalDate getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(LocalDate issuedAt) {
        this.issuedAt = issuedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
