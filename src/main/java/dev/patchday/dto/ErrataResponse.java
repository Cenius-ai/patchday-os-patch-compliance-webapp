package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

import java.time.LocalDate;
import java.util.List;

/** An advisory with its affected-host counts (and full host list on the detail endpoint). */
@Serdeable
public record ErrataResponse(Long id,
                             String advisoryId,
                             String title,
                             String synopsis,
                             String severity,
                             String patchType,
                             LocalDate issuedAt,
                             long affectedHostCount,
                             long pendingHostCount,
                             List<AffectedHost> hosts) {
}
