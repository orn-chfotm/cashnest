package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.PHOTO_LIMIT;
import static com.cashnest.upload.file.UploadFileFixtures.SHEET_LIMIT;
import static com.cashnest.upload.file.UploadFileFixtures.concat;
import static com.cashnest.upload.file.UploadFileFixtures.encode;
import static com.cashnest.upload.file.UploadFileFixtures.padImage;
import static com.cashnest.upload.file.UploadFileFixtures.padXlsx;
import static com.cashnest.upload.file.UploadFileFixtures.quadrants;
import static com.cashnest.upload.file.UploadFileFixtures.templateRows;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfRows;
import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.TestcontainersConfiguration;
import com.cashnest.global.security.JwtTokenProvider;
import com.cashnest.upload.file.UploadFileReader;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * multipart 크기 검사는 MockMvc를 거치지 않으므로 실제 포트의 서버에서 확인한다(BE 테스트 문서 규칙 3).
 * 접수 API 대신 테스트 전용 controller가 파일을 {@link UploadFileReader}로 읽는다.
 */
@Import({TestcontainersConfiguration.class, UploadMultipartSizeTest.ProbeController.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UploadMultipartSizeTest {

    private static final String BOUNDARY = "cashnest-test-boundary";
    private static final String TOO_LARGE_BODY =
            "{\"code\":\"FILE_TOO_LARGE\",\"message\":\"파일이 너무 큽니다. 사진은 10MB, 엑셀·CSV는 5MB까지 올릴 수 있습니다.\","
                    + "\"details\":[]}";

    private static final Path MULTIPART_DIRECTORY = createDirectory();

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider tokenProvider;

    // 임시 파일이 생긴다면 이 폴더에 생긴다
    @DynamicPropertySource
    static void multipartLocation(DynamicPropertyRegistry registry) {
        registry.add("spring.servlet.multipart.location", MULTIPART_DIRECTORY::toString);
    }

    @AfterAll
    static void deleteDirectory() throws IOException {
        try (Stream<Path> files = Files.list(MULTIPART_DIRECTORY)) {
            files.forEach(file -> file.toFile().delete());
        }
        Files.deleteIfExists(MULTIPART_DIRECTORY);
    }

    @Test
    void acceptsPhotoOfExactlyTenMegabytesWithoutTempFile() throws Exception {
        HttpResponse<String> response = upload("a.jpg", padImage(encode(quadrants(320, 160), "jpg"), PHOTO_LIMIT));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("RECEIPT:0");
    }

    @Test
    void acceptsXlsxOfExactlyFiveMegabytesWithoutTempFile() throws Exception {
        HttpResponse<String> response = upload("a.xlsx", padXlsx(xlsxOfRows(templateRows(1)), SHEET_LIMIT));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("TEMPLATE:0");
    }

    @Test
    void rejectsPhotoOneByteOverTenMegabytes() throws Exception {
        assertTooLarge(upload("a.jpg", padImage(encode(quadrants(320, 160), "jpg"), PHOTO_LIMIT + 1)));
    }

    @Test
    void rejectsXlsxOneByteOverFiveMegabytes() throws Exception {
        assertTooLarge(upload("a.xlsx", padXlsx(xlsxOfRows(templateRows(1)), SHEET_LIMIT + 1)));
    }

    // 11MB는 파일 크기 제한(10MB), 14MB는 요청 크기 제한(12MB)을 넘는다. 연결이 끊기지 않고 413 JSON이 와야 한다
    @ParameterizedTest
    @ValueSource(ints = {11, 14})
    void rejectsOversizedRequestWithJson(int megabytes) throws Exception {
        assertTooLarge(upload("a.jpg", new byte[megabytes * 1024 * 1024]));
    }

    private static void assertTooLarge(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(413);
        assertThat(response.body()).isEqualTo(TOO_LARGE_BODY);
    }

    private HttpResponse<String> upload(String fileName, byte[] content) throws Exception {
        byte[] body = concat(
                utf8("--" + BOUNDARY + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + fileName
                        + "\"\r\nContent-Type: application/octet-stream\r\n\r\n"),
                content,
                utf8("\r\n--" + BOUNDARY + "--\r\n"));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/test/upload-size"))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
                .header("Cookie", "access_token=" + tokenProvider.issueAccessToken(1L) + "; XSRF-TOKEN=t")
                .header("X-XSRF-TOKEN", "t")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new AssertionError("응답을 다 받기 전에 연결이 끊겼다: " + e.getMessage(), e);
        }
    }

    private static Path createDirectory() {
        try {
            return Files.createTempDirectory("cashnest-multipart-test");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @RestController
    static class ProbeController {

        private final UploadFileReader reader;
        private final Path location;

        ProbeController(UploadFileReader reader, @Value("${spring.servlet.multipart.location}") Path location) {
            this.reader = reader;
            this.location = location;
        }

        /** 입력 종류와, 요청을 처리하는 동안 multipart 폴더에 있는 파일 수를 돌려준다. */
        @PostMapping("/api/test/upload-size")
        String upload(@RequestParam("file") MultipartFile file) throws IOException {
            long files;
            try (Stream<Path> entries = Files.list(location)) {
                files = entries.count();
            }
            return reader.read(file.getOriginalFilename(), file.getBytes()).sourceType() + ":" + files;
        }
    }
}
