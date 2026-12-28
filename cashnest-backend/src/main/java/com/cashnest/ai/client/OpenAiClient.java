package com.cashnest.ai.client;

import com.openai.errors.OpenAIInvalidDataException;
import com.openai.errors.OpenAIServiceException;
import java.io.InterruptedIOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.util.MimeTypeUtils;

/** OpenAI Chat Completions를 부르는 구현. */
@RequiredArgsConstructor
public class OpenAiClient implements AiClient {

    private static final String CONTEXT_LENGTH_CODE = "context_length_exceeded";

    private final OpenAiChatModel chatModel;
    private final OpenAiChatOptions defaultOptions;
    private final String textModel;
    private final String visionModel;

    @Override
    public <T> T call(AiRequest<T> request) {
        try {
            BeanOutputConverter<T> converter = new BeanOutputConverter<>(request.resultType());
            Generation generation = chatModel.call(prompt(request, converter.getJsonSchema())).getResult();
            return convert(converter, completedText(generation));
        } catch (AiCallException e) {
            throw e;
        } catch (RuntimeException e) {
            // 원래 예외에는 응답 원문이나 프롬프트가 섞일 수 있어 실패 종류만 넘긴다
            throw new AiCallException(failureTypeOf(e));
        }
    }

    private Prompt prompt(AiRequest<?> request, String jsonSchema) {
        List<Media> images = request.images().stream()
                .map(image -> Media.builder()
                        .mimeType(MimeTypeUtils.parseMimeType(image.mimeType()))
                        .data(image.bytes())
                        .build())
                .toList();
        OpenAiChatOptions options = defaultOptions.mutate()
                .model(images.isEmpty() ? textModel : visionModel)
                .responseFormat(OpenAiChatModel.ResponseFormat.builder().jsonSchema(jsonSchema).build())
                .build();
        return new Prompt(List.of(new SystemMessage(request.systemPrompt()),
                UserMessage.builder().text(request.userText()).media(images).build()), options);
    }

    /** 정상으로 끝난 응답의 본문만 돌려준다. 거부는 본문이 비어 있으므로 종료 사유를 본문보다 먼저 본다. */
    private static String completedText(Generation generation) {
        if (generation == null) {
            throw new AiCallException(AiFailureType.EMPTY);
        }
        AiFailureType failure = switch (generation.getMetadata().getFinishReasonCategory()) {
            case COMPLETED -> null;
            case TRUNCATED -> AiFailureType.TRUNCATED;
            case FILTERED -> AiFailureType.FILTERED;
            default -> AiFailureType.INVALID_FORMAT;
        };
        if (failure != null) {
            throw new AiCallException(failure);
        }
        String text = generation.getOutput().getText();
        if (text == null || text.isBlank()) {
            throw new AiCallException(AiFailureType.EMPTY);
        }
        return text;
    }

    private static <T> T convert(BeanOutputConverter<T> converter, String text) {
        T result;
        try {
            result = converter.convert(text);
        } catch (RuntimeException e) {
            throw new AiCallException(AiFailureType.INVALID_FORMAT);
        }
        if (result == null) {
            throw new AiCallException(AiFailureType.EMPTY);
        }
        return result;
    }

    private static AiFailureType failureTypeOf(RuntimeException error) {
        // 헤더를 받은 뒤의 본문 지연은 본문 파싱 예외로 오므로 시간 초과를 먼저 확인한다
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof InterruptedIOException) {
                return AiFailureType.TIMEOUT;
            }
        }
        if (error instanceof OpenAIServiceException serviceError) {
            return serviceError.code().filter(CONTEXT_LENGTH_CODE::equals).isPresent()
                    ? AiFailureType.CONTEXT_EXCEEDED
                    : AiFailureType.PROVIDER_ERROR;
        }
        if (error instanceof OpenAIInvalidDataException) {
            return AiFailureType.INVALID_FORMAT;
        }
        return AiFailureType.PROVIDER_ERROR;
    }
}
