package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

/** Compliance for one host group: applied patch assignments over total assignments. */
@Serdeable
public record GroupCompliance(Long groupId,
                              String name,
                              String slug,
                              String description,
                              long hostCount,
                              long totalAssignments,
                              long appliedAssignments,
                              int compliancePercent) {
}
