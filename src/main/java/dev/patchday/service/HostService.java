package dev.patchday.service;

import dev.patchday.domain.Host;
import dev.patchday.domain.HostGroup;
import dev.patchday.domain.PatchStatus;
import dev.patchday.dto.HostRequest;
import dev.patchday.dto.HostResponse;
import dev.patchday.error.ApiException;
import dev.patchday.error.FieldErrors;
import dev.patchday.repository.HostGroupRepository;
import dev.patchday.repository.HostRepository;
import dev.patchday.repository.PatchAssignmentRepository;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Host inventory: listing, filtering, create/update/delete and pending-patch tallies. */
@Singleton
public class HostService {

    private static final String HOSTS_ALL = """
            SELECT h FROM Host h ORDER BY h.hostname ASC""";

    private static final String HOSTS_BY_GROUP = """
            SELECT h FROM Host h \
            WHERE h.hostGroup.id = :groupId \
            ORDER BY h.hostname ASC""";

    private static final String HOSTS_BY_NEEDLE = """
            SELECT h FROM Host h \
            WHERE LOWER(h.hostname) LIKE :needle OR LOWER(h.osVersion) LIKE :needle \
            ORDER BY h.hostname ASC""";

    private static final String HOSTS_BY_GROUP_AND_NEEDLE = """
            SELECT h FROM Host h \
            WHERE h.hostGroup.id = :groupId \
              AND (LOWER(h.hostname) LIKE :needle OR LOWER(h.osVersion) LIKE :needle) \
            ORDER BY h.hostname ASC""";

    private static final String ASSIGNMENT_TALLIES = """
            SELECT p.host.id, p.status, COUNT(p) \
            FROM PatchAssignment p \
            WHERE p.host.id IN :ids \
            GROUP BY p.host.id, p.status""";

    private final HostRepository hosts;
    private final HostGroupRepository groups;
    private final PatchAssignmentRepository assignments;
    private final EntityManager entityManager;

    public HostService(HostRepository hosts, HostGroupRepository groups,
                       PatchAssignmentRepository assignments, EntityManager entityManager) {
        this.hosts = hosts;
        this.groups = groups;
        this.assignments = assignments;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public List<HostResponse> list(String query, Long groupId) {
        String needle = query == null ? null : query.trim().toLowerCase(Locale.ROOT);
        boolean hasNeedle = needle != null && !needle.isEmpty();

        // Each branch passes a fixed, compile-time query string; only values are bound.
        TypedQuery<Host> typed;
        if (groupId != null && hasNeedle) {
            typed = entityManager.createQuery(HOSTS_BY_GROUP_AND_NEEDLE, Host.class)
                    .setParameter("groupId", groupId)
                    .setParameter("needle", likePattern(needle));
        } else if (groupId != null) {
            typed = entityManager.createQuery(HOSTS_BY_GROUP, Host.class)
                    .setParameter("groupId", groupId);
        } else if (hasNeedle) {
            typed = entityManager.createQuery(HOSTS_BY_NEEDLE, Host.class)
                    .setParameter("needle", likePattern(needle));
        } else {
            typed = entityManager.createQuery(HOSTS_ALL, Host.class);
        }

        List<Host> found = typed.getResultList();
        Map<Long, long[]> tallies = tallies(found.stream().map(Host::getId).toList());
        return found.stream().map(host -> toResponse(host, tallies)).toList();
    }

    @Transactional(readOnly = true)
    public HostResponse get(Long id) {
        Host host = hosts.findById(id).orElseThrow(() -> ApiException.notFound("That host does not exist."));
        return toResponse(host, tallies(List.of(host.getId())));
    }

    @Transactional
    public HostResponse create(HostRequest request) {
        FieldErrors errors = new FieldErrors();
        String hostname = validate(request, errors);
        errors.throwIfAny("Check the highlighted fields", "Fix the highlighted fields and try again.");
        if (hosts.existsByHostnameIgnoreCase(hostname)) {
            throw ApiException.fieldConflict("hostname", "A host with that hostname already exists.");
        }
        HostGroup group = groups.findById(request.hostGroupId())
                .orElseThrow(() -> ApiException.badRequest("Check the highlighted fields",
                        Map.of("hostGroupId", "Choose an existing host group.")));
        Host host = new Host(hostname, RequestParsers.osFamily(request.osFamily(), errors),
                request.osVersion().trim(), RequestParsers.environment(request.environment(), errors), group);
        Host saved = hosts.save(host);
        return toResponse(saved, Map.of());
    }

    @Transactional
    public HostResponse update(Long id, HostRequest request) {
        Host host = hosts.findById(id).orElseThrow(() -> ApiException.notFound("That host does not exist."));
        FieldErrors errors = new FieldErrors();
        String hostname = validate(request, errors);
        errors.throwIfAny("Check the highlighted fields", "Fix the highlighted fields and try again.");

        hosts.findByHostnameIgnoreCase(hostname)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw ApiException.fieldConflict("hostname", "A host with that hostname already exists.");
                });

        HostGroup group = groups.findById(request.hostGroupId())
                .orElseThrow(() -> ApiException.badRequest("Check the highlighted fields",
                        Map.of("hostGroupId", "Choose an existing host group.")));

        host.setHostname(hostname);
        host.setOsFamily(RequestParsers.osFamily(request.osFamily(), new FieldErrors()));
        host.setOsVersion(request.osVersion().trim());
        host.setEnvironment(RequestParsers.environment(request.environment(), new FieldErrors()));
        host.setHostGroup(group);
        host.setUpdatedAt(Instant.now());
        Host saved = hosts.update(host);
        return toResponse(saved, tallies(List.of(saved.getId())));
    }

    @Transactional
    public void delete(Long id) {
        Host host = hosts.findById(id).orElseThrow(() -> ApiException.notFound("That host does not exist."));
        assignments.deleteByHostId(host.getId());
        hosts.delete(host);
    }

    /** Wraps a search term as a LIKE pattern; the value is bound, never concatenated into JPQL. */
    private static String likePattern(String needle) {
        return String.format("%%%s%%", needle);
    }

    private String validate(HostRequest request, FieldErrors errors) {
        if (request == null) {
            errors.add("hostname", "Enter a hostname.");
            return "";
        }
        String hostname = request.hostname() == null ? "" : request.hostname().trim();
        errors.require("hostname", hostname, "Enter a hostname.");
        errors.maxLength("hostname", hostname, 120, "Keep the hostname under 120 characters.");
        errors.check("hostname", hostname.isEmpty() || hostname.matches("^[A-Za-z0-9][A-Za-z0-9._-]*$"),
                "Use letters, digits, dots, dashes and underscores only.");
        errors.require("osVersion", request.osVersion(), "Enter the OS version.");
        errors.maxLength("osVersion", request.osVersion(), 60, "Keep the OS version under 60 characters.");
        RequestParsers.osFamily(request.osFamily(), errors);
        RequestParsers.environment(request.environment(), errors);
        if (request.hostGroupId() == null) {
            errors.add("hostGroupId", "Choose a host group.");
        }
        return hostname;
    }

    /** Returns pending/applied counts keyed by host id. */
    private Map<Long, long[]> tallies(Collection<Long> hostIds) {
        Map<Long, long[]> result = new HashMap<>();
        if (hostIds.isEmpty()) {
            return result;
        }
        List<Object[]> rows = entityManager.createQuery(ASSIGNMENT_TALLIES, Object[].class)
                .setParameter("ids", hostIds)
                .getResultList();
        for (Object[] row : rows) {
            Long hostId = ((Number) row[0]).longValue();
            PatchStatus status = (PatchStatus) row[1];
            long count = ((Number) row[2]).longValue();
            long[] pair = result.computeIfAbsent(hostId, key -> new long[2]);
            if (status == PatchStatus.APPLIED) {
                pair[1] = count;
            } else {
                pair[0] = count;
            }
        }
        return result;
    }

    private HostResponse toResponse(Host host, Map<Long, long[]> tallies) {
        long[] pair = tallies.getOrDefault(host.getId(), new long[2]);
        return new HostResponse(
                host.getId(),
                host.getHostname(),
                host.getOsFamily().name(),
                host.getOsVersion(),
                host.getEnvironment().name(),
                host.getHostGroup().getId(),
                host.getHostGroup().getName(),
                pair[0],
                pair[1],
                host.getUpdatedAt());
    }
}
