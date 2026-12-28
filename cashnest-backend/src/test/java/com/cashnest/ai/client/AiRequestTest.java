package com.cashnest.ai.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.ai.domain.AiFeature;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

/** AI 입력 타입의 문자열 표현에 프롬프트와 이미지 내용이 나오지 않는지 확인한다. */
class AiRequestTest {

    private static final String SYSTEM_PROMPT = "SYSTEM-PROMPT-SECRET-2b7e";
    private static final String USER_TEXT = "USER-TEXT-SECRET-5c1a";
    private static final byte[] IMAGE_BYTES = "IMAGE-SECRET-a41d".getBytes(StandardCharsets.UTF_8);

    record ScanResult(String title) {
    }

    @Test
    void requestToStringHasNoPromptOrImageContent() {
        AiImage image = new AiImage(IMAGE_BYTES, "image/png");
        AiRequest<ScanResult> request = new AiRequest<>(AiFeature.UPLOAD_SCAN, SYSTEM_PROMPT, USER_TEXT,
                List.of(image, image, image), ScanResult.class);

        assertThat(request.toString())
                .doesNotContain(SYSTEM_PROMPT, USER_TEXT, "IMAGE-SECRET", Arrays.toString(IMAGE_BYTES),
                        Base64.getEncoder().encodeToString(IMAGE_BYTES))
                .contains(AiFeature.UPLOAD_SCAN.name(), ScanResult.class.getSimpleName())
                // 이미지는 목록이 아니라 개수만 남긴다(images=3 또는 imageCount=3)
                .containsPattern("(images|imageCount)=3\\b");
    }

    @Test
    void imageToStringHasNoByteContent() {
        assertThat(new AiImage(IMAGE_BYTES, "image/png").toString())
                .doesNotContain("IMAGE-SECRET", Arrays.toString(IMAGE_BYTES),
                        Base64.getEncoder().encodeToString(IMAGE_BYTES));
    }
}
