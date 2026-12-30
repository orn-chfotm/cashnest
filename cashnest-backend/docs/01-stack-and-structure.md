# Backend 기술 스택 / 구조

> 상위 문서: [루트 아키텍처](../../docs/project/02-architecture.md) · 이 문서는 BE 기술 내용만 다룬다.

## 1. 기술 스택

| 구분 | 선택 | 비고 | 도입 |
|---|---|---|---|
| 언어 | Java 21 (LTS) | | 1차 |
| 프레임워크 | Spring Boot 4.2.0 | Web, Validation, Security, Data JPA | 1차 |
| 빌드 | Gradle (Kotlin DSL) | | 1차 |
| ORM | Spring Data JPA (Hibernate) | | 1차 |
| DB 드라이버 | PostgreSQL JDBC | | 1차 |
| 동적/통계 쿼리 | QueryDSL (`io.github.openfeign.querydsl` 포크) | 필터 검색·집계 쿼리 | 1차 |
| DB 마이그레이션 | Flyway | `spring-boot-starter-flyway` + `flyway-database-postgresql` | 1차 |
| 인증 | Spring Security, JWT (jjwt) | | 1차 |
| 소셜 로그인 | Spring Security OAuth2 Client | | 후순위 (AUTH-03·04 착수 때) |
| AI 연동 | Spring AI (OpenAI, Ollama) | starter 없이 `spring-ai-bom` + `org.springframework.ai:spring-ai-openai`만 쓴다(새 의존성 없음). `ai` 패키지가 `OpenAiChatModel`(Chat Completions API)을 직접 만들고, 로컬 LLM(Ollama)도 같은 클래스로 Ollama의 `/v1`을 부른다. 구조화 결과는 `BeanOutputConverter`(spring-ai-model, Jackson 3)로 바꾼다. `ChatClient`(spring-ai-client-chat)는 쓰지 않는다 | 1차(의존성), ai-base(구성) |
| 엑셀/CSV 파싱 | Apache POI(`poi-ooxml`), Commons CSV | 스트리밍 읽기만 쓰고 `upload`에서만 import한다([업로드 처리](upload/01-upload-processing.md)) | 2차(upload) |
| API 문서 | springdoc-openapi (Swagger UI) | | 1차 |
| 코드 생성 | Lombok | `@RequiredArgsConstructor`(Spring Bean 생성자 주입), `@NoArgsConstructor`(Entity의 `protected` 기본 생성자)만 쓴다([생성자 주입](injection/01-constructor.md)) | 1차 |
| 테스트 | JUnit 5, Mockito, AssertJ(spring-boot-starter-test), spring-security-test, Testcontainers(PostgreSQL) | | 1차 |

- Lombok은 `@RequiredArgsConstructor`(Spring Bean의 생성자 주입)와 `@NoArgsConstructor`(Entity의 기본 생성자, `access = AccessLevel.PROTECTED`)만 쓴다. `@Getter`·`@Setter`·`@Data`·`@Builder`·`@AllArgsConstructor`·`@EqualsAndHashCode`·`@ToString`·`@Slf4j` 등 다른 어노테이션은 쓰지 않는다. DTO record·예외·테스트 코드에는 Lombok을 쓰지 않는다([생성자 주입](injection/01-constructor.md)).
- 버전은 project-setup(2026-12-01)에서 골랐다. 정확한 버전과 확인 결과는 아래 "고른 버전"에 있다. 버전을 올릴 때는 같은 항목을 다시 확인하고 이 절을 갱신하는 제안을 올린다.
- Spring AI 기동 확인: 모의 구현을 쓰는 설정(로컬·테스트)에서는 `OPENAI_API_KEY` 없이 `@SpringBootTest` 컨텍스트 로딩 테스트가 통과해야 한다.
- 후순위 의존성은 해당 기능 착수 때 넣는다. 미리 넣지 않는다.

### 고른 버전 (project-setup, 2026-12-01)

| 항목 | 버전 | 지정 위치 |
|---|---|---|
| Gradle wrapper | 9.9.3 | `gradle/wrapper/gradle-wrapper.properties` |
| Spring Boot | 4.2.0 | `build.gradle.kts` plugins |
| io.spring.dependency-management | 1.1.7 | `build.gradle.kts` plugins |
| Spring AI BOM (`spring-ai-openai`) | 2.1.0 | `springAiVersion` |
| springdoc-openapi-starter-webmvc-ui | 3.2.1 | `springdocVersion` |
| QueryDSL `querydsl-jpa` | 7.8.2 | `querydslVersion` |
| QueryDSL `querydsl-apt` | 7.8 | `querydslAptVersion` |
| Java toolchain | 21 | `java.toolchain` |
| Apache POI `org.apache.poi:poi-ooxml` | 6.0.1 | `poiVersion` |
| Apache Commons CSV `org.apache.commons:commons-csv` | 1.14.1 | `commonsCsvVersion` |

- Boot 4.2.0 BOM이 관리하는 버전(직접 지정하지 않음): Spring Framework 7.1.0, Hibernate 7.4.15.Final, Flyway 12.11.0, PostgreSQL JDBC 42.7.14, Testcontainers 2.0.5, Jackson 3.1.8, Lombok 1.18.48.
- Web 스타터는 Boot 4의 이름 `spring-boot-starter-webmvc`를 쓴다.
- Java: Gradle을 실행하는 JDK가 17이어도 toolchain이 JDK 21(`~/.jdks/corretto-21.0.10`)을 찾아 컴파일·테스트한다.

확인 결과:
- Spring AI 2.1.0: v2.1.0 `pom.xml`의 `spring-boot.version`이 4.2.0이다. `OPENAI_API_KEY` 없이 `@SpringBootTest` 컨텍스트 로딩이 통과했다.
- Spring AI 2.1.0 OpenAI 구성(ai-base, 2026-12-28, ⚠ 검증 전: 실제 OpenAI 호출): 로컬 가짜 HTTP 서버 테스트(`OpenAiCompatibleClientTest`)로 요청 형식(모델, 이미지, JSON schema), 구조화 변환, 시간 제한, 재전송 없음, 종료 사유 처리를 확인했다. 아래에 적은 라이브러리 기본 동작(재시도 3회, 60초, 환경변수 읽기, 빈 키로 기동)은 jar로 확인한 내용이며 따로 실행해 보지 않았다. `spring-ai-openai`는 OpenAI 공식 Java SDK(`com.openai:openai-java-core` 4.101.0)와 okhttp 4.12.0을 쓴다. `OpenAiChatOptions` 빌더로 baseUrl·apiKey·model·temperature·timeout·maxRetries·responseFormat을 지정한다. 라이브러리 기본 동작이 이 프로젝트 규칙과 다르므로 아래를 지킨다.
  - `maxRetries(0)`: 기본값은 재시도 3회다. 자동 재시도를 하지 않는다(API 계약의 AI 공통 절).
  - `timeout`: 기본값 60초 대신 설정값을 넣는다.
  - `apiKey`와 `baseUrl`은 항상 설정값으로 넣는다. null이면 SDK가 환경변수 `OPENAI_API_KEY`·`OPENAI_BASE_URL`을 직접 읽고, 빈 문자열이면 인증 없는 클라이언트를 만들어 기동이 실패하지 않는다. 그래서 키 검사는 우리 설정 클래스가 Bean을 만들기 전에 한다.
  - 구조화 결과: `BeanOutputConverter(결과 record 클래스)`의 JSON schema를 `ResponseFormat`(`JSON_SCHEMA`)으로 보내고, 응답 텍스트를 같은 converter로 바꾼다.
  - 이미지: `UserMessage`에 `Media`(MIME 형식 + 바이트)로 넣는다.
  - 종료 사유: 잘린 응답, 내용 필터, refusal에 라이브러리는 예외를 던지지 않는다. `ChatGenerationMetadata.getFinishReasonCategory()`를 우리가 검사한다([AI 호출](ai/01-ai-call.md) 규칙 11).
  - Ollama(2026-12-28 확인: Ollama 0.40.26, `qwen3.5:4b`, CPU): `baseUrl`은 `http://127.0.0.1:11434/v1`, `apiKey`는 자리표시 문자열 `ollama`, `reasoningEffort`는 `none`이다. 생각하기를 끄지 않으면 CPU에서 4분 안에 끝나지 않았다. `apiKey`와 `baseUrl`을 비우면 SDK가 환경변수의 실제 OpenAI 키와 주소를 읽으므로 항상 직접 넣는다. 응답의 오류 `code`는 null이다(Ollama 0.40.26, 없는 모델 404와 컨텍스트 초과 400에서 확인). `ollama` 설정의 `AiClient`를 수동으로 불러, 텍스트와 이미지는 결과 record로 바뀌고 컨텍스트 초과와 연결할 수 없는 주소는 `PROVIDER_ERROR`가 되며 사용량이 되돌아가는 것을 확인했다([PL 보고](../../docs/reports/pl/2026-12-28-ai-base.md) 9.1).
  - 2.1.1이 Maven Central에 나와 있으나 올리지 않았다. 올릴 때는 이 항목을 다시 확인한다.
- springdoc 3.2.1: 컨트롤러가 없는 상태에서 `/v3/api-docs`, `/swagger-ui/index.html`이 200이다. swagger-core가 요구하는 Jackson 3.2.3을 Boot BOM이 3.1.8로 맞춘다. 컨트롤러가 있는 상태(18개 API)에서 /v3/api-docs 200은 SecurityPathTest가 확인한다. 응답 코드·오류 스키마 등 생성 내용은 [Swagger 문서화](api/02-swagger.md) 규칙 8 확인 결과에 있다.
- QueryDSL: `querydsl-apt`에는 7.8.x 패치가 없어 7.8을 쓴다(런타임 7.8.2와 다르다). `QBaseTimeEntity` 생성과 `JPAQueryFactory` Bean 로딩만 확인했다. 첫 엔티티(auth)에서 Q클래스 생성과 쿼리 실행을 테스트로 확인하고, apt 패치가 나오면 버전을 맞춘다.
- Flyway: 위 두 모듈 구성에서 자동 설정이 동작한다. 마이그레이션이 0개면 WARN `No migrations found` 후 정상 기동한다. 둘 중 하나를 뺀 구성은 시험하지 않았다.
- Testcontainers: `testcontainers-postgresql` + `postgres:16-alpine`로 동작한다.
- Lombok 1.18.48: `compileOnly`와 `annotationProcessor`로 넣고, `annotationProcessor`는 querydsl-apt보다 앞에 둔다. be-lombok(커밋 1750e07, develop-ledger 병합 8299d2c)에서 Java 21 toolchain으로 `./gradlew compileJava compileTestJava --rerun-tasks` 종료 0(Q 클래스 8개 생성), `./gradlew build --rerun-tasks` 종료 0(446 tests, 실패 0·오류 0·스킵 0)을 확인했다. javap로 Entity에 `protected` 기본 생성자가 생기고 Bean 생성자 파라미터 순서가 직접 쓴 생성자와 같음을 확인했다. 확인하지 않은 것: `annotationProcessor` 순서를 바꾼 구성, 로컬 서버 실행(생성자 주입은 Spring context를 띄우는 통합 테스트로 확인).
- Apache POI 6.0.1, Commons CSV 1.14.1(2026-12-29, 사용자 승인. 앱 밖의 시험 코드로 확인): Java 21에서 1,000행 읽기, 5만 행의 1,001번째에서 중단(0.7초), 압축 폭탄과 외부 참조 거절, 수식의 저장된 값 읽기, CSV의 UTF-8(BOM)·CP949를 확인했다. OSV에 등록된 취약점은 두 버전 모두 없었다(전이 의존성은 버전별로 조회하지 않음). POI 6.0.1은 고를 때 나온 지 16일 된 버전이다. 문제가 있으면 5.5.1로 바꿀지 사용자에게 묻는다. 근거: [기술 확인](../../docs/reports/cto/2026-12-29-upload-tech-check.md) 5절.

## 2. 디렉터리 구조

```
cashnest-backend/
├─ docs/
└─ src/main/java/com/cashnest/
   ├─ global/            # 설정, 보안, 예외 처리, 공통 응답
   │  ├─ config/
   │  ├─ domain/         # 여러 도메인이 상속하는 엔티티 상위 클래스 (BaseTimeEntity)
   │  ├─ security/       # JWT 쿠키 필터, 인증 쿠키, CSRF, OAuth2 핸들러
   │  ├─ error/          # 오류 처리
   │  │  ├─ code/        # ExceptionCode(interface), SystemExceptionCode(enum)
   │  │  ├─ exception/   # BaseException, ApplicationException, AuthException
   │  │  └─ handler/     # GlobalExceptionHandler
   │  └─ response/       # SuccessResponse, FailResponse, PageResponse
   ├─ user/              # 사용자, 소셜 계정
   ├─ ledger/       # 거래, 정기 거래
   ├─ category/
   ├─ upload/            # 엑셀/CSV, 영수증
   ├─ budget/            # 예산, 저축 목표
   ├─ statistics/        # 통계 집계 (조회 전용)
   └─ ai/                # 리포트, 챗봇, AI 연동
      └─ client/         # 공통 interface(AiClient, AiRequest 등)
         ├─ openaicompat/  # OpenAI 형식 공통 호출 코드(api, local이 함께 씀)
         ├─ api/           # API 키 방식: OpenAI 설정, 키 검사
         ├─ local/         # 로컬 LLM 방식: Ollama 설정, 주소 검사, 생각하기 끄기
         └─ mock/          # 모의 구현
      (각 도메인: controller / service / repository / domain / dto / code)
```

- **도메인별 패키지** 구조. 레이어는 `controller → service → repository` 단방향 의존
- 도메인의 `code/`에는 예외 코드 enum(`LedgerExceptionCode` 등)만 둔다. 예외 클래스는 `global/error/exception/`의 것을 쓰고 도메인에 만들지 않는다([예외 구조](exception/01-hierarchy.md)). 예외: `ai` 패키지는 AI 클라이언트의 실패 종류를 실행기에 전하는 내부 예외 `AiCallException`을 둔다. 응답으로 나가지 않고 실행기가 `ApplicationException`(503)으로 바꾼다([AI 호출](ai/01-ai-call.md) 규칙 10).
- 도메인 사이 의존은 한 방향이다. `ledger`는 `category`를 참조한다(거래의 카테고리 FK·연관관계, 카테고리 조회). `category`는 `ledger`의 클래스(Entity, Repository, Service, enum)를 import하지 않는다. 두 도메인이 함께 쓰는 유형 enum은 `category` 쪽에 둔다. `category`가 거래를 다뤄야 하면 `category`가 interface를 선언하고 `ledger`가 구현한다. 예: 카테고리 삭제의 거래 처리는 `category/service/CategoryUsageHandler`(`long countLedgers(Long userId, Long categoryId)`, `long moveLedgers(Long userId, Long fromCategoryId, Category toCategory)`, `long deleteLedgers(Long userId, Long categoryId)`)를 `ledger/service/LedgerCategoryUsageHandler`가 `LedgerRepository`·`LedgerQueryRepository`로 구현한다([데이터 모델 §4 삭제](../../docs/project/04-data-model.md)). 구현체가 없으면 Bean 주입이 실패하므로 interface는 구현과 같은 topic에서 만든다. `upload`는 `ai`·`ledger`·`category`를 참조하고, 이 셋은 `upload`를 import하지 않는다. `upload`가 `ai`에서 쓰는 것은 실행기와 사용량 서비스, 공통 호출 타입(`ai.client`의 interface와 record), 모의 예시 interface, 기능 enum, 예외 코드뿐이다.
- `global`은 도메인 패키지를 import하지 않는다. DB 제약 위반을 도메인 오류 코드로 바꾸는 일(예: 카테고리 삭제의 `fk_ledgers_category` 위반 → 409 `CATEGORY_IN_USE`)은 그 요청을 처리하는 도메인 서비스가 한다. 서비스는 변경을 flush해 위반을 그 자리에서 받고, 제약 이름과 단계로 구별해 `ApplicationException`으로 바꾼다.

## 3. BE 구현 규약

| 항목 | 규약 |
|---|---|
| 오류 처리 | `@RestControllerAdvice`에서 일괄 처리, 도메인별 예외 코드 enum ([구조](exception/01-hierarchy.md) · [코드](exception/02-exception-code.md) · [처리](exception/03-handling.md)) |
| 엔티티 | 생성/수정 시각 공통 상속(`global/domain/BaseTimeEntity`), 연관관계 기본 `LAZY` |
| 의존성 주입 | 생성자 주입. 의존 필드는 `private final` + 클래스에 `@RequiredArgsConstructor`. 필드 주입(`@Autowired`) 금지 ([생성자 주입](injection/01-constructor.md)) |
| JSON | Jackson 3. `ObjectMapper` 등은 `tools.jackson.*`를 import한다. 어노테이션(`@JsonFormat` 등)은 `com.fasterxml.jackson.annotation` 그대로다. `com.fasterxml.jackson.databind`·`com.fasterxml.jackson.core`는 import하지 않는다(Jackson 2가 classpath에 함께 있어 자동 import가 잘못 고를 수 있다) |
| 설정 분리 | `application.yml`(모든 프로파일 공통), `application-local.yml`(로컬 개발: `127.0.0.1` 바인딩, `.env` import), `application-prod.yml`(배포용: DB 접속 정보는 실행 환경의 환경변수로만 받고 기본값·`.env` import 없음, springdoc API 문서·Swagger UI 끔). dev 프로파일은 두지 않는다. 프로파일은 yml에 고정하지 않고 실행할 때 지정한다(`--spring.profiles.active=local` 등). 비밀값은 커밋하지 않는다. AI 설정은 `cashnest.ai.*`다. `cashnest.ai.provider`는 `application.yml`에 `mock`, `application-prod.yml`에 `openai`로 두고 `application-local.yml`에는 넣지 않는다. 테스트 작업(`build.gradle.kts`의 `tasks.withType<Test>`)은 `systemProperty("cashnest.ai.provider", "mock")`으로 고정해 개발자 셸의 환경변수가 테스트를 바꾸지 않게 한다. OpenAI·Ollama 구현 테스트는 `@SpringBootTest(properties = ...)` 등 테스트 설정으로만 `openai`나 `ollama`를 준다. |
| AI 호출 | `ai` 패키지 서비스 계층에 한정. 설정은 아래 키를 `@ConfigurationProperties`(record)로 받는다. 값이 비었거나 형식이 틀리면 기동이 실패한다(`provider`는 enum `mock`·`openai`·`ollama` 외 값 거부, `ollama`를 고르면 `ollama.base-url`이 이 컴퓨터의 주소가 아닐 때 거부, 한도는 기능마다 0 이상 필수) |
| API 문서·주석 | controller에 `@Tag`·`@Operation`·`@ApiResponses`, 공통 오류(401·403·500)는 `global/config/OpenApiConfig`, 실패 스키마는 `FailResponse` ([Swagger 문서화](api/02-swagger.md)). Javadoc은 service public 메서드 필수, controller에는 쓰지 않음 ([Javadoc](comment/01-javadoc.md)) |
| 주석·문서화 문자열 | 한글. Javadoc과 Swagger 어노테이션 설명(summary·description 등) 포함. 영어는 식별자·기술 용어에만 ([기준](../../.claude/docs/ai-process/05-code-language.md)) |

```yaml
# application.yml (공통)
spring:
  servlet:
    multipart:
      max-file-size: 10MB
      max-request-size: 12MB
      file-size-threshold: 12MB   # 요청 최대 크기와 같게: 임시 파일을 만들지 않는다
server:
  tomcat:
    max-swallow-size: 20MB        # 거절한 큰 요청의 본문을 마저 읽어, 연결이 끊기지 않고 413 응답이 가게 한다
cashnest:
  upload:
    concurrency: 1                # 동시에 처리할 업로드 수
    queue-capacity: 10            # 순서를 기다릴 수 있는 업로드 수
    xlsx-read-concurrency: 1      # 엑셀을 동시에 읽는 수. 올리면 메모리가 더 필요하다
  ai:
    provider: mock            # mock | openai | ollama. prod는 application-prod.yml에서 openai
    openai:
      api-key: ${OPENAI_API_KEY:}   # 비어 있어도 mock은 기동. openai면 기동 실패
      base-url: https://api.openai.com/v1
      text-model: gpt-4o-mini
      vision-model: gpt-4o-mini
      temperature: 0.2
      timeout: 30s
    ollama:                   # 로컬 LLM. 키 없음, 이 컴퓨터의 주소만 허용
      base-url: http://127.0.0.1:11434/v1
      text-model: qwen3.5:4b
      vision-model: qwen3.5:4b
      temperature: 0.2
      timeout: 5m
    limits:                   # 기능별 기간 한도(요구사항 §8 #5). 기능을 더하면 한 줄 추가
      upload-scan: 20
      report: 5
      chat: 30
```
- `timeout`은 AI 호출 1회 기준이다. 한 요청에서 여러 번 부르는 기능(upload의 추출 + 중복 의심)은 FE 요청 경로(Next.js rewrites)의 시간 제한과 함께 그 topic에서 확인한다. FE 요청 경로의 시간 제한은 BE가 그 요청에 쓸 수 있는 최대 시간보다 길어야 한다. 짧으면 화면에는 실패로 보이는데 BE는 결과를 완성해 1회로 센다. AI를 쓰는 각 기능 topic의 필수 확인 항목이다. 로컬 LLM은 한 번에 최대 5분이라 특히 확인이 필요하다. Ollama는 요청을 하나씩 처리하므로(실측 환경) 동시에 보낸 요청은 기다리는 시간도 시간 제한에 들어간다. 업로드는 접수만 하고 뒤에서 처리하므로 FE 요청 경로의 시간 제한과 관계없다. 접수 요청 안의 파일 읽기(엑셀은 차례를 기다리는 최대 10초 포함)와 사진 줄이기, 1,000건 저장만 30초 안에 끝나면 된다.

API 형식(경로, 응답, 페이징, 금액, 날짜)은 루트 아키텍처의 공통 규약을 따른다.
주제별 상세 규칙: [Repository](persistence/01-repository.md) · [Entity](persistence/02-entity.md) · [DTO record](dto/01-record.md) · [객체 변환](dto/02-conversion.md) · [입력 검증](dto/03-validation.md) · [응답 형식](api/01-response.md) · [쿠키 인증](security/01-cookie-auth.md) · [Swagger 문서화](api/02-swagger.md) · [Javadoc](comment/01-javadoc.md) · [생성자 주입](injection/01-constructor.md) · [AI 호출](ai/01-ai-call.md) · [업로드 처리](upload/01-upload-processing.md)

## 4. 로컬 실행

```
docker compose up -d postgres                              # cashnest-backend에서 DB만 실행 (127.0.0.1:5433)
./gradlew bootRun --args='--spring.profiles.active=local'  # cashnest-backend에서 실행. 127.0.0.1:8080
```

- `local` 프로파일(`application-local.yml`): `server.address: 127.0.0.1`, `cashnest-backend/.env` import(`optional:file:.env[.properties]`, 실행 폴더 기준). compose도 같은 `.env`를 쓴다. 값은 [루트 아키텍처 §8](../../docs/project/02-architecture.md)을 따른다.
- `local` 프로파일에서만 테스트 계정이 생성된다([루트 아키텍처 §8](../../docs/project/02-architecture.md)).
- compose 프로젝트 이름은 `cashnest`로 고정한다(`docker-compose.yml`의 `name: cashnest`). 로컬 DB 데이터가 든 볼륨 이름 `cashnest_postgres-data`가 이 이름으로 정해지므로 바꾸지 않는다.
- `prod` 확인 결과(be-db-config, 2026-12-01): DB 환경변수가 없으면 기동하지 않는다(`'url' must start with "jdbc"`). 환경변수를 주면 기동하고 `/v3/api-docs`, `/swagger-ui/index.html`이 404다. 프로파일을 지정하지 않으면 `Failed to configure a DataSource`로 기동하지 않는다. `SPRING_PROFILES_ACTIVE` 환경변수로 프로파일을 지정하는 방법, IDE 실행, 실제 서버 배포는 확인하지 않았다.
