package dev.patchday.repository;

import dev.patchday.domain.Host;
import io.micronaut.data.annotation.Repository;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HostRepository extends CrudRepository<Host, Long> {

    List<Host> findAll();

    Optional<Host> findByHostnameIgnoreCase(String hostname);

    boolean existsByHostnameIgnoreCase(String hostname);
}
