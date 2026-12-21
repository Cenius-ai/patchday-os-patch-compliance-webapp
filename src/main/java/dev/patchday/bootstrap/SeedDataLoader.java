package dev.patchday.bootstrap;

import dev.patchday.service.SeedService;
import io.micronaut.context.event.ApplicationEventListener;
import io.micronaut.context.annotation.Property;
import io.micronaut.context.event.StartupEvent;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs the demo seeder on the normal boot path so a fresh clone is populated before the first
 * request is served. It never starts a server of its own and exits with the startup thread.
 */
@Singleton
public class SeedDataLoader implements ApplicationEventListener<StartupEvent> {

    private static final Logger LOG = LoggerFactory.getLogger(SeedDataLoader.class);

    private final SeedService seedService;
    private final boolean enabled;

    public SeedDataLoader(SeedService seedService,
                          @Property(name = "patchday.seed-demo-data", defaultValue = "true") boolean enabled) {
        this.seedService = seedService;
        this.enabled = enabled;
    }

    @Override
    public void onApplicationEvent(StartupEvent event) {
        if (!enabled) {
            LOG.info("Demo seeding disabled by configuration");
            return;
        }
        try {
            seedService.seedIfEmpty();
        } catch (RuntimeException e) {
            LOG.error("Demo seeding failed; the app will start with whatever data already exists", e);
        }
    }
}
