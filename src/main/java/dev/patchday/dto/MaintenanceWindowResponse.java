package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

import java.time.LocalDateTime;

/** A maintenance window with its derived state (UPCOMING, ACTIVE or COMPLETED). */
@Serdeable
public record MaintenanceWindowResponse(Long id,
                                        String name,
                                        Long hostGroupId,
                                        String hostGroupName,
                                        LocalDateTime startsAt,
                                        LocalDateTime endsAt,
                                        String state,
                                        String notes) {
}
