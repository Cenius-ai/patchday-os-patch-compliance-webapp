package dev.patchday.repository;

import dev.patchday.domain.PatchAssignment;
import dev.patchday.domain.PatchStatus;
import io.micronaut.data.annotation.Repository;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;

@Repository
public interface PatchAssignmentRepository extends CrudRepository<PatchAssignment, Long> {

    List<PatchAssignment> findByHostIdOrderByAssignedAtDesc(Long hostId);

    List<PatchAssignment> findByErrataId(Long errataId);

    boolean existsByHostIdAndErrataId(Long hostId, Long errataId);

    long countByHostIdAndStatus(Long hostId, PatchStatus status);

    void deleteByHostId(Long hostId);

    void deleteByErrataId(Long errataId);
}
