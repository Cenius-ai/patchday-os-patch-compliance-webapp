package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

/** A host group with its host count. */
@Serdeable
public record HostGroupResponse(Long id, String name, String slug, String description, long hostCount) {
}
