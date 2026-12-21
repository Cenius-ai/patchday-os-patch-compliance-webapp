package dev.patchday.service;

import dev.patchday.domain.Errata;
import dev.patchday.domain.PatchAssignment;
import dev.patchday.domain.PatchType;
import dev.patchday.domain.PatchStatus;
import dev.patchday.domain.Severity;
import dev.patchday.dto.AffectedHost;
import dev.patchday.dto.ErrataRequest;
import dev.patchday.dto.ErrataResponse;
import dev.patchday.error.ApiException;
import dev.patchday.error.FieldErrors;
import dev.patchday.repository.ErrataRepository;
import dev.patchday.repository.PatchAssignmentRepository;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The erratum catalogue: grouped listing, per-advisory host impact, and CRUD. */
@Singleton
public class ErrataService {

    /** Assignments per erratum, split by status, in one grouped query. */
    private static final String IMPACT_COUNTS = """
            SELECT p.errata.id, p.status, COUNT(p) \
            FROM PatchAssignment p \
            GROUP BY p.errata.id, p.status""";

    private final ErrataRepository errata;
    private final PatchAssignmentRepository assignments;
    private final EntityManager entityManager;

    public ErrataService(ErrataRepository errata, PatchAssignmentRepository assignments,
                         EntityManager entityManager) {
        this.errata = errata;
        this.assignments = assignments;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public List<ErrataResponse> list(String severityFilter) {
        Severity severity = null;
        if (severityFilter != null && !severityFilter.isBlank()) {
            try {
                severity = Severity.valueOf(severityFilter.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw ApiException.badRequest("Unknown severity filter",
                        Map.of("severity", "Choose CRITICAL, IMPORTANT, MODERATE or LOW."));
            }
        }
        List<Errata> found = severity == null ? errata.findAll() : errata.findBySeverity(severity);
        Map<Long, long[]> counts = impactCounts();
        return found.stream()
                .sorted(Comparator.comparingInt((Errata e) -> e.getSeverity().ordinal())
                        .thenComparing(Errata::getIssuedAt, Comparator.reverseOrder()))
                .map(e -> toResponse(e, counts, List.of()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ErrataResponse get(Long id) {
        Errata found = errata.findById(id)
                .orElseThrow(() -> ApiException.notFound("That erratum does not exist."));
        List<AffectedHost> affected = assignments.findByErrataId(id).stream()
                .sorted(Comparator.comparing((PatchAssignment p) -> p.getHost().getHostname()))
                .map(p -> new AffectedHost(p.getHost().getId(), p.getHost().getHostname(),
                        p.getHost().getHostGroup().getName(), p.getStatus().name(), p.getAppliedAt()))
                .toList();
        return toResponse(found, impactCounts(), affected);
    }

    @Transactional
    public ErrataResponse create(ErrataRequest request) {
        FieldErrors errors = new FieldErrors();
        Validated validated = validate(request, errors);
        errors.throwIfAny("Check the highlighted fields", "Fix the highlighted fields and try again.");
        errata.findByAdvisoryIdIgnoreCase(validated.advisoryId())
                .ifPresent(existing -> {
                    throw ApiException.fieldConflict("advisoryId", "An erratum with that advisory id already exists.");
                });
        Errata created = errata.save(new Errata(validated.advisoryId(), validated.title(), validated.synopsis(),
                validated.severity(), validated.patchType(), validated.issuedAt()));
        return toResponse(created, Map.of(), List.of());
    }

    @Transactional
    public ErrataResponse update(Long id, ErrataRequest request) {
        Errata existing = errata.findById(id)
                .orElseThrow(() -> ApiException.notFound("That erratum does not exist."));
        FieldErrors errors = new FieldErrors();
        Validated validated = validate(request, errors);
        errors.throwIfAny("Check the highlighted fields", "Fix the highlighted fields and try again.");
        errata.findByAdvisoryIdIgnoreCase(validated.advisoryId())
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw ApiException.fieldConflict("advisoryId", "An erratum with that advisory id already exists.");
                });

        existing.setAdvisoryId(validated.advisoryId());
        existing.setTitle(validated.title());
        existing.setSynopsis(validated.synopsis());
        existing.setSeverity(validated.severity());
        existing.setPatchType(validated.patchType());
        existing.setIssuedAt(validated.issuedAt());
        Errata saved = errata.update(existing);
        return toResponse(saved, impactCounts(), List.of());
    }

    @Transactional
    public void delete(Long id) {
        Errata existing = errata.findById(id)
                .orElseThrow(() -> ApiException.notFound("That erratum does not exist."));
        assignments.deleteByErrataId(existing.getId());
        errata.delete(existing);
    }

    private record Validated(String advisoryId, String title, String synopsis,
                             Severity severity, PatchType patchType, LocalDate issuedAt) {
    }

    private Validated validate(ErrataRequest request, FieldErrors errors) {
        if (request == null) {
            errors.add("advisoryId", "Enter an advisory id.");
            return new Validated("", "", "", null, null, null);
        }
        String advisoryId = request.advisoryId() == null ? "" : request.advisoryId().trim();
        String title = request.title() == null ? "" : request.title().trim();
        String synopsis = request.synopsis() == null ? "" : request.synopsis().trim();
        errors.require("advisoryId", advisoryId, "Enter an advisory id.");
        errors.check("advisoryId", advisoryId.isEmpty() || advisoryId.matches("^[A-Za-z0-9][A-Za-z0-9:._-]*$"),
                "Use letters, digits, colons, dots, dashes and underscores only.");
        errors.maxLength("advisoryId", advisoryId, 40, "Keep the advisory id under 40 characters.");
        errors.require("title", title, "Enter a title.");
        errors.maxLength("title", title, 160, "Keep the title under 160 characters.");
        errors.require("synopsis", synopsis, "Enter a one-line synopsis.");
        errors.maxLength("synopsis", synopsis, 400, "Keep the synopsis under 400 characters.");
        Severity severity = RequestParsers.severity(request.severity(), errors);
        PatchType patchType = RequestParsers.patchType(request.patchType(), errors);
        LocalDate issuedAt = RequestParsers.localDate(request.issuedAt(), "issuedAt", errors);
        return new Validated(advisoryId, title, synopsis, severity, patchType, issuedAt);
    }

    /** errataId -> [affectedHosts, pendingHosts]. */
    private Map<Long, long[]> impactCounts() {
        Map<Long, long[]> counts = new HashMap<>();
        List<Object[]> rows = entityManager.createQuery(IMPACT_COUNTS, Object[].class)
                .getResultList();
        for (Object[] row : rows) {
            Long errataId = ((Number) row[0]).longValue();
            PatchStatus status = (PatchStatus) row[1];
            long count = ((Number) row[2]).longValue();
            long[] pair = counts.computeIfAbsent(errataId, key -> new long[2]);
            pair[0] += count;
            if (status == PatchStatus.PENDING) {
                pair[1] += count;
            }
        }
        return counts;
    }

    private ErrataResponse toResponse(Errata erratum, Map<Long, long[]> counts, List<AffectedHost> hosts) {
        long[] pair = counts.getOrDefault(erratum.getId(), new long[2]);
        return new ErrataResponse(erratum.getId(), erratum.getAdvisoryId(), erratum.getTitle(),
                erratum.getSynopsis(), erratum.getSeverity().name(), erratum.getPatchType().name(),
                erratum.getIssuedAt(), pair[0], pair[1], hosts);
    }
}
