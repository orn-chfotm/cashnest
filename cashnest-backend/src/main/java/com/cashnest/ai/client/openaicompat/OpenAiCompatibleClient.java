package com.cashnest.ai.client.openaicompat;

import com.cashnest.ai.client.AiCallException;
import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.AiFailureType;
import com.cashnest.ai.client.AiRequest;
import com.openai.errors.OpenAIInvalidDataException;
import com.openai.errors.OpenAIServiceException;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.List;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.BufferedSink;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.util.MimeTypeUtils;

/** OpenAI 형식의 Chat Completions를 부르는 구현. */
public class OpenAiCompatibleClient implements AiClient {

    private static final String CONTEXT_LENGTH_CODE = "context_length_exceeded";

    private final OpenAiChatModel chatModel;
    private final OpenAiChatOptions defaultOptions;
    private final String textModel;
    private final String visionModel;

    public OpenAiCompatibleClient(OpenAiCompatibleSettings settings) {
        this.defaultOptions = options(settings);
        this.chatModel = OpenAiChatModel.builder()
                .options(defaultOptions)
                .httpClientBuilderCustomizer(builder -> builder.interceptor(OpenAiCompatibleClient::sendOnce))
                .build();
        this.textModel = settings.textModel();
        this.visionModel = settings.visionModel();
    }

    // apiKey와 baseUrl을 비워 두면 SDK가 환경 변수를 직접 읽으므로 항상 설정값을 넣는다
    private static OpenAiChatOptions options(OpenAiCompatibleSettings settings) {
        return OpenAiChatOptions.builder()
                .baseUrl(settings.baseUrl())
                .apiKey(settings.apiKey())
                .model(settings.textModel())
                .temperature(settings.temperature())
                // null이면 요청에 필드가 실리지 않는다
                .reasoningEffort(settings.reasoningEffort())
                .timeout(settings.timeout())
                .maxRetries(0)
                // null이면 JVM 기본 프록시 설정을 따른다
                .proxy(settings.proxy())
                .build();
    }

    // maxRetries(0)은 SDK의 재시도만 끈다. OkHttp는 408·503·307·308 응답과 연결 오류에서 요청을 다시 보내므로
    // 본문을 한 번만 보낼 수 있다고 표시해 막는다
    private static Response sendOnce(Interceptor.Chain chain) throws IOException {
        Request request = chain.request();
        RequestBody body = request.body();
        if (body == null) {
            return chain.proceed(request);
        }
        return chain.proceed(request.newBuilder().method(request.method(), oneShot(body)).build());
    }

    private static RequestBody oneShot(RequestBody body) {
        return new RequestBody() {
            @Override
            public MediaType contentType() {
                return body.contentType();
            }

            @Override
            public long contentLength() throws IOException {
                return body.contentLength();
            }

            @Override
            public boolean isOneShot() {
                return true;
            }

            @Override
            public void writeTo(BufferedSink sink) throws IOException {
                body.writeTo(sink);
            }
        };
    }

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
