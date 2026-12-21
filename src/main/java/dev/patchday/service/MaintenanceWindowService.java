package dev.patchday.service;

import dev.patchday.domain.HostGroup;
import dev.patchday.domain.MaintenanceWindow;
import dev.patchday.dto.MaintenanceWindowRequest;
import dev.patchday.dto.MaintenanceWindowResponse;
import dev.patchday.error.ApiException;
import dev.patchday.error.FieldErrors;
import dev.patchday.repository.HostGroupRepository;
import dev.patchday.repository.MaintenanceWindowRepository;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Maintenance windows for patching, with a derived state badge and overlap detection. */
@Singleton
public class MaintenanceWindowService {

    /** Windows of one group whose interval intersects the proposed one. */
    private static final String OVERLAPPING_WINDOWS = """
            SELECT w FROM MaintenanceWindow w \
            WHERE w.hostGroup.id = :groupId AND w.startsAt < :endsAt AND w.endsAt > :startsAt \
            ORDER BY w.startsAt ASC""";

    private final MaintenanceWindowRepository windows;
    private final HostGroupRepository groups;
    private final EntityManager entityManager;

    public MaintenanceWindowService(MaintenanceWindowRepository windows, HostGroupRepository groups,
                                    EntityManager entityManager) {
        this.windows = windows;
        this.groups = groups;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public List<MaintenanceWindowResponse> list() {
        LocalDateTime now = LocalDateTime.now();
        return entityManager.createQuery("SELECT w FROM MaintenanceWindow w ORDER BY w.startsAt ASC",
                        MaintenanceWindow.class)
                .getResultList().stream()
                .map(window -> toResponse(window, now))
                .toList();
    }

    /** Windows for the same group that would overlap the proposed interval. */
    @Transactional(readOnly = true)
    public List<MaintenanceWindowResponse> overlapping(Long groupId, LocalDateTime startsAt,
                                                       LocalDateTime endsAt, Long excludeId) {
        if (groupId == null || startsAt == null || endsAt == null || !endsAt.isAfter(startsAt)) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now();
        return entityManager.createQuery(OVERLAPPING_WINDOWS, MaintenanceWindow.class)
                .setParameter("groupId", groupId)
                .setParameter("startsAt", startsAt)
                .setParameter("endsAt", endsAt)
                .getResultList().stream()
                .filter(window -> excludeId == null || !window.getId().equals(excludeId))
                .map(window -> toResponse(window, now))
                .toList();
    }

    @Transactional
    public MaintenanceWindowResponse create(MaintenanceWindowRequest request) {
        FieldErrors errors = new FieldErrors();
        Validated validated = validate(request, errors);
        errors.throwIfAny("Check the highlighted fields", "Fix the highlighted fields and try again.");
        HostGroup group = groups.findById(validated.groupId())
                .orElseThrow(() -> ApiException.badRequest("Check the highlighted fields",
                        Map.of("hostGroupId", "Choose an existing host group.")));
        MaintenanceWindow saved = windows.save(new MaintenanceWindow(validated.name(), group,
                validated.startsAt(), validated.endsAt(), validated.notes()));
        return toResponse(saved, LocalDateTime.now());
    }

    @Transactional
    public MaintenanceWindowResponse update(Long id, MaintenanceWindowRequest request) {
        MaintenanceWindow window = windows.findById(id)
                .orElseThrow(() -> ApiException.notFound("That maintenance window does not exist."));
        FieldErrors errors = new FieldErrors();
        Validated validated = validate(request, errors);
        errors.throwIfAny("Check the highlighted fields", "Fix the highlighted fields and try again.");
        HostGroup group = groups.findById(validated.groupId())
                .orElseThrow(() -> ApiException.badRequest("Check the highlighted fields",
                        Map.of("hostGroupId", "Choose an existing host group.")));
        window.setName(validated.name());
        window.setHostGroup(group);
        window.setStartsAt(validated.startsAt());
        window.setEndsAt(validated.endsAt());
        window.setNotes(validated.notes());
        return toResponse(windows.update(window), LocalDateTime.now());
    }

    @Transactional
    public void delete(Long id) {
        MaintenanceWindow window = windows.findById(id)
                .orElseThrow(() -> ApiException.notFound("That maintenance window does not exist."));
        windows.delete(window);
    }

    private record Validated(String name, Long groupId, LocalDateTime startsAt,
                             LocalDateTime endsAt, String notes) {
    }

    private Validated validate(MaintenanceWindowRequest request, FieldErrors errors) {
        if (request == null) {
            errors.add("name", "Enter a window name.");
            return new Validated("", null, null, null, null);
        }
        String name = request.name() == null ? "" : request.name().trim();
        errors.require("name", name, "Enter a window name.");
        errors.maxLength("name", name, 120, "Keep the name under 120 characters.");
        if (request.hostGroupId() == null) {
            errors.add("hostGroupId", "Choose a host group.");
        }
        LocalDateTime startsAt = RequestParsers.localDateTime(request.startsAt(), "startsAt", errors);
        LocalDateTime endsAt = RequestParsers.localDateTime(request.endsAt(), "endsAt", errors);
        if (startsAt != null && endsAt != null && !endsAt.isAfter(startsAt)) {
            errors.add("endsAt", "The end time must be after the start time.");
        }
        errors.maxLength("notes", request.notes(), 400, "Keep the notes under 400 characters.");
        return new Validated(name, request.hostGroupId(), startsAt, endsAt, trimToNull(request.notes()));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    static String stateOf(LocalDateTime startsAt, LocalDateTime endsAt, LocalDateTime now) {
        if (now.isBefore(startsAt)) {
            return "UPCOMING";
        }
        if (now.isAfter(endsAt)) {
            return "COMPLETED";
        }
        return "ACTIVE";
    }

    MaintenanceWindowResponse toResponse(MaintenanceWindow window, LocalDateTime now) {
        return new MaintenanceWindowResponse(
                window.getId(),
                window.getName(),
                window.getHostGroup().getId(),
                window.getHostGroup().getName(),
                window.getStartsAt(),
                window.getEndsAt(),
                stateOf(window.getStartsAt(), window.getEndsAt(), now),
                window.getNotes());
    }
}
