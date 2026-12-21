package dev.patchday.repository;

import dev.patchday.domain.Errata;
import dev.patchday.domain.Severity;
import io.micronaut.data.annotation.Repository;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ErrataRepository extends CrudRepository<Errata, Long> {

    List<Errata> findAll();

    List<Errata> findBySeverity(Severity severity);

    Optional<Errata> findByAdvisoryIdIgnoreCase(String advisoryId);
}
