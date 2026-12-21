package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

import java.util.List;

/** Fleet-wide compliance plus one row per host group. */
@Serdeable
public record ComplianceResponse(int fleetPercent,
                                 long totalAssignments,
                                 long appliedAssignments,
                                 List<GroupCompliance> groups) {
}
