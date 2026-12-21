package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

/** Create/update payload for a maintenance window. Datetimes are ISO local date-times. */
@Serdeable
public record MaintenanceWindowRequest(String name, Long hostGroupId, String startsAt, String endsAt, String notes) {
}
