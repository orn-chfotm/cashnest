# be-swagger 리뷰 (Reviewer)

- task: be-swagger / design: none
- 대상: `develop-be-swagger` HEAD 239b037, 기준 288f447. `git diff 288f447 239b037 -- cashnest-backend/src` (54파일, +780 −58)
- 커밋: 1bc02c5(test red) → e29f2cd(PA1) / 66d1fa1(PA2) / a2667a1(PA3 주석 한글화), 병합 8e88f1b·36f8ff4·239b037
- 기준: `cashnest-backend/docs/api/02-swagger.md`, `cashnest-backend/docs/comment/01-javadoc.md`, `docs/ai-process/05-code-language.md`(모두 239b037 시점), `docs/project/03-api-contract.md` §1~§6
- 실행: 하지 않음. PL이 메인 작업 폴더에서 `./gradlew build` 실행 중이라 겹치지 않게 코드와 기존 증거로 검토했다(작업 흐름 9절 증거 재사용). 재사용한 증거: PA1 1bc02c5 red(9개 중 7개 실패, 종료 1) → e29f2cd build 종료 0, PA2 66d1fa1 build 종료 0, PA3 a2667a1 build 종료 0, PL 로컬 실행(8e88f1b) `/v3/api-docs` 200·operation 18·태그 6·cookieAuth(`docs/reports/pl/2026-12-22-be-swagger.md` 3절). 239b037의 src 변경은 a2667a1의 주석 20줄뿐이라 8e88f1b 실행 결과를 그대로 쓸 수 있다.
- 보고서 위치: 지시서는 `docs/reports/reviewer/`였으나 Reviewer 규칙과 hook이 허용하는 `docs/reports/review/`에 두었다.

## 판정

필수 지적 없음. 권장 5건. 정확성·보안·컨벤션 모두 pass.

## 1. 문서 정확성

### 18개 API의 @ApiResponses와 계약 대조

| API | 메서드에 선언한 응답 | 계약 | 결과 |
|---|---|---|---|
| GET /api/auth/csrf | 204 | 204 | 일치 |
| POST /api/auth/signup | 201, 400 INVALID_INPUT, 409 USER_EMAIL_DUPLICATED | 400, 409, 403 | 일치(403 공통) |
| POST /api/auth/login | 204, 400 INVALID_INPUT, 401 AUTH_INVALID_CREDENTIALS | 400, 401, 403 | 일치 |
| POST /api/auth/refresh | 204, 401 AUTH_REFRESH_INVALID | 401, 403 | 일치 |
| POST /api/auth/logout | 204 | 403 | 일치 |
| GET /api/users/me | 200 | 401 | 일치(401 공통) |
| GET /api/categories | 200, 400 INVALID_INPUT | 오류 목록 없음(§1 쿼리 enum 오류 규칙의 예시가 이 API) | 권장 R4 참고 |
| POST /api/categories | 201, 400 INVALID_INPUT | 400, 401, 403 | 일치 |
| PUT /api/categories/{id} | 200, 400, 404 CATEGORY_NOT_FOUND | 400, 404, 401, 403 | 일치 |
| DELETE /api/categories/{id} | 204, 400 INVALID_INPUT·CATEGORY_MOVE_TARGET_INVALID, 404 CATEGORY_NOT_FOUND·CATEGORY_MOVE_TARGET_NOT_FOUND, 409 CATEGORY_LAST_IN_TYPE·CATEGORY_IN_USE | 같음 + 401, 403 | 일치 |
| GET /api/categories/{id}/ledger-count | 200, 404 CATEGORY_NOT_FOUND | 404, 401 | 일치 |
| POST /api/ledgers | 201, 400 INVALID_INPUT·LEDGER_CATEGORY_TYPE_MISMATCH, 404 CATEGORY_NOT_FOUND | 400, 404, 401, 403 | 일치 |
| GET /api/ledgers | 200, 400 INVALID_INPUT(기간·정렬 포함) | 400(dateRangeValid, 정렬) | 일치 |
| GET /api/ledgers/{id} | 200, 404 LEDGER_NOT_FOUND | 404, 401 | 일치 |
| PUT /api/ledgers/{id} | 200, 400(2코드), 404 LEDGER_NOT_FOUND·CATEGORY_NOT_FOUND | 같음 | 일치 |
| DELETE /api/ledgers/{id} | 204, 404 LEDGER_NOT_FOUND | 404, 401, 403 | 일치 |
| GET /api/tags | 200, 400 INVALID_INPUT | 400, 401 | 일치 |
| GET /api/statistics/daily-summary | 200, 400 INVALID_INPUT | 400, 401 | 일치 |

- 공통 401·403·500을 메서드에 선언한 곳 없음. login·refresh의 401은 도메인 코드라 메서드 선언이 맞고 `putIfAbsent`로 유지된다.
- 오류 응답은 모두 `FailResponse` 스키마, `method =` 사용 없음, 같은 상태 코드 중복 없음(같은 상태의 여러 코드는 한 설명에 합침).
- 프레임워크 `BAD_REQUEST`(본문 enum·JSON 오류)는 규칙 1대로 메서드에 쓰지 않았다.

### DTO @Schema와 실제 동작
코드와 대조해 맞는 것: 이메일 trim·소문자(Signup/Login), 카테고리 이름 trim·색상 strip·대문자, 메모·결제수단 공백→null, 태그 NFC·strip·대소문자 중복 제거, 검색 size 기본 20·최대 100 보정, keyword strip·빈 값 null·`%`/`_` 글자 그대로(`LikePattern`), 다른 회원 categoryId·tagId면 0건, 태그 추천 정렬과 같은 이름 우선(`TagQueryRepositoryImpl`), 카테고리 정렬 type→sort_order→id(EXPENSE 먼저), 일별 요약 거래 없는 날 제외.
검증 제약 반복은 `DailySummaryQuery` 1건(R2).

### service javadoc @throws
`UserService.register/getMe`, `AuthService.login`, `CategoryService.update/delete/ledgerCount`, `LedgerService.create/get/update/delete`의 예외 클래스·코드·조건이 코드와 일치한다(처리 중 삭제 시 FK 위반 → `CATEGORY_NOT_FOUND`/`CATEGORY_MOVE_TARGET_NOT_FOUND`/`CATEGORY_IN_USE` 포함). `CategoryQueryRepository.findAllOrdered` javadoc은 기존 영어 설명(sort_order, id)보다 실제 쿼리(type 포함)에 맞게 고쳐졌다.

## 2. 동작 불변

- 어노테이션·주석·import 외 변경은 record 선언의 줄바꿈뿐이며 component 순서는 그대로다(`@QueryProjection` 생성자 `TagSuggestionResponse`, `DailyItem` 영향 없음).
- `@Parameter(hidden = true) CsrfToken`: 문서용 어노테이션이라 `CsrfTokenArgumentResolver`의 타입 기반 해석에 영향 없다.
- `@Schema(hidden = true) isLedgerDateInRange`: Bean Validation은 `@AssertTrue`만 보므로 검증 동작 그대로다.
- `@ParameterObject`: springdoc 문서 생성에만 쓰이고 `@ModelAttribute` 바인딩·`@Valid`는 그대로다.
- `OpenApiConfig`는 `com.cashnest.global.response.FailResponse`만 import하고 도메인 패키지를 import하지 않는다. `SecurityConfig`는 이번 범위에서 바뀌지 않았고 CSRF 제외 경로가 없어 비GET 전부에 403을 붙이는 것이 실제와 맞다.
- 보안: 비밀값·userId 노출 없음. `userId`는 문서에 나오지 않는다(테스트 단언). `prod`는 문서를 끈다(기존 설정).

## 3. 언어 규칙

- `@Tag`·`@Operation`·`@ApiResponse`·`@Parameter`·`@Schema` 설명은 한글이고 영어는 기술 용어(refresh token, CSRF, HttpOnly)·식별자·코드 값만 섞였다. `@Operation` description은 모두 '~한다.'로 끝난다.
- javadoc·줄 주석 한글화(PA3 포함)는 사용자 결정 범위이며 지적 대상 아님.
- 표기 불일치 1건(R3).

## 4. 테스트(OpenApiDocsTest)

규칙 8 표 9항목이 각각 테스트 메서드에 대응하고, 1bc02c5→e29f2cd는 단언 추가만 있다(삭제·완화 없음). 다만 `SUPPRESS_EXCEPTIONS` 때문에 경로가 없을 때 통과하는 단언이 있다(R1).
구현 커밋에 테스트 단언 추가가 함께 들어간 절차 이탈은 PL이 이미 기록했다.

## 지적

### 필수
없음.

### 권장
| # | 파일:줄 | 문제 | 수정점 |
|---|---|---|---|
| R1 | `cashnest-backend/src/test/java/com/cashnest/global/config/OpenApiDocsTest.java:66`, `:73` | `SUPPRESS_EXCEPTIONS`라서 `DELETE /api/ledgers/{id}`의 204 응답 자체가 없거나 `/api/auth/csrf` 경로가 없어도 `isNull()`·`doesNotContain`이 통과한다(빈 단언) | `assertThat(responseCodes("/api/ledgers/{id}", "delete")).contains("204")`, `assertThat(responseCodes("/api/auth/csrf", "get")).contains("204")`를 함께 단언한다 |
| R2 | `cashnest-backend/src/main/java/com/cashnest/statistics/dto/DailySummaryQuery.java:8` | 설명의 '2000-01~2099-12'는 `@Pattern`(문서의 `pattern`으로 생성됨)이 정하는 범위를 반복한다(swagger 규칙 7, 규칙 9 예는 `"조회할 월(yyyy-MM). 없으면 이번 달"`) | 범위를 빼고 `"조회할 월(yyyy-MM). 없으면 이번 달"`로 쓴다. 범위 안내는 컨트롤러 400 설명에 이미 있다 |
| R3 | `cashnest-backend/src/main/java/com/cashnest/category/controller/CategoryController.java:51`, `:63`, `:76` | `details`를 백틱 없이 쓰고 쿼리 오류도 '필드별 이유'로 써서 거래·태그 API(`` `details`에 파라미터별 이유 ``)와 표기가 다르다 | `` (`details`에 필드별 이유) ``로 맞추고, 51줄(쿼리)은 `` (`details`에 파라미터별 이유) ``로 쓴다 |
| R4 | `docs/project/03-api-contract.md` §3 `GET /api/categories` (코드: `CategoryController.java:51`) | 계약에 이 API의 '오류:' 목록이 없다. 코드는 §1 규칙(쿼리 enum 오류 400)으로 400을 선언했다. 내용은 맞지만 swagger 규칙 2는 계약 목록과 같게 쓰고 다르면 보고하라고 한다 | 코드는 그대로 두고 PL이 CTO에게 계약 보완(`오류: 400 INVALID_INPUT, 401`)을 요청한다 |
| R5 | `cashnest-backend/src/main/java/com/cashnest/ledger/dto/LedgerSearchCondition.java:48`, `cashnest-backend/src/main/java/com/cashnest/ledger/dto/LedgerRequest.java:51-52` | (1) sort 설명이 '방향은 asc 또는 desc'라고만 써서 방향을 빼면 asc인 실제 동작(`parseSort`)이 드러나지 않는다. (2) `List<String> tags`의 `example = "[\"점심\", \"회사\"]"`가 배열 예시로 생성되는지 확인한 증거가 없다(문자열 예시로 나오면 Swagger UI 실행 기본값이 400 `BAD_REQUEST`가 된다). 실행 금지 조건이라 재현하지 않았다 | (1) '방향을 빼면 asc다'를 덧붙인다. (2) 다음 실행 때 `/v3/api-docs`의 `LedgerRequest.properties.tags.example`이 JSON 배열인지 확인하고, 문자열이면 `@ArraySchema(arraySchema = @Schema(description = ...), schema = @Schema(example = "점심"))` 등으로 바꾼다 |

## 범위 밖 관찰(지적 아님)
- `LedgerRequest` 태그 원소 `@Pattern`이 `*`(계약은 `+`), amount가 `@Min(1)`(계약은 `@Positive`): 이번 diff 이전부터 있던 차이이며 `@NotBlank`·같은 의미라 동작 차이는 없다.
- `DefaultCategoryCopyListener.on`(service 패키지 public 메서드)과 `TagQueryRepository.findSuggestions`(영어 javadoc)는 이번에 고치지 않은 파일이라 javadoc 규칙 적용 대상에서 빠졌다. 후속 작업에서 다룰지 PL이 정한다.
