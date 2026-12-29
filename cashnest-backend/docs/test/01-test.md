# 테스트 (JUnit 5, Testcontainers)

- 실행: `cashnest-backend`에서 `./gradlew test`. Docker가 실행 중이어야 한다(Testcontainers). PA·PL의 test 증거는 이 명령의 종료 코드와 결과(테스트 수, 실패한 테스트 이름)다. 상세 결과는 `build/reports/tests/test/index.html`.
- DB를 쓰는 테스트는 `@SpringBootTest` + `@Import(TestcontainersConfiguration.class)`로 실제 PostgreSQL(`postgres:16-alpine`)에서 실행한다. 스택에 없는 DB(H2 등)는 쓰지 않는다. 프로파일은 지정하지 않는다(접속 정보는 `@ServiceConnection`이 넣고, `local` 전용 테스트 계정은 생기지 않는다).
- 필수 대상(세부 규칙은 링크한 문서를 따른다):
  1. DTO 제약의 경계값: [입력 검증의 테스트](../dto/03-validation.md)
  2. API 요청: 성공 응답, 잘못된 요청의 400, 인증이 필요한 API의 401, CSRF 헤더 없는 POST·PUT·DELETE의 403, 다른 사용자 리소스의 404([API 계약 §1](../../../docs/project/03-api-contract.md))
  3. 직접 작성한 쿼리와 projection의 실행 결과: [DTO record 규칙 3](../dto/01-record.md)
  4. `docs/project/`의 '필수 테스트' 항목(마이그레이션, 테스트 계정 등): 해당 topic에서 만든다

## 규칙 1. 인증·CSRF를 거치는 요청 테스트는 보안 필터를 적용한다

> ⚠ 검증 전: auth topic에서 아래 예제로 403·401이 실제로 나오는지 확인한 뒤 표기를 지운다.

✅ 올바른 예
```java
// user/controller/AuthControllerTest.java
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AuthControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    void loginWithoutCsrfHeaderReturnsForbidden() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "user@example.com", "password": "abcd1234!@#$"}
                                """))
                .andExpect(status().isForbidden());
    }
}
```

❌ 금지 예
```java
// ❌ 보안 필터 없이 만든 MockMvc: CSRF·인증 검사를 거치지 않아 403·401 테스트가 의미 없다
mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
```

보안과 무관한 응답 형식 테스트(예: `global/error/handler/NotFoundResponseTest`)는 필터 없이 만들어도 된다.

## 규칙 2. AI HTTP(OpenAI, Ollama) 호출은 JDK 내장 가짜 서버로 확인한다

> 확인함(ai-base, 2026-12-28, JDK 21, Spring AI 2.1.0): 이 방법으로 만든 `OpenAiCompatibleClientTest`가 OpenAI와 Ollama 설정 양쪽에서 통과했다. 503 변환은 `AiExecutorTest`, 설정은 `AiClientConfigTest`, 구조는 `AiStructureTest`가 확인한다. 응답 예시는 OpenAI 공식 문서를 보고 만든 것이라 실제 API와 다를 수 있다.

- 도구는 JDK의 `com.sun.net.httpserver.HttpServer`다. 테스트용 의존성을 더하지 않는다.
- `127.0.0.1`의 0번 포트(빈 포트 자동 선택)에 연다. 고정 포트를 쓰지 않는다(로컬 실행 중인 BE·FE 포트와 겹치지 않게).
- OpenAI·Ollama 구현의 `base-url`을 `http://127.0.0.1:<포트>/v1`로, 키를 테스트용 가짜 문자열로 준다. 실제 키와 실제 주소는 쓰지 않는다.
- 핸들러는 `POST /v1/chat/completions`의 요청 본문과 헤더를 저장해 두고, 테스트가 정한 상태 코드와 본문을 돌려준다.
- 확인할 것: 요청의 model·지시문·이미지 포함(테스트에서 저장한 본문 검사), 정상 응답의 구조화 변환, 4xx·5xx(429 포함) → 503 `AI_UNAVAILABLE`, 시간 초과(설정 타임아웃을 짧게 두고 핸들러가 그보다 오래 대기) → 503, 형식이 맞지 않는 본문 → 503, HTTP 200이지만 finish_reason이 length(본문이 정상 JSON이어도)·content_filter이거나 refusal이 있는 응답 → 503, choices가 빈 응답 → 503, 400과 code context_length_exceeded → 503이고 실패 종류 `CONTEXT_EXCEEDED`, 재시도 없음(요청이 1번만 들어왔는지).
- 공통 호출 코드(`openaicompat`)의 위 항목은 OpenAI와 Ollama 설정 양쪽으로 실행한다(파라미터 테스트). 방식마다 따로 확인할 것:
  - Ollama: 요청 본문에 `reasoning_effort` `none`이 있다. 이미지가 없으면 텍스트 모델, 있으면 비전 모델이다(기본값이 같으므로 테스트 설정에서는 두 이름을 다르게 준다). `OPENAI_API_KEY` 설정값이 있어도 `Authorization` 헤더에 그 값이 없다. 404(모델 없음)와 연결 거부 → `PROVIDER_ERROR`. 재전송 없음. JVM 프록시 설정이 있어도 요청이 프록시로 가지 않는다.
  - OpenAI: 요청 본문에 `reasoning_effort`가 없다(기존 요청 형식 유지).
  - 설정: `ollama`는 키와 Ollama 서버 없이 기동한다. `ollama.base-url`이 이 컴퓨터의 주소가 아니면 기동이 실패한다. `provider`마다 `AiClient` Bean이 하나다.
  - 구조: `ai/client` 폴더 사이의 import 방향(AI 호출 규칙 12).
- 실제 Ollama 확인은 자동 테스트에 넣지 않는다(모델이 있는 PC에서만 되고 한 번에 1분 안팎 걸린다). 통합 뒤 수동으로 텍스트 1건, 이미지 1건, 컨텍스트를 넘는 입력 1건(실패, `PROVIDER_ERROR`), Ollama를 끈 상태 1건(실패, `PROVIDER_ERROR`)까지 4건을 `ollama` 설정의 `AiClient`로 부르고 결과를 PL 보고에 남긴다. 확인용 코드는 커밋하지 않고 가짜 데이터만 쓴다.
- 테스트가 끝나면 `server.stop(0)`으로 닫는다.

✅ 올바른 예
```java
// ai/client/openaicompat/OpenAiCompatibleClientTest.java
private HttpServer server;
private final List<String> requestBodies = new CopyOnWriteArrayList<>();

@BeforeEach
void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/v1/chat/completions", exchange -> {
        requestBodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(responseStatus, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    });
    server.start();
    baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
}

@AfterEach
void stopServer() {
    server.stop(0);
}
```

❌ 금지 예
```java
// ❌ 실제 주소와 환경변수의 키: 테스트가 과금되고 키가 없으면 실패한다
OpenAiChatOptions.builder().baseUrl("https://api.openai.com/v1").apiKey(System.getenv("OPENAI_API_KEY"));
```
