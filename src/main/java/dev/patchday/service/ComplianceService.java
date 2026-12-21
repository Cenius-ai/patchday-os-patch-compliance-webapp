package dev.patchday.service;

import dev.patchday.domain.HostGroup;
import dev.patchday.domain.PatchStatus;
import dev.patchday.dto.ComplianceResponse;
import dev.patchday.dto.GroupCompliance;
import dev.patchday.repository.HostGroupRepository;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Compliance is derived on demand from the patch assignments — applied over total — so the figure
 * is correct the instant a patch is marked applied, with no snapshot table to keep in sync.
 */
@Singleton
public class ComplianceService {

    /** Total and applied assignments per host group, in one grouped query. */
    private static final String GROUP_ASSIGNMENT_TALLY = """
            SELECT h.hostGroup.id, COUNT(p), SUM(CASE WHEN p.status = :applied THEN 1 ELSE 0 END) \
            FROM PatchAssignment p JOIN p.host h \
            GROUP BY h.hostGroup.id""";

    /** Hosts per host group, in one grouped query. */
    private static final String HOSTS_PER_GROUP = """
            SELECT h.hostGroup.id, COUNT(h) \
            FROM Host h \
            GROUP BY h.hostGroup.id""";

    private final HostGroupRepository groups;
    private final EntityManager entityManager;

    public ComplianceService(HostGroupRepository groups, EntityManager entityManager) {
        this.groups = groups;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public ComplianceResponse compliance() {
        Map<Long, long[]> tally = assignmentTally();
        Map<Long, Long> hostCounts = hostCounts();

        List<GroupCompliance> rows = groups.findAll().stream()
                .sorted(Comparator.comparing(HostGroup::getName))
                .map(group -> toCompliance(group, tally, hostCounts))
                .toList();

        long total = rows.stream().mapToLong(GroupCompliance::totalAssignments).sum();
        long applied = rows.stream().mapToLong(GroupCompliance::appliedAssignments).sum();
        return new ComplianceResponse(percent(applied, total), total, applied, rows);
    }

    /** Group compliance rows ordered by ascending compliance, used by the dashboard. */
    @Transactional(readOnly = true)
    public List<GroupCompliance> leastCompliant(int limit) {
        return compliance().groups().stream()
                .sorted(Comparator.comparingInt(GroupCompliance::compliancePercent)
                        .thenComparing(GroupCompliance::name))
                .limit(limit)
                .toList();
    }

    static int percent(long applied, long total) {
        if (total <= 0) {
            return 0;
        }
        return (int) Math.round(100.0 * applied / total);
    }

    private Map<Long, long[]> assignmentTally() {
        Map<Long, long[]> tally = new HashMap<>();
        List<Object[]> rows = entityManager.createQuery(GROUP_ASSIGNMENT_TALLY, Object[].class)
                .setParameter("applied", PatchStatus.APPLIED)
                .getResultList();
        for (Object[] row : rows) {
            Long groupId = ((Number) row[0]).longValue();
            long total = ((Number) row[1]).longValue();
            long applied = row[2] == null ? 0L : ((Number) row[2]).longValue();
            tally.put(groupId, new long[]{total, applied});
        }
        return tally;
    }

    private Map<Long, Long> hostCounts() {
        Map<Long, Long> counts = new HashMap<>();
        List<Object[]> rows = entityManager.createQuery(HOSTS_PER_GROUP, Object[].class)
                .getResultList();
        for (Object[] row : rows) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return counts;
    }

    private GroupCompliance toCompliance(HostGroup group, Map<Long, long[]> tally, Map<Long, Long> hostCounts) {
        long[] pair = tally.getOrDefault(group.getId(), new long[2]);
        return new GroupCompliance(group.getId(), group.getName(), group.getSlug(), group.getDescription(),
                hostCounts.getOrDefault(group.getId(), 0L), pair[0], pair[1], percent(pair[1], pair[0]));
    }
}
