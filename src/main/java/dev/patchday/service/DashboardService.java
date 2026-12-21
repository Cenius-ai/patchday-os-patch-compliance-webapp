package dev.patchday.service;

import dev.patchday.domain.Host;
import dev.patchday.domain.PatchStatus;
import dev.patchday.domain.Severity;
import dev.patchday.dto.ComplianceResponse;
import dev.patchday.dto.DashboardResponse;
import dev.patchday.dto.GroupCompliance;
import dev.patchday.dto.MaintenanceWindowResponse;
import dev.patchday.dto.SeverityCount;
import dev.patchday.dto.WorstHost;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Aggregates everything the dashboard shows in a single call. */
@Singleton
public class DashboardService {

    /** Pending assignments counted per severity. */
    private static final String PENDING_BY_SEVERITY = """
            SELECT e.severity, COUNT(p) \
            FROM PatchAssignment p JOIN p.errata e \
            WHERE p.status = :pending \
            GROUP BY e.severity""";

    /** Hosts ranked by pending errata at one severity. */
    private static final String HOSTS_BY_PENDING_SEVERITY = """
            SELECT p.host.id, COUNT(p) \
            FROM PatchAssignment p JOIN p.errata e \
            WHERE p.status = :pending AND e.severity = :expected \
            GROUP BY p.host.id \
            ORDER BY COUNT(p) DESC""";

    private static final String COUNT_HOSTS = "SELECT COUNT(h) FROM Host h";
    private static final String COUNT_ERRATA = "SELECT COUNT(e) FROM Errata e";
    private static final String COUNT_GROUPS = "SELECT COUNT(g) FROM HostGroup g";

    private final ComplianceService complianceService;
    private final MaintenanceWindowService windowService;
    private final EntityManager entityManager;

    public DashboardService(ComplianceService complianceService, MaintenanceWindowService windowService,
                            EntityManager entityManager) {
        this.complianceService = complianceService;
        this.windowService = windowService;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public DashboardResponse summary() {
        ComplianceResponse compliance = complianceService.compliance();

        Map<Severity, Long> pendingBySeverity = new HashMap<>();
        List<Object[]> severityRows = entityManager.createQuery(PENDING_BY_SEVERITY, Object[].class)
                .setParameter("pending", PatchStatus.PENDING)
                .getResultList();
        for (Object[] row : severityRows) {
            pendingBySeverity.put((Severity) row[0], ((Number) row[1]).longValue());
        }
        List<SeverityCount> severityCounts = new ArrayList<>();
        for (Severity severity : Severity.values()) {
            severityCounts.add(new SeverityCount(severity.name(), pendingBySeverity.getOrDefault(severity, 0L)));
        }

        List<GroupCompliance> worstGroups = compliance.groups().stream()
                .sorted(Comparator.comparingInt(GroupCompliance::compliancePercent)
                        .thenComparing(GroupCompliance::name))
                .limit(3)
                .toList();

        List<MaintenanceWindowResponse> upcoming = windowService.list().stream()
                .filter(window -> "UPCOMING".equals(window.state()) || "ACTIVE".equals(window.state()))
                .sorted(Comparator.comparing(MaintenanceWindowResponse::startsAt))
                .limit(3)
                .toList();

        return new DashboardResponse(
                compliance.fleetPercent(),
                compliance.totalAssignments(),
                compliance.appliedAssignments(),
                compliance.totalAssignments() - compliance.appliedAssignments(),
                entityManager.createQuery(COUNT_HOSTS, Long.class).getSingleResult(),
                entityManager.createQuery(COUNT_ERRATA, Long.class).getSingleResult(),
                entityManager.createQuery(COUNT_GROUPS, Long.class).getSingleResult(),
                severityCounts,
                worstGroups,
                upcoming,
                worstHosts());
    }

    private List<WorstHost> worstHosts() {
        List<Object[]> rows = entityManager.createQuery(HOSTS_BY_PENDING_SEVERITY, Object[].class)
                .setParameter("pending", PatchStatus.PENDING)
                .setParameter("expected", Severity.CRITICAL)
                .setMaxResults(5)
                .getResultList();
        List<WorstHost> result = new ArrayList<>();
        for (Object[] row : rows) {
            Long hostId = ((Number) row[0]).longValue();
            long count = ((Number) row[1]).longValue();
            Host host = entityManager.find(Host.class, hostId);
            if (host == null) {
                continue;
            }
            result.add(new WorstHost(host.getId(), host.getHostname(), host.getHostGroup().getName(),
                    host.getOsFamily().name(), count));
        }
        return result;
    }
}
