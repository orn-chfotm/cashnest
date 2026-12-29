package com.cashnest.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.ai.client.AiRequest;
import java.io.IOException;
import java.lang.reflect.RecordComponent;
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

    private static final String CLIENT = "com.cashnest.ai.client.";

    /** 폴더 바로 아래 파일만. 폴더가 없으면 예외, 비었으면 실패한다. */
    private static List<Path> directJavaFilesIn(String packagePath) throws IOException {
        try (Stream<Path> files = Files.list(MAIN.resolve(packagePath))) {
            List<Path> found = files.filter(path -> path.toString().endsWith(".java")).toList();
            assertThat(found).as(packagePath).isNotEmpty();
            return found;
        }
    }

    private static List<String> importsOf(Path file) throws IOException {
        return Files.readAllLines(file).stream()
                .filter(line -> line.startsWith("import "))
                .map(line -> line.substring("import ".length()).replaceFirst("^static ", ""))
                .toList();
    }

    private static void assertNoImport(List<Path> files, String... prefixes) throws IOException {
        assertThat(files).isNotEmpty();
        for (Path file : files) {
            assertThat(importsOf(file)).as(file.toString())
                    .noneMatch(name -> Stream.of(prefixes).anyMatch(name::startsWith));
        }
    }

    /** AI 호출 규칙 12: 제공자 SDK와 HTTP client는 openaicompat에서만 쓴다. */
    @Test
    void providerLibrariesAreImportedOnlyByOpenAiCompat() throws IOException {
        Path compat = MAIN.resolve("ai/client/openaicompat");
        List<Path> others = javaFilesIn("").stream().filter(path -> !path.startsWith(compat)).toList();

        assertThat(javaFilesIn("ai/client/openaicompat")).isNotEmpty();
        assertNoImport(others, "com.openai.", "okhttp3.", "org.springframework.ai.");
    }

    @Test
    void openAiCompatDoesNotDependOnProvidersOrUpperLayers() throws IOException {
        assertNoImport(javaFilesIn("ai/client/openaicompat"), CLIENT + "api.", CLIENT + "local.", CLIENT + "mock.",
                "com.cashnest.ai.config.", "com.cashnest.ai.service.");
    }

    @Test
    void providersDoNotDependOnEachOther() throws IOException {
        assertNoImport(javaFilesIn("ai/client/api"), CLIENT + "local.", CLIENT + "mock.");
        assertNoImport(javaFilesIn("ai/client/local"), CLIENT + "api.", CLIENT + "mock.");
        assertNoImport(javaFilesIn("ai/client/mock"), CLIENT + "api.", CLIENT + "local.", CLIENT + "openaicompat.");
    }

    @Test
    void commonClientTypesDoNotDependOnSubpackages() throws IOException {
        assertNoImport(directJavaFilesIn("ai/client"), CLIENT + "openaicompat.", CLIENT + "api.", CLIENT + "local.",
                CLIENT + "mock.");
    }

    @Test
    void serviceAndConfigDoNotDependOnClientImplementations() throws IOException {
        assertNoImport(javaFilesIn("ai/service"), CLIENT + "openaicompat.", CLIENT + "api.", CLIENT + "local.",
                CLIENT + "mock.");
        assertNoImport(javaFilesIn("ai/config"), CLIENT);
    }

    @Test
    void aiDoesNotDependOnOtherDomains() throws IOException {
        List<Path> files = javaFilesIn("ai");

        assertThat(files).isNotEmpty();
        for (Path file : files) {
            assertThat(Files.readString(file)).as(file.toString()).doesNotContain(
                    "com.cashnest.ledger", "com.cashnest.category", "com.cashnest.statistics", "com.cashnest.user",
                    "com.cashnest.upload");
        }
    }

    /** AI 호출 규칙 3·4의 예외: 예약 방식의 두 메서드는 upload만 쓴다. */
    @Test
    void reservedCallAndCancellationAreUsedOnlyByAiAndUpload() throws IOException {
        List<Path> others = javaFilesIn("").stream()
                .filter(path -> !path.startsWith(MAIN.resolve("ai")) && !path.startsWith(MAIN.resolve("upload")))
                .toList();

        assertThat(others).isNotEmpty();
        for (Path file : others) {
            assertThat(Files.readString(file)).as(file.toString())
                    .doesNotContain("executeReserved", "cancelInCurrentTransaction");
        }
    }

    /** 규칙 2: AI에 넘기는 입력에는 회원 식별 정보를 넣을 자리가 없다. */
    @Test
    void aiRequestHasNoUserIdentifyingComponent() {
        assertThat(AiRequest.class.getRecordComponents()).extracting(RecordComponent::getName)
                .containsExactly("feature", "systemPrompt", "userText", "images", "resultType");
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
