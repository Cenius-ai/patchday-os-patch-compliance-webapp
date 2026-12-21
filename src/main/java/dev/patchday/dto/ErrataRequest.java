package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

/** Create/update payload for an erratum. */
@Serdeable
public record ErrataRequest(String advisoryId,
                            String title,
                            String synopsis,
                            String severity,
                            String patchType,
                            String issuedAt) {
}
