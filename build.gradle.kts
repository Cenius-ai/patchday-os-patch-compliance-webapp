import java.io.File
import java.util.zip.ZipFile

plugins {
    java
    application
}

group = "dev.patchday"
version = "1.0.0"

/*
 * Patchday builds with zero outbound network access.
 *
 * Every compile/runtime/test dependency is vendored under libs/ (the exact jars the application
 * was built and tested against), so no `repositories { }` block exists: Gradle never contacts
 * Maven Central, and the build works on an air-gapped machine.
 */
dependencies {
    implementation(fileTree("libs") { include("*.jar") })
    annotationProcessor(fileTree("libs/processors") { include("*.jar") })
    // Test classes carry , so they need the Micronaut inject processor too.
    testAnnotationProcessor(fileTree("libs/processors") { include("*.jar") })
    testImplementation(fileTree("libs/test") { include("*.jar") })
}

application {
    mainClass.set("dev.patchday.Application")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-parameters")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

/*
 * Several vendored jars each contribute providers for the same ServiceLoader interface
 * (Micronaut TypeConverterRegistrar, PropertySourceLoader, Hibernate, …). A plain "copy the
 * first file" zip would drop most of them, so the service files are merged before packaging.
 */
val mergedServicesDir = layout.buildDirectory.dir("merged-services")

val mergeServiceFiles = tasks.register("mergeServiceFiles") {
    group = "build"
    description = "Concatenates META-INF/services entries from every vendored jar."
    val jars = configurations.runtimeClasspath
    inputs.files(jars)
    outputs.dir(mergedServicesDir)
    doLast {
        val outDir = mergedServicesDir.get().asFile
        outDir.deleteRecursively()
        val services = sortedMapOf<String, MutableSet<String>>()
        jars.get().filter { it.name.endsWith(".jar") }.forEach { jarFile ->
            ZipFile(jarFile).use { zip ->
                zip.entries().asSequence()
                    .filter { it.name.startsWith("META-INF/services/") && !it.isDirectory }
                    .forEach { entry ->
                        val providers = zip.getInputStream(entry).bufferedReader().useLines { lines ->
                            lines.map { it.trim() }
                                .filter { it.isNotEmpty() && !it.startsWith("#") }
                                .toList()
                        }
                        services.getOrPut(entry.name) { sortedSetOf() }.addAll(providers)
                    }
            }
        }
        services.forEach { (name, providers) ->
            val target = File(outDir, name)
            target.parentFile.mkdirs()
            target.writeText(providers.joinToString("\n") + "\n")
        }
    }
}

val fatJar = tasks.register<Jar>("fatJar") {
    group = "build"
    description = "Self-contained runnable jar: java -jar build/libs/patchday-<version>-all.jar"
    archiveClassifier.set("all")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes["Main-Class"] = "dev.patchday.Application"
    }
    dependsOn(mergeServiceFiles, configurations.runtimeClasspath)
    from(sourceSets.main.get().output)
    from(mergeServiceFiles)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.endsWith(".jar") }
            .map { zipTree(it) }
    }) {
        exclude(
            "META-INF/services/**",
            "META-INF/MANIFEST.MF",
            "META-INF/*.SF",
            "META-INF/*.DSA",
            "META-INF/*.RSA",
            "module-info.class"
        )
    }
}

tasks.named("assemble") {
    dependsOn(fatJar)
}

tasks.named("build") {
    dependsOn(fatJar)
}
