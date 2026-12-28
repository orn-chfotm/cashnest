package com.cashnest.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** AI 호출 규칙 1: ai는 다른 도메인을 import하지 않고 global은 ai를 import하지 않는다. */
class AiStructureTest {

    private static final Path MAIN = Path.of("src/main/java/com/cashnest");

    private static List<Path> javaFilesIn(String packagePath) throws IOException {
        try (Stream<Path> files = Files.walk(MAIN.resolve(packagePath))) {
            return files.filter(path -> path.toString().endsWith(".java")).toList();
        }
    }

    @Test
    void aiDoesNotDependOnOtherDomains() throws IOException {
        List<Path> files = javaFilesIn("ai");

        assertThat(files).isNotEmpty();
        for (Path file : files) {
            assertThat(Files.readString(file)).as(file.toString()).doesNotContain(
                    "com.cashnest.ledger", "com.cashnest.category", "com.cashnest.statistics", "com.cashnest.user");
        }
    }

    @Test
    void globalDoesNotDependOnAi() throws IOException {
        for (Path file : javaFilesIn("global")) {
            assertThat(Files.readString(file)).as(file.toString()).doesNotContain("com.cashnest.ai");
        }
    }

    @Test
    void aiDoesNotUseExplicitLocksOrStringQueries() throws IOException {
        for (Path file : javaFilesIn("ai")) {
            assertThat(Files.readString(file)).as(file.toString())
                    .doesNotContain("@Lock", "@Query", "FOR UPDATE", "nativeQuery", "createNativeQuery");
        }
    }
}
