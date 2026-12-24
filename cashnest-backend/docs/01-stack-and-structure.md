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
| AI 연동 | Spring AI (OpenAI) | 1차는 의존성만: `spring-ai-bom` + `org.springframework.ai:spring-ai-openai`(starter 아님). 설정·Bean·AI 코드를 만들지 않고 `OPENAI_API_KEY` 없이 기동한다 | 1차(의존성만) |
| 엑셀/CSV 파싱 | Apache POI, Commons CSV | | 후순위 (UPL 착수 때) |
| API 문서 | springdoc-openapi (Swagger UI) | | 1차 |
| 코드 생성 | Lombok | `@RequiredArgsConstructor`(Spring Bean 생성자 주입), `@NoArgsConstructor`(Entity의 `protected` 기본 생성자)만 쓴다([생성자 주입](injection/01-constructor.md)) | 1차 |
| 테스트 | JUnit 5, Mockito, AssertJ(spring-boot-starter-test), spring-security-test, Testcontainers(PostgreSQL) | | 1차 |

- Lombok은 `@RequiredArgsConstructor`(Spring Bean의 생성자 주입)와 `@NoArgsConstructor`(Entity의 기본 생성자, `access = AccessLevel.PROTECTED`)만 쓴다. `@Getter`·`@Setter`·`@Data`·`@Builder`·`@AllArgsConstructor`·`@EqualsAndHashCode`·`@ToString`·`@Slf4j` 등 다른 어노테이션은 쓰지 않는다. DTO record·예외·테스트 코드에는 Lombok을 쓰지 않는다([생성자 주입](injection/01-constructor.md)).
- 버전은 project-setup(2026-12-01)에서 골랐다. 정확한 버전과 확인 결과는 아래 "고른 버전"에 있다. 버전을 올릴 때는 같은 항목을 다시 확인하고 이 절을 갱신하는 제안을 올린다.
- Spring AI 기동 확인: `OPENAI_API_KEY` 없이 `@SpringBootTest` 컨텍스트 로딩 테스트가 통과해야 한다.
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

- Boot 4.2.0 BOM이 관리하는 버전(직접 지정하지 않음): Spring Framework 7.1.0, Hibernate 7.4.15.Final, Flyway 12.11.0, PostgreSQL JDBC 42.7.14, Testcontainers 2.0.5, Jackson 3.1.8, Lombok 1.18.48.
- Web 스타터는 Boot 4의 이름 `spring-boot-starter-webmvc`를 쓴다.
- Java: Gradle을 실행하는 JDK가 17이어도 toolchain이 JDK 21(`~/.jdks/corretto-21.0.10`)을 찾아 컴파일·테스트한다.

확인 결과:
- Spring AI 2.1.0: v2.1.0 `pom.xml`의 `spring-boot.version`이 4.2.0이다. `OPENAI_API_KEY` 없이 `@SpringBootTest` 컨텍스트 로딩이 통과했다.
- springdoc 3.2.1: 컨트롤러가 없는 상태에서 `/v3/api-docs`, `/swagger-ui/index.html`이 200이다. swagger-core가 요구하는 Jackson 3.2.3을 Boot BOM이 3.1.8로 맞춘다. 컨트롤러가 있는 상태(18개 API)에서 /v3/api-docs 200은 SecurityPathTest가 확인한다. 응답 코드·오류 스키마 등 생성 내용은 [Swagger 문서화](api/02-swagger.md) 규칙 8 확인 결과에 있다.
- QueryDSL: `querydsl-apt`에는 7.8.x 패치가 없어 7.8을 쓴다(런타임 7.8.2와 다르다). `QBaseTimeEntity` 생성과 `JPAQueryFactory` Bean 로딩만 확인했다. 첫 엔티티(auth)에서 Q클래스 생성과 쿼리 실행을 테스트로 확인하고, apt 패치가 나오면 버전을 맞춘다.
- Flyway: 위 두 모듈 구성에서 자동 설정이 동작한다. 마이그레이션이 0개면 WARN `No migrations found` 후 정상 기동한다. 둘 중 하나를 뺀 구성은 시험하지 않았다.
- Testcontainers: `testcontainers-postgresql` + `postgres:16-alpine`로 동작한다.
- Lombok 1.18.48: `compileOnly`와 `annotationProcessor`로 넣고, `annotationProcessor`는 querydsl-apt보다 앞에 둔다. be-lombok(커밋 1750e07, develop-ledger 병합 8299d2c)에서 Java 21 toolchain으로 `./gradlew compileJava compileTestJava --rerun-tasks` 종료 0(Q 클래스 8개 생성), `./gradlew build --rerun-tasks` 종료 0(446 tests, 실패 0·오류 0·스킵 0)을 확인했다. javap로 Entity에 `protected` 기본 생성자가 생기고 Bean 생성자 파라미터 순서가 직접 쓴 생성자와 같음을 확인했다. 확인하지 않은 것: `annotationProcessor` 순서를 바꾼 구성, 로컬 서버 실행(생성자 주입은 Spring context를 띄우는 통합 테스트로 확인).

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
   └─ ai/                # 리포트, 챗봇, OpenAI 연동
      (각 도메인: controller / service / repository / domain / dto / code)
```

- **도메인별 패키지** 구조. 레이어는 `controller → service → repository` 단방향 의존
- 도메인의 `code/`에는 예외 코드 enum(`LedgerExceptionCode` 등)만 둔다. 예외 클래스는 `global/error/exception/`의 것을 쓰고 도메인에 만들지 않는다([예외 구조](exception/01-hierarchy.md)).
- 도메인 사이 의존은 한 방향이다. `ledger`는 `category`를 참조한다(거래의 카테고리 FK·연관관계, 카테고리 조회). `category`는 `ledger`의 클래스(Entity, Repository, Service, enum)를 import하지 않는다. 두 도메인이 함께 쓰는 유형 enum은 `category` 쪽에 둔다. `category`가 거래를 다뤄야 하면 `category`가 interface를 선언하고 `ledger`가 구현한다. 예: 카테고리 삭제의 거래 처리는 `category/service/CategoryUsageHandler`(`long countLedgers(Long userId, Long categoryId)`, `long moveLedgers(Long userId, Long fromCategoryId, Category toCategory)`, `long deleteLedgers(Long userId, Long categoryId)`)를 `ledger/service/LedgerCategoryUsageHandler`가 `LedgerRepository`·`LedgerQueryRepository`로 구현한다([데이터 모델 §4 삭제](../../docs/project/04-data-model.md)). 구현체가 없으면 Bean 주입이 실패하므로 interface는 구현과 같은 topic에서 만든다.
- `global`은 도메인 패키지를 import하지 않는다. DB 제약 위반을 도메인 오류 코드로 바꾸는 일(예: 카테고리 삭제의 `fk_ledgers_category` 위반 → 409 `CATEGORY_IN_USE`)은 그 요청을 처리하는 도메인 서비스가 한다. 서비스는 변경을 flush해 위반을 그 자리에서 받고, 제약 이름과 단계로 구별해 `ApplicationException`으로 바꾼다.

## 3. BE 구현 규약

| 항목 | 규약 |
|---|---|
| 오류 처리 | `@RestControllerAdvice`에서 일괄 처리, 도메인별 예외 코드 enum ([구조](exception/01-hierarchy.md) · [코드](exception/02-exception-code.md) · [처리](exception/03-handling.md)) |
| 엔티티 | 생성/수정 시각 공통 상속(`global/domain/BaseTimeEntity`), 연관관계 기본 `LAZY` |
| 의존성 주입 | 생성자 주입. 의존 필드는 `private final` + 클래스에 `@RequiredArgsConstructor`. 필드 주입(`@Autowired`) 금지 ([생성자 주입](injection/01-constructor.md)) |
| JSON | Jackson 3. `ObjectMapper` 등은 `tools.jackson.*`를 import한다. 어노테이션(`@JsonFormat` 등)은 `com.fasterxml.jackson.annotation` 그대로다. `com.fasterxml.jackson.databind`·`com.fasterxml.jackson.core`는 import하지 않는다(Jackson 2가 classpath에 함께 있어 자동 import가 잘못 고를 수 있다) |
| 설정 분리 | `application.yml`(모든 프로파일 공통), `application-local.yml`(로컬 개발: `127.0.0.1` 바인딩, `.env` import), `application-prod.yml`(배포용: DB 접속 정보는 실행 환경의 환경변수로만 받고 기본값·`.env` import 없음, springdoc API 문서·Swagger UI 끔). dev 프로파일은 두지 않는다. 프로파일은 yml에 고정하지 않고 실행할 때 지정한다(`--spring.profiles.active=local` 등). 비밀값은 커밋하지 않는다 |
| AI 호출 | `ai` 패키지 서비스 계층에 한정, 모델명·온도는 `application.yml` 설정값 |
| API 문서·주석 | controller에 `@Tag`·`@Operation`·`@ApiResponses`, 공통 오류(401·403·500)는 `global/config/OpenApiConfig`, 실패 스키마는 `FailResponse` ([Swagger 문서화](api/02-swagger.md)). Javadoc은 service public 메서드 필수, controller에는 쓰지 않음 ([Javadoc](comment/01-javadoc.md)) |
| 주석·문서화 문자열 | 한글. Javadoc과 Swagger 어노테이션 설명(summary·description 등) 포함. 영어는 식별자·기술 용어에만 ([기준](../../.claude/docs/ai-process/05-code-language.md)) |

API 형식(경로, 응답, 페이징, 금액, 날짜)은 루트 아키텍처의 공통 규약을 따른다.
주제별 상세 규칙: [Repository](persistence/01-repository.md) · [Entity](persistence/02-entity.md) · [DTO record](dto/01-record.md) · [객체 변환](dto/02-conversion.md) · [입력 검증](dto/03-validation.md) · [응답 형식](api/01-response.md) · [쿠키 인증](security/01-cookie-auth.md) · [Swagger 문서화](api/02-swagger.md) · [Javadoc](comment/01-javadoc.md) · [생성자 주입](injection/01-constructor.md)

## 4. 로컬 실행

```
docker compose up -d postgres                              # cashnest-backend에서 DB만 실행 (127.0.0.1:5433)
./gradlew bootRun --args='--spring.profiles.active=local'  # cashnest-backend에서 실행. 127.0.0.1:8080
```

- `local` 프로파일(`application-local.yml`): `server.address: 127.0.0.1`, `cashnest-backend/.env` import(`optional:file:.env[.properties]`, 실행 폴더 기준). compose도 같은 `.env`를 쓴다. 값은 [루트 아키텍처 §8](../../docs/project/02-architecture.md)을 따른다.
- `local` 프로파일에서만 테스트 계정이 생성된다([루트 아키텍처 §8](../../docs/project/02-architecture.md)).
- compose 프로젝트 이름은 `cashnest`로 고정한다(`docker-compose.yml`의 `name: cashnest`). 로컬 DB 데이터가 든 볼륨 이름 `cashnest_postgres-data`가 이 이름으로 정해지므로 바꾸지 않는다.
- `prod` 확인 결과(be-db-config, 2026-12-01): DB 환경변수가 없으면 기동하지 않는다(`'url' must start with "jdbc"`). 환경변수를 주면 기동하고 `/v3/api-docs`, `/swagger-ui/index.html`이 404다. 프로파일을 지정하지 않으면 `Failed to configure a DataSource`로 기동하지 않는다. `SPRING_PROFILES_ACTIVE` 환경변수로 프로파일을 지정하는 방법, IDE 실행, 실제 서버 배포는 확인하지 않았다.
