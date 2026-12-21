package dev.patchday.repository;

import dev.patchday.domain.HostGroup;
import io.micronaut.data.annotation.Repository;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HostGroupRepository extends CrudRepository<HostGroup, Long> {

    List<HostGroup> findAll();

    Optional<HostGroup> findByNameIgnoreCase(String name);

    Optional<HostGroup> findBySlug(String slug);
}
