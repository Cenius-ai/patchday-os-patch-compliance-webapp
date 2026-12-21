package dev.patchday.service;

import dev.patchday.domain.HostGroup;
import dev.patchday.dto.HostGroupRequest;
import dev.patchday.dto.HostGroupResponse;
import dev.patchday.error.ApiException;
import dev.patchday.error.FieldErrors;
import dev.patchday.repository.HostGroupRepository;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Host group CRUD; a group may only be deleted once no host references it. */
@Singleton
public class HostGroupService {

    private final HostGroupRepository groups;
    private final EntityManager entityManager;

    public HostGroupService(HostGroupRepository groups, EntityManager entityManager) {
        this.groups = groups;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public List<HostGroupResponse> list() {
        Map<Long, Long> hostCounts = hostCounts();
        return groups.findAll().stream()
                .sorted(Comparator.comparing(HostGroup::getName))
                .map(group -> toResponse(group, hostCounts.getOrDefault(group.getId(), 0L)))
                .toList();
    }

    @Transactional
    public HostGroupResponse create(HostGroupRequest request) {
        FieldErrors errors = new FieldErrors();
        String name = validate(request, errors);
        errors.throwIfAny("Check the highlighted fields", "Fix the highlighted fields and try again.");
        groups.findByNameIgnoreCase(name).ifPresent(existing -> {
            throw ApiException.badRequest("Check the highlighted fields",
                    Map.of("name", "A host group with that name already exists."));
        });
        HostGroup created = groups.save(new HostGroup(name, uniqueSlug(name), trimToNull(request.description())));
        return toResponse(created, 0L);
    }

    @Transactional
    public HostGroupResponse update(Long id, HostGroupRequest request) {
        HostGroup group = groups.findById(id)
                .orElseThrow(() -> ApiException.notFound("That host group does not exist."));
        FieldErrors errors = new FieldErrors();
        String name = validate(request, errors);
        errors.throwIfAny("Check the highlighted fields", "Fix the highlighted fields and try again.");
        groups.findByNameIgnoreCase(name)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw ApiException.badRequest("Check the highlighted fields",
                            Map.of("name", "A host group with that name already exists."));
                });
        group.setName(name);
        group.setSlug(uniqueSlug(name, group.getId()));
        group.setDescription(trimToNull(request.description()));
        HostGroup saved = groups.update(group);
        return toResponse(saved, hostCounts().getOrDefault(saved.getId(), 0L));
    }

    @Transactional
    public void delete(Long id) {
        HostGroup group = groups.findById(id)
                .orElseThrow(() -> ApiException.notFound("That host group does not exist."));
        long hosts = hostCounts().getOrDefault(group.getId(), 0L);
        if (hosts > 0) {
            throw ApiException.conflict(
                    "This host group still has " + hosts + " host" + (hosts == 1 ? "" : "s")
                            + ". Move or delete them before deleting the group.",
                    Map.of("group", "Move or delete the hosts in this group first."));
        }
        boolean hasWindows = entityManager
                .createQuery("SELECT COUNT(w) FROM MaintenanceWindow w WHERE w.hostGroup.id = :id", Long.class)
                .setParameter("id", id)
                .getSingleResult() > 0;
        if (hasWindows) {
            throw ApiException.conflict("This host group still has maintenance windows attached to it.",
                    Map.of("group", "Delete the maintenance windows for this group first."));
        }
        groups.delete(group);
    }

    private String validate(HostGroupRequest request, FieldErrors errors) {
        if (request == null) {
            errors.add("name", "Enter a group name.");
            return "";
        }
        String name = request.name() == null ? "" : request.name().trim();
        errors.require("name", name, "Enter a group name.");
        errors.maxLength("name", name, 80, "Keep the name under 80 characters.");
        errors.maxLength("description", request.description(), 240, "Keep the description under 240 characters.");
        return name;
    }

    private Map<Long, Long> hostCounts() {
        Map<Long, Long> counts = new HashMap<>();
        List<Object[]> rows = entityManager.createQuery(
                        "SELECT h.hostGroup.id, COUNT(h) FROM Host h GROUP BY h.hostGroup.id", Object[].class)
                .getResultList();
        for (Object[] row : rows) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return counts;
    }

    private String uniqueSlug(String name) {
        return uniqueSlug(name, null);
    }

    private String uniqueSlug(String name, Long ownId) {
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        if (base.isEmpty()) {
            base = "group";
        }
        String candidate = base;
        int suffix = 2;
        while (groups.findBySlug(candidate)
                .filter(existing -> ownId == null || !existing.getId().equals(ownId))
                .isPresent()) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private HostGroupResponse toResponse(HostGroup group, long hostCount) {
        return new HostGroupResponse(group.getId(), group.getName(), group.getSlug(), group.getDescription(), hostCount);
    }
}
