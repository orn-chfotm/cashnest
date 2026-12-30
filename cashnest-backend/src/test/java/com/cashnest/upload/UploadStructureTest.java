package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** upload 패키지의 의존 방향(BE 테스트 규칙 3 아래의 구조 테스트). AiStructureTest가 확인하는 것은 반복하지 않는다. */
class UploadStructureTest {

    private static final Path MAIN = Path.of("src/main/java/com/cashnest");

    @Test
    void globalLedgerAndCategoryDoNotDependOnUpload() throws IOException {
        for (String folder : List.of("global", "ledger", "category")) {
            List<Path> files = javaFilesIn(MAIN.resolve(folder));
            assertThat(files).as(folder).isNotEmpty();
            for (Path file : files) {
                assertThat(Files.readString(file)).as(file.toString()).doesNotContain("com.cashnest.upload");
            }
        }
    }

    @Test
    void uploadDoesNotDependOnAiProviderImplementations() throws IOException {
        List<Path> files = javaFilesIn(MAIN.resolve("upload"));

        assertThat(files).isNotEmpty();
        for (Path file : files) {
            assertThat(Files.readString(file)).as(file.toString()).doesNotContain(
                    "com.cashnest.ai.client.openaicompat", "com.cashnest.ai.client.api",
                    "com.cashnest.ai.client.local");
        }
    }

    @Test
    void spreadsheetLibrariesAreImportedOnlyByUpload() throws IOException {
        Path upload = MAIN.resolve("upload");
        List<Path> others = javaFilesIn(MAIN).stream().filter(path -> !path.startsWith(upload)).toList();

        assertThat(others).isNotEmpty();
        for (Path file : others) {
            assertThat(Files.readString(file)).as(file.toString())
                    .doesNotContain("import org.apache.poi", "import org.apache.commons.csv");
        }
    }

    // 스타일 전체를 객체로 만들면 작은 파일로도 메모리가 모자란다. 메모리를 직접 재지 않고 구조로 확인한다
    @Test
    void uploadDoesNotLoadTheWholeStylesTable() throws IOException {
        for (Path file : javaFilesIn(MAIN.resolve("upload"))) {
            assertThat(Files.readString(file)).as(file.toString())
                    .doesNotContain("StylesTable", "getStylesTable", "XSSFCellStyle");
        }
    }

    private static List<Path> javaFilesIn(Path folder) throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(path -> path.toString().endsWith(".java")).toList();
        }
    }
}
