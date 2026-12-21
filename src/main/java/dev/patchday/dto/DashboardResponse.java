package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

import java.util.List;

/** Everything the dashboard renders, in one round trip. */
@Serdeable
public record DashboardResponse(int fleetPercent,
                                long totalAssignments,
                                long appliedAssignments,
                                long pendingAssignments,
                                long hostCount,
                                long errataCount,
                                long groupCount,
                                List<SeverityCount> pendingBySeverity,
                                List<GroupCompliance> leastCompliantGroups,
                                List<MaintenanceWindowResponse> upcomingWindows,
                                List<WorstHost> worstHosts) {
}
