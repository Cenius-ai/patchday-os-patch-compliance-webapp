package dev.patchday.repository;

import dev.patchday.domain.MaintenanceWindow;
import io.micronaut.data.annotation.Repository;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;

@Repository
public interface MaintenanceWindowRepository extends CrudRepository<MaintenanceWindow, Long> {

    List<MaintenanceWindow> findAll();

    List<MaintenanceWindow> findByHostGroupId(Long hostGroupId);
}
