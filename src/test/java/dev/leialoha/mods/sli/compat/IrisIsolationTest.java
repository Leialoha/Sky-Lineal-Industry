package dev.leialoha.mods.sli.compat;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class IrisIsolationTest {
    private static final Path SOURCES = Path.of(System.getProperty("sli.javaSources", "src/main/java"));
    private static final Path IRIS_PACKAGE = Path.of("dev", "leialoha", "mods", "sli", "client", "compat", "iris");

    @Test
    void onlyTheIrisCompatPackageReferencesIris() throws IOException {
        assertTrue(Files.isDirectory(SOURCES), "main sources not found at " + SOURCES.toAbsolutePath());
        try (Stream<Path> files = Files.walk(SOURCES)) {
            List<Path> offenders = files
                    .filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> !SOURCES.relativize(file).startsWith(IRIS_PACKAGE))
                    .filter(IrisIsolationTest::mentionsIris)
                    .toList();
            assertTrue(offenders.isEmpty(), "Iris classes referenced outside client/compat/iris: " + offenders);
        }
    }

    private static boolean mentionsIris(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8).contains("net.irisshaders");
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
