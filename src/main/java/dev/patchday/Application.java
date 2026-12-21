package dev.patchday;

import io.micronaut.runtime.Micronaut;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Patchday OS Patch Compliance.
 *
 * <p>The H2 database lives in a file under {@code ./data}; H2 will not create the parent
 * directory itself, so it is created here before Micronaut starts the Hibernate session factory.</p>
 */
public final class Application {

    private static final Path DATA_DIR = Path.of("data");

    private Application() {
    }

    public static void main(String[] args) throws IOException {
        Files.createDirectories(DATA_DIR);
        Micronaut.run(Application.class, args);
    }
}
