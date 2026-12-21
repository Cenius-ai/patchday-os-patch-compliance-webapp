package dev.patchday.service;

import dev.patchday.domain.Errata;
import dev.patchday.domain.Host;
import dev.patchday.domain.PatchAssignment;
import dev.patchday.domain.PatchStatus;
import dev.patchday.dto.AssignmentRequest;
import dev.patchday.dto.AssignmentResponse;
import dev.patchday.dto.AssignmentStatusRequest;
import dev.patchday.error.ApiException;
import dev.patchday.error.FieldErrors;
import dev.patchday.repository.ErrataRepository;
import dev.patchday.repository.HostRepository;
import dev.patchday.repository.PatchAssignmentRepository;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Assigning errata to hosts, marking them applied, and removing them again. */
@Singleton
public class PatchAssignmentService {

    private final PatchAssignmentRepository assignments;
    private final HostRepository hosts;
    private final ErrataRepository errata;

    public PatchAssignmentService(PatchAssignmentRepository assignments, HostRepository hosts,
                                  ErrataRepository errata) {
        this.assignments = assignments;
        this.hosts = hosts;
        this.errata = errata;
    }

    @Transactional(readOnly = true)
    public List<AssignmentResponse> listForHost(Long hostId) {
        if (hosts.findById(hostId).isEmpty()) {
            throw ApiException.notFound("That host does not exist.");
        }
        return assignments.findByHostIdOrderByAssignedAtDesc(hostId).stream()
                .map(PatchAssignmentService::toResponse)
                .toList();
    }

    @Transactional
    public AssignmentResponse assign(Long hostId, AssignmentRequest request) {
        Host host = hosts.findById(hostId)
                .orElseThrow(() -> ApiException.notFound("That host does not exist."));
        Long errataId = request == null ? null : request.errataId();
        if (errataId == null) {
            throw ApiException.badRequest("Check the highlighted fields",
                    Map.of("errataId", "Choose an erratum to assign."));
        }
        Errata erratum = errata.findById(errataId)
                .orElseThrow(() -> ApiException.badRequest("Check the highlighted fields",
                        Map.of("errataId", "Choose an existing erratum.")));
        if (assignments.existsByHostIdAndErrataId(hostId, errataId)) {
            throw ApiException.fieldConflict("errataId", "That erratum is already assigned to this host.");
        }
        PatchAssignment saved = assignments.save(
                new PatchAssignment(host, erratum, PatchStatus.PENDING, Instant.now()));
        return toResponse(saved);
    }

    @Transactional
    public AssignmentResponse setStatus(Long id, AssignmentStatusRequest request) {
        PatchAssignment assignment = assignments.findById(id)
                .orElseThrow(() -> ApiException.notFound("That patch assignment does not exist."));
        FieldErrors errors = new FieldErrors();
        PatchStatus status = RequestParsers.patchStatus(request == null ? null : request.status(), errors);
        errors.throwIfAny("Check the highlighted fields", "Choose PENDING or APPLIED.");
        assignment.setStatus(status);
        assignment.setAppliedAt(status == PatchStatus.APPLIED ? Instant.now() : null);
        return toResponse(assignments.update(assignment));
    }

    @Transactional
    public void remove(Long id) {
        PatchAssignment assignment = assignments.findById(id)
                .orElseThrow(() -> ApiException.notFound("That patch assignment does not exist."));
        assignments.delete(assignment);
    }

    static AssignmentResponse toResponse(PatchAssignment assignment) {
        Errata erratum = assignment.getErrata();
        return new AssignmentResponse(
                assignment.getId(),
                assignment.getHost().getId(),
                assignment.getHost().getHostname(),
                erratum.getId(),
                erratum.getAdvisoryId(),
                erratum.getTitle(),
                erratum.getSynopsis(),
                erratum.getSeverity().name(),
                erratum.getPatchType().name(),
                assignment.getStatus().name(),
                assignment.getAssignedAt(),
                assignment.getAppliedAt());
    }
}
