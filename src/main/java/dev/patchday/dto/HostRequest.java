package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

/** Create/update payload for a host. Enum values arrive as strings so they can be validated. */
@Serdeable
public record HostRequest(String hostname,
                          String osFamily,
                          String osVersion,
                          String environment,
                          Long hostGroupId) {
}
