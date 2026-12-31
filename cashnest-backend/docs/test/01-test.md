# 테스트 (JUnit 5, Testcontainers)

- 실행: `cashnest-backend`에서 `./gradlew test`. Docker가 실행 중이어야 한다(Testcontainers). PA·PL의 test 증거는 이 명령의 종료 코드와 결과(테스트 수, 실패한 테스트 이름)다. 상세 결과는 `build/reports/tests/test/index.html`.
- DB를 쓰는 테스트는 `@SpringBootTest` + `@Import(TestcontainersConfiguration.class)`로 실제 PostgreSQL(`postgres:16-alpine`)에서 실행한다. 스택에 없는 DB(H2 등)는 쓰지 않는다. 프로파일은 지정하지 않는다(접속 정보는 `@ServiceConnection`이 넣고, `local` 전용 테스트 계정은 생기지 않는다).
- 필수 대상(세부 규칙은 링크한 문서를 따른다):
  1. DTO 제약의 경계값: [입력 검증의 테스트](../dto/03-validation.md)
  2. API 요청: 성공 응답, 잘못된 요청의 400, 인증이 필요한 API의 401, CSRF 헤더 없는 POST·PUT·DELETE의 403, 다른 사용자 리소스의 404([API 계약 §1](../../../docs/project/03-api-contract.md))
  3. 직접 작성한 쿼리와 projection의 실행 결과: [DTO record 규칙 3](../dto/01-record.md)
  4. `docs/project/`의 '필수 테스트' 항목(마이그레이션, 테스트 계정 등): 해당 topic에서 만든다
  5. 업로드: [데이터 모델 §8](../../../docs/project/04-data-model.md)의 필수 테스트와 아래 규칙 3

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
  - Ollama: 요청 본문에 `reasoning_effort` `none`이 있다. 이미지가 없으면 텍스트 모델, 있으면 비전 모델이다(기본값이 같으므로 테스트 설정에서는 두 이름을 다르게 준다). `OPENAI_API_KEY` 설정값이 있어도 `Authorization` 헤더에 그 값이 없다. 404(모델 없음)와 연결 거부 → `PROVIDER_ERROR`. 재전송 없음. JVM HTTP 프록시 설정이 있어도 요청이 그 프록시로 가지 않는다.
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

## 규칙 3. 업로드의 뒤 처리는 멈출 수 있는 AI 대역으로 확인한다
- `AiClient` 대역이 신호를 받을 때까지 기다리게 해 순서 대기와 처리 중을 만든다. `Thread.sleep`으로 시간을 맞추지 않는다. 상태는 정한 시간 안에서 되풀이해 확인한다. 대역의 대기는 테스트가 끝날 때 반드시 푼다.
- 테스트 트랜잭션(`@Transactional`)을 쓰지 않는다. 작업 스레드가 커밋되지 않은 행을 볼 수 없다. 만든 데이터는 테스트가 지운다.
- 확인할 것:
  1. 접수가 AI를 기다리지 않고 응답한다. 앞 작업이 처리 중이면 다음 접수는 `QUEUED`이고, 끝나면 접수한 순서대로 `PROCESSING`이 된다.
  2. 순서 대기 중 취소: AI 호출이 없고, 사용량이 돌아오고, 가득 찼던 자리에 다른 회원이 바로 접수된다.
  3. 처리 중 취소: AI가 뒤늦게 답해도 업로드가 다시 생기지 않는다. 새 파일은 `QUEUED`로 접수되고 앞 호출이 끝난 뒤 시작한다.
  4. 자리가 차면 503 `UPLOAD_QUEUE_FULL`이고 행과 사용량이 남지 않는다. 비교할 쌍이 있는 템플릿은 `READY`, `duplicateCheck` `FAILED`, 0회다.
  5. 재시작 정리를 직접 불러 진행 중인 행이 `FAILED`(`SERVER_STOPPED`)가 되고 1회만 돌아오는지 확인한다. 두 번 불러도 같다.
  6. API 계약 §8 사용량 표의 줄마다 1건.
  7. 접수 거절의 코드와 순서. 정확히 10MB인 사진과 5MB인 엑셀은 접수되고, 그보다 크면 413 `FILE_TOO_LARGE`다. multipart 크기 검사는 실제 포트를 연 서버(`webEnvironment = RANDOM_PORT`)로 확인한다. MockMvc는 이 검사를 거치지 않는다.
  8. 파일: 1,000행과 1,001행, 100번째 열과 101번째 열의 값(엑셀, CSV), 101번째 열부터 공백만 있는 파일(열 제한에 걸리지 않음), UTF-8·BOM·CP949, 수식, 압축 폭탄, 항목은 각각 50MB 이하지만 합계가 50MB를 넘는 엑셀, 글꼴이 매우 많은 엑셀, 마지막 열에 공백만 있는 행이 많은 엑셀, 날짜 서식(내장, 사용자 지정), 외부 참조, 확장자만 바꾼 파일, 암호가 걸린 엑셀, 회전값이 있는 사진, 위치 정보 제거, 화소 수 초과, 줄인 뒤에도 한 변이 65,500을 넘는 사진. 접수 뒤 임시 폴더에 파일이 생기지 않는다.
  9. AI에 보낸 요청(대역이 저장한 것)에 회원의 이메일, 회원 id, 카테고리 id가 없다. 열을 묻는 요청의 칸 값과 카테고리 추천 요청의 가게 이름은 숫자가 모두 9다. 중복을 묻는 요청은 두 거래의 메모와 결제수단에서 4자리 이상 이어진 숫자(하이픈으로 이어진 번호 포함)가 모두 9이고, '2호점' 같은 짧은 숫자는 그대로다.
  10. AI가 목록에 없는 카테고리, 범위를 벗어난 날짜·금액, 보내지 않은 줄 번호를 줘도 걸러진다. 실제로 쓰는 열이 겹치면 `COLUMNS_NOT_RECOGNIZED`다: 출금·입금 기준에서 날짜와 출금, 날짜와 입금, 출금과 입금이 같은 열일 때, 그 밖의 기준에서 날짜와 금액이 같은 열일 때. 출금·입금 기준에서 날짜 A, 출금 B, 입금 C, 금액 B로 답하면 금액 열은 쓰지 않으므로 이 검사에 걸리지 않고, 나머지가 맞으면 후보가 만들어진다. 다른 양식에서 AI가 결제수단 열을 글자 `"null"`(예: `" NuLl "`)로 답하면 결제수단이 빈 후보가 만들어지고, 날짜 열을 그렇게 답하면 `COLUMNS_NOT_RECOGNIZED`이며, 영수증·텍스트에서 메모나 결제수단을 그렇게 답하면 후보의 해당 값이 비어 있다. 다른 양식의 엑셀·CSV에서 메모 칸에 적힌 글자 `null`은 후보의 메모에 그대로 남는다. 카테고리 추천 요청의 지시문에 유형 코드 대신 목록의 이름을 쓰라는 문장이 있다. 텍스트 10줄은 1번, 11줄은 2번, 40줄은 4번 보낸다.
  11. 저장: 1건, 1,000건, 0건, 1,001건. 1,000건에서 카테고리 조회가 행마다 나가지 않는다. 실패하면 거래 0건이고 업로드가 남으며 details가 잘못된 행을 모두 가리킨다.
  12. 로그에 파일 이름, 파일 내용, AI 응답이 없다(`local` 프로파일의 SQL 값 로그는 제외). 형식이 잘못된 링크가 든 엑셀은 정상으로 읽을 때와 읽지 못할 때 모두 링크 주소가 로그에 없다. 예상하지 못한 처리 오류는 업로드 id와 예외 클래스 이름만 남는다.
  13. 엑셀 하나를 읽는 동안 온 다른 엑셀은 기다렸다가 차례가 오면 접수된다. 차례가 오지 않으면 503 `UPLOAD_QUEUE_FULL`이고 업로드와 사용량이 남지 않으며 템플릿도 같다. 읽기에 실패한 뒤에도 다음 파일이 접수된다. csv, 사진, 텍스트는 기다리지 않는다. 테스트에서 실제로 10초를 기다리지 않도록 기다리는 시간을 바꿀 수 있게 한다. `xlsx-read-concurrency`가 2면 두 개를 함께 읽고 세 번째가 기다린다. 0이면 기동에 실패한다.
  14. 유형이 빈 후보는 금액이 같고 날짜가 하루 안쪽인 내 거래(지출, 수입)와 같은 파일의 앞 행(유형 있음, 없음)에 모두 비교된다. 앞 행의 유형만 비어 있어도 같다. 둘 다 유형이 있고 서로 다르면 비교하지 않는다. AI에 보낸 요청에 유형을 모른다는 것이 드러난다. 응답에서 유형이 빈 `FILE` 상대의 type은 null이다. 40쌍을 넘어 묻지 않은 쌍이 있는 행은 중복으로 의심한 쌍이 있으면 `SUSPECTED`, 없으면 `UNCHECKED`다.
- 구조 테스트: `ai`가 import하지 않는 도메인에 `upload`를 더한다. `global`·`ledger`·`category`는 `upload`를 import하지 않는다. `upload`는 `ai.client`의 `openaicompat`·`api`·`local`을 import하지 않는다. `executeReserved`와 `cancelInCurrentTransaction`은 `ai`와 `upload` 밖에서 쓰지 않는다. `org.apache.poi`·`org.apache.commons.csv`는 `upload`에서만 import한다.
- 실제 Ollama 확인은 수동으로 하고 PL 보고에 남긴다. 가짜 데이터만 쓴다: 10줄과 40줄 텍스트, 다른 양식의 카테고리 추천, 중복 40쌍(10쌍씩 4번), 앞쪽 15행(숫자 가림, 열 문자), 110만 화소 사진의 시간과 결과.
