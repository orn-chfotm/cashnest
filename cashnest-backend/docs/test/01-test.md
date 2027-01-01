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
- 실제 Ollama 확인은 자동 테스트에 넣지 않는다(모델이 있는 PC에서만 되고 한 번에 1분 안팎 걸린다). 통합 뒤 수동으로 텍스트 1건, 이미지 1건, 컨텍스트를 넘는 입력 1건(실패, `PROVIDER_ERROR`), Ollama를 끈 상태 1건(실패, `PROVIDER_ERROR`)까지 4건을 `ollama` 설정의 `AiClient`로 부르고 결과를 PL 보고에 남긴다. 확인용 코드는 커밋하지 않고 가짜 데이터만 쓴다. 모델, Ollama 버전, 컴퓨터 중 하나라도 바뀌면 실제 Ollama로 통합 결과를 확인하기 전에 [AI 호출 규칙 13](../ai/01-ai-call.md)의 두 조건을 먼저 확인한다.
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
  4. 자리가 차면 503 `UPLOAD_QUEUE_FULL`이고 행과 사용량이 남지 않는다. AI에 물을 쌍이 있는 템플릿은 `READY`, `duplicateCheck` `FAILED`, 0회다.
  5. 재시작 정리를 직접 불러 진행 중인 행이 `FAILED`(`SERVER_STOPPED`)가 되고 1회만 돌아오는지 확인한다. 두 번 불러도 같다.
  6. API 계약 §8 사용량 표의 줄마다 1건.
  7. 접수 거절의 코드와 순서. 정확히 10MB인 사진과 5MB인 엑셀은 접수되고, 그보다 크면 413 `FILE_TOO_LARGE`다. multipart 크기 검사는 실제 포트를 연 서버(`webEnvironment = RANDOM_PORT`)로 확인한다. MockMvc는 이 검사를 거치지 않는다.
  8. 파일: 1,000행과 1,001행, 100번째 열과 101번째 열의 값(엑셀, CSV), 101번째 열부터 공백만 있는 파일(열 제한에 걸리지 않음), UTF-8·BOM·CP949, 수식, 압축 폭탄, 항목은 각각 50MB 이하지만 합계가 50MB를 넘는 엑셀, 글꼴이 매우 많은 엑셀, 마지막 열에 공백만 있는 행이 많은 엑셀, 날짜 서식(내장, 사용자 지정), 외부 참조, 확장자만 바꾼 파일, 암호가 걸린 엑셀, 회전값이 있는 사진, 위치 정보 제거, 화소 수 초과, 줄인 뒤에도 한 변이 65,500을 넘는 사진. 접수 뒤 임시 폴더에 파일이 생기지 않는다. 압축을 푼 합계가 정확히 50MB이면 읽고 50MB를 1바이트 넘으면 거절하는지는 자동 테스트(`XlsxUncompressedTotalTest`)로 확인한다. 항목의 크기를 데이터 뒤의 data descriptor에 적은 ZIP과 local header에 적은 ZIP을 모두 확인한다. 글꼴이 매우 많은 엑셀과 마지막 열(XFD)에 공백만 있는 행이 많은 엑셀을 읽을 때 걸리는 시간과 메모리 사용량은 [PL 보고](../../../docs/reports/pl/2026-12-29-upload.md) 5.7절의 수동 측정을 근거로 한다. 두 경우 모두 같은 규모의 파일을 넣는 자동 테스트는 없다.
  9. AI에 보낸 요청(대역이 저장한 것)에 회원의 이메일, 회원 id, 카테고리 id가 없다. 열을 묻는 요청의 칸 값과 카테고리 추천 요청의 가게 이름은 숫자가 모두 9다. 중복을 묻는 요청은 두 거래의 메모와 결제수단에서 4자리 이상 이어진 숫자(하이픈으로 이어진 번호 포함)가 모두 9이고, '2호점' 같은 짧은 숫자는 그대로다.
  10. AI가 목록에 없는 카테고리, 범위를 벗어난 날짜·금액, 보내지 않은 줄 번호를 줘도 걸러진다. 실제로 쓰는 열이 겹치면 `COLUMNS_NOT_RECOGNIZED`다: 출금·입금 기준에서 날짜와 출금, 날짜와 입금, 출금과 입금이 같은 열일 때, 그 밖의 기준에서 날짜와 금액이 같은 열일 때. 출금·입금 기준에서 날짜 A, 출금 B, 입금 C, 금액 B로 답하면 금액 열은 쓰지 않으므로 이 검사에 걸리지 않고, 나머지가 맞으면 후보가 만들어진다. 다른 양식에서 BE가 결제수단 열을 정하지 못했고 AI가 그 열을 글자 `"null"`(예: `" NuLl "`)로 답하면 결제수단이 빈 후보가 만들어지고, AI가 날짜 열을 그렇게 답하고 BE도 날짜 열을 정하지 못하면 `COLUMNS_NOT_RECOGNIZED`이며, 영수증·텍스트에서 메모나 결제수단을 그렇게 답하면 후보의 해당 값이 비어 있다. 다른 양식의 엑셀·CSV에서 메모 칸에 적힌 글자 `null`은 후보의 메모에 그대로 남는다. 카테고리 추천 요청의 지시문에 유형 코드 대신 목록의 이름을 쓰라는 문장이 있다. 텍스트 10줄은 1번, 11줄은 2번, 40줄은 4번 보낸다.
  11. 저장: 1건, 1,000건, 0건, 1,001건. 1,000건에서 카테고리 조회가 행마다 나가지 않는다. 실패하면 거래 0건이고 업로드가 남으며 details가 잘못된 행을 모두 가리킨다.
  12. 로그에 파일 이름, 파일 내용, AI 응답이 없다(`local` 프로파일의 SQL 값 로그는 제외). 형식이 잘못된 링크가 든 엑셀은 정상으로 읽을 때와 읽지 못할 때 모두 링크 주소가 로그에 없다. 예상하지 못한 처리 오류는 업로드 id와 예외 클래스 이름만 남는다.
  13. 엑셀 하나를 읽는 동안 온 다른 엑셀은 기다렸다가 차례가 오면 접수된다. 차례가 오지 않으면 503 `UPLOAD_QUEUE_FULL`이고 업로드와 사용량이 남지 않으며 템플릿도 같다. 읽기에 실패한 뒤에도 다음 파일이 접수된다. csv, 사진, 텍스트는 기다리지 않는다. 테스트에서 실제로 10초를 기다리지 않도록 기다리는 시간을 바꿀 수 있게 한다. `xlsx-read-concurrency`가 2면 두 개를 함께 읽고 세 번째가 기다린다. 0이면 기동에 실패한다.
  14. 유형이 빈 후보는 금액이 같고 날짜가 하루 안쪽인 내 거래(지출, 수입)와 같은 파일의 앞 행(유형 있음, 없음)에 모두 비교된다. 앞 행의 유형만 비어 있어도 같다. 둘 다 유형이 있고 서로 다르면 비교하지 않는다. AI에 보낸 요청에 유형을 모른다는 것이 드러난다. 응답에서 유형이 빈 `FILE` 상대의 type은 null이다. 40쌍을 넘어 묻지 않은 쌍이 있는 행은 중복으로 의심한 쌍이 있으면 `SUSPECTED`, 없으면 `UNCHECKED`다.
  15. 다른 양식의 머리글과 열 제목: 거래일자, 찾으신금액, 맡기신금액, 적요, 잔액으로 된 표에 적요가 있는 출금 행과 입금 행을 넣으면 열을 묻는 AI 요청 없이 출금은 지출, 입금은 수입으로 읽히고 카테고리 추천은 요청한다. `출금(원)`과 `거래 일자`는 아는 제목이고 `금액(외화)`는 모르는 제목이다. 파일에서 읽은 행 가운데 머리글이 15번째면 확정하고 16번째면 확정하지 않는다. 빈 행이 있어도 후보의 행 번호는 원래 파일의 행 번호다. 같은 항목의 제목이 둘이면(이용일과 승인일, 내용과 적요, 결제수단과 카드명) BE가 그 항목을 정하지 않는다. 금액 제목이 출금이나 입금 제목과 함께 있으면(한쪽만 있어도) 확정하지 않는다. 머리글 위에 제목 줄이 있으면 확정한 머리글 아래의 행만 후보가 된다.
  16. BE가 정한 열과 AI의 답: 금액 열 하나로 확정한 표는 AI에 묻고, AI가 날짜 열과 금액 열을 다르게 답해도 BE가 정한 열로 읽는다. AI가 답한 구분 열(승인·취소)과 `ALL_EXPENSE`는 그대로 적용된다. `SIGN`은 AI의 금액 열이 BE와 같을 때만 적용되고 다르면 유형이 빈다. 출금·입금 기준이라고 답해도 유형이 빈다. 출금·입금으로 확정하고 메모 열을 정하지 못해 AI에 물었을 때는 AI가 답한 유형 기준이나 머리글 행과 관계없이 출금·입금 기준을 유지한다. AI가 다른 머리글 행을 답하거나 머리글을 답하지 않으면 AI의 답을 쓰지 않는다. BE가 결제수단 열을 정하지 못했을 때 AI가 `잔액`, `승인번호`, `이용시간`, `할부`, `할부개월` 중 하나를 결제수단 열로 답하면 후보의 결제수단이 빈다. BE가 결제수단 열을 정했으면 그 열을 쓴다. 버린 답이 표 밖의 열이어도 실패하지 않는다. 머리글을 확정했고 AI가 같은 머리글 행을 답한 표에서 BE가 결제수단 열을 정하지 못한 경우를 확인한다. AI가 결제수단 열을 열 문자가 아닌 글자(`결제 수단`)나 표의 마지막 열보다 오른쪽인 열로 답해도 나머지 조건이 맞으면 후보가 만들어진다. 각 후보의 `paymentMethod`는 null이고 `errors`에 `paymentMethod` 오류가 없다. BE가 메모 열을 정하지 못했을 때도 같은 두 경우에 `memo`가 null이고 `memo` 오류가 없다. 두 답이 모두 표 밖이면 두 항목만 비우고, 한 답만 표 밖이면 다른 항목의 정상 값은 남긴다. 머리글을 확정하지 못한 표에서 메모 열이나 결제수단 열을 같은 방식으로 답하면 `COLUMNS_NOT_RECOGNIZED`다. 유형 기준이 `TYPE_COLUMN`이면 표 밖의 유형 열 때문에 유형만 비고, `ALL_EXPENSE`나 출금·입금 기준이면 표 밖의 유형 열이 있어도 해당 기준으로 유형을 정한다. 머리글을 확정하지 못한 표에서 AI가 날짜 열을 답하면 그 답을 쓰고, null이나 글자 `"null"`이나 잔액 열로 답하면 머리글 행의 날짜 제목 열(하나일 때)로 읽는다. BE가 정한 날짜 열이나 금액 열에서 비어 있지 않은 값의 정확히 절반만 읽히면 AI에 다시 묻지 않고 `COLUMNS_NOT_RECOGNIZED`다. AI의 답 자체를 확인하는 기존 테스트는 BE가 확정하지 못하는 제목을 써야 한다. BE가 머리글을 확정한 표와 확정하지 못한 표에서 다음을 각각 확인한다. AI는 실제 머리글 행을 답하고, 날짜와 금액을 읽을 수 있으며 유형도 정할 수 있게 한다. BE가 메모 열을 정하지 못했을 때 AI가 `예금주` 열을 메모 열로 답하면 모든 후보의 `memo`가 null이고 카테고리 추천 요청이 없다. BE가 결제수단 열을 정하지 못했을 때 AI가 `예금주` 열을 결제수단 열로 답하면 모든 후보의 `paymentMethod`가 null이다. 두 경우 모두 비교 조건에 맞는 거래를 넣어 중복 확인 요청이 실제로 나가는지 확인하고, 그 요청에 `예금주` 열의 값이 없는지 확인한다. 이름 열에 숫자가 섞인 값이 있어도 결과는 같다. BE가 이미 정한 메모 열이나 결제수단 열은 그대로 쓴다. BE가 메모 열을 정하지 못했을 때 AI가 `가맹점 이름` 열을 메모 열로 답하면 그 열의 값을 메모로 쓴다.
  17. BE가 직접 표시하는 중복: 날짜·금액·메모가 같은 내 거래가 있는 행은 중복 확인의 AI 요청 없이 `SUSPECTED`이고 reason이 고정 문장이다. 메모의 앞뒤 공백만 달라도 같다. 대소문자나 가운데 공백이 다르거나, 한쪽이나 양쪽 메모가 비었거나(공백뿐인 메모 포함), 날짜가 하루 다르면 AI에 묻는다. 번호만 다른 메모(가리면 같아지는 것)는 같지 않다. 같은 파일의 두 행에 앞 200자가 같고 201번째 글자만 다른 메모를 넣어도 같지 않다. 날짜·금액·메모가 같아도 양쪽에 유형이 있고 서로 다르면 비교하지 않고, 한쪽이나 양쪽 유형이 비어 있으면 BE가 직접 표시한다. 같은 파일의 앞 행과 같으면 뒤 행에만 표시한다. 내 거래와 앞 행이 모두 같으면 matches에서 내 거래가 먼저다. 조건에 맞는 거래가 4건이면 matchCount는 4이고 matches는 3건이다. 같은 날의 44번째 상대만 메모가 같아도 표시한다. 표시한 행에 메모가 다른 같은 날 거래나 하루 다른 거래가 더 있어도 묻지 않고 matches에 넣지 않는다.
  18. 중복 확인의 상태와 사용량: BE가 직접 표시한 행을 뺀 뒤 파일 순서대로 AI에 물을 쌍을 세어 40번째까지 묻고 41번째는 묻지 않는다. 파일 순서대로 AI에 물을 40쌍을 모두 고른 뒤에 나오는 행도 직접 표시 조건에 맞으면 `SUSPECTED`다. BE가 직접 표시한 행도 뒤 행의 상대가 된다. AI에 물을 쌍이 없으면 중복 확인의 AI 요청이 없고 `NOT_NEEDED`이며, 템플릿은 접수 응답에서 `READY`이고 0회다. BE가 직접 표시한 행과 AI에 물은 행이 함께 있고 중복 확인 호출이 모두 성공하면 `DONE`이다. 중복 확인의 두 번째 호출이 실패하면 업로드는 `READY`, `duplicateCheck`는 `FAILED`이고, BE가 직접 표시한 행은 `SUSPECTED`로 남으며, 비슷한 거래가 있는 나머지 행은 `UNCHECKED`, 비슷한 거래가 없는 행의 duplicate는 null이다. 템플릿이 사용량이나 대기 자리가 없어 AI 확인을 건너뛸 때도 같다. duplicateCount는 남은 `SUSPECTED` 행의 수다. 다른 양식이 AI를 한 번도 부르지 않고 끝나도(출금·입금과 적요 제목이 있고 적요 값이 모두 비었으며 비슷한 거래가 없는 파일) 사용량은 1회다.
- 구조 테스트: `ai`가 import하지 않는 도메인에 `upload`를 더한다. `global`·`ledger`·`category`는 `upload`를 import하지 않는다. `upload`는 `ai.client`의 `openaicompat`·`api`·`local`을 import하지 않는다. `executeReserved`와 `cancelInCurrentTransaction`은 `ai`와 `upload` 밖에서 쓰지 않는다. `org.apache.poi`·`org.apache.commons.csv`는 `upload`에서만 import한다.
- 실제 Ollama 확인은 수동으로 하고 PL 보고에 남긴다. 가짜 데이터만 쓴다: 10줄과 40줄 텍스트, 다른 양식의 카테고리 추천, 중복 40쌍(10쌍씩 4번), 앞쪽 15행(숫자 가림, 열 문자), 110만 화소 사진의 시간과 결과.
