package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

/** Create/update payload for a host group. */
@Serdeable
public record HostGroupRequest(String name, String description) {
}
