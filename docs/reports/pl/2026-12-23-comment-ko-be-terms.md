# PL 통합 보고: comment-ko-be-terms (BE 주석 용어 통일)

- task: comment-ko-be-terms, design: none, test-first: none 주석만 바꾸며 동작 변경이 없다
- 통합 브랜치: `develop-comment-ko-be-terms` (분기점 `develop-ledger` adbec69), 커밋 8c02856
- 기준(사용자 결정): (1) '회원'은 모두 '사용자'로, (2) handler·entity·service 같은 코드 베이스 용어는 한글 음역 대신 영문으로

## 1. 범위 조사 (adbec69 기준, `cashnest-backend/src/main`, `src/test`)

| 용어 | 주석 안 건수 | 처리 |
|---|---|---|
| 회원 (회원가입·회원 가입 포함) | 37파일 대부분 | 사용자로 바꿈. 조사를 맞춤(이→가, 을→를, 과→와). '회원가입'·'회원 가입'은 '가입'으로 바꿈(아래 Q1) |
| 핸들러 | 2 | handler (GlobalExceptionHandler 35행, CategoryDeleteApiTest 169행) |
| 엔티티 | 1 | entity (LedgerStructureTest 22행) |
| 서비스 | 9 (테스트 5파일) | 모두 코드 계층 service를 뜻하므로 service로 바꿈. 제품 서비스 의미의 '서비스'는 주석에 없었다 |
| 컨트롤러·리포지토리·레포지토리·DTO 한글 표기 | 0 | 대상 없음. 기존 주석은 이미 controller·repository를 영문으로 쓴다 |
| 도메인 | 2 | 바꾸지 않음(아래 Q2) |

추가 2건:
- `CategoryApiTestSupport.java` 143행: "테스트가 마지막 하나 경우에 닿게 한다" → "해당 유형의 행 중 sort_order가 가장 낮은 {@code keep}개만 남겨, 테스트가 마지막 하나가 남은 경우를 다룰 수 있게 한다."
- `CategoryDeleteApiTest.java` 83행: 원문(98e9539^) "even after the income is gone"에 맞게 "수입이 모두 없어져도" → "수입이 없어진 뒤에도"

## 2. 바꾸지 않은 것 (규칙 4 제외 대상: 문자열 리터럴)

'회원'이 남은 Swagger 문자열(API 문서에 노출됨). 이번 범위가 주석만이라 바꾸지 않았다.
- `CategoryController.java` 46, 58, 77, 97, 98, 113, 117행 (`@Operation`·`@ApiResponse` description)
- `LedgerController.java` 43, 51, 61, 76, 80, 97, 98, 108, 112행
- `LedgerSearchCondition.java` 30, 33행 (`@Schema`)
- `AuthController.java` 35행 `@Tag` description "회원가입, ...", 57행 summary "회원가입"·description "회원을 만든다"
- `UserController.java` 16행 `@Tag(name = "회원", ...)`(Swagger 그룹 이름), 24행 description
- 테스트 데이터 문자열 `CategoryCreateApiTest.java` 91행 `"다른회원"`(카테고리 이름 fixture)
- 사용자에게 보이는 예외·검증 `message`에는 '회원'이 없다.

## 3. 검증 (PL 직접 실행, 메인 작업 폴더, 커밋 8c02856)

| 항목 | 명령 | 종료 코드 | 결과 |
|---|---|---|---|
| 주석 외 코드 변경 | `node verify-be.cjs <repo> adbec69 HEAD` (scratchpad 재사용) | 0 | files=37 codeChanged=0 nonJavaYml=0 |
| 빌드·테스트 | `cd cashnest-backend; ./gradlew build --rerun-tasks` | 0 | BUILD SUCCESSFUL in 6m 11s, 446 tests, 실패 0, 오류 0, 건너뜀 0 |
| 보호 경로 | `git diff --name-only adbec69 HEAD` | 0 | `cashnest-backend/src/**/*.java` 37개만. 문서·`.claude/` 변경 없음 |

치환은 주석 범위 토크나이저(javacomments.cjs의 scan)로 주석 안에서만 했다. 문자열·텍스트 블록은 대상에서 빠진다.

## 4. 작업 분리·Reviewer

- PA 없이 PL이 직접 했다. 기계적 용어 치환 37파일과 문장 2곳이며 승인 범위 안이다.
- Reviewer 생략: 변경이 주석 용어 치환뿐이고 주석 외 코드 변경 0을 스크립트로 확인했다. 필수 리뷰 대상(인증·보안, 소유권, 마이그레이션, `.claude/`)의 코드 변경이 없다. 전체 diff는 PL이 줄 단위로 읽어 조사 맞춤을 확인했다.

## 5. 시간·재호출

- 빌드·테스트 6m 11s(Gradle 출력). 그 밖의 구간은 미측정. 재호출 없음.

## 6. 사용자 확인·결정 필요

- Q1. '회원가입'은 '사용자 가입'이 아니라 '가입'으로 바꿨다. 주변 주석이 이미 "가입 때"를 쓰기 때문이다. '사용자 가입'으로 통일할까요?
- Q2. `CategoryUsageHandler.java` 5행 "카테고리를 쓰는 도메인"은 ledger 같은 도메인 패키지를 뜻해 코드 용어로 볼 수도, 일반어로 볼 수도 있어 그대로 두었다. `domain`으로 바꿀까요? (`SignupRequestTest.java` 43행 "도메인 label"은 이메일 도메인이라 대상이 아니라고 판단했다.)
- Q3. 필터(Security 필터 체인 등 7건), 트랜잭션, 메서드, 인터페이스, 패키지, 빌더 같은 기술 용어는 기존 주석에서 한글로 굳어 있고 handler·entity·service 같은 계층 이름과 성격이 달라 바꾸지 않았다. 이 중 영문으로 바꿀 것이 있나요?
- Q4. 2절의 Swagger 문자열 '회원'(API 문서 노출, `@Tag(name = "회원")` 포함)도 '사용자'로 바꿀까요? 바꾸면 Swagger UI의 그룹 이름이 달라진다.

---

# 2차: 사용자 결정 반영 (Q1~Q4 모두 PL 추천)

- 결정: Q1 '가입' 유지(작업 없음), Q2 코드 패키지 의미의 '도메인' 주석을 `domain`으로, Q3 필터·트랜잭션 등 한글 유지(작업 없음), Q4 Swagger 문서 문자열 '회원'을 '사용자'로.
- test-first: integrated. tag 이름 단언 1개를 test 커밋으로 먼저 넣고 red를 확인한 뒤 문자열을 바꿨다. 인증·소유권 로직 변경이 없는 문서 문자열이라 사전 검토(test → PL 확인 → implement) 대상이 아니다.

## 커밋 (8c02856 이후)

| 커밋 | 내용 |
|---|---|
| b1ddd56 | chore: `CategoryUsageHandler.java` 5행 "카테고리를 쓰는 도메인에" → "카테고리를 쓰는 domain에" |
| a37c8f3 | test: `OpenApiDocsTest.userApiTagIsNamedUser()` 추가. `$.tags[*].name`이 "사용자"를 포함하고 "회원"을 포함하지 않는다. 기존 단언은 바꾸지 않음 |
| e37c09c | refactor: Swagger 문서 문자열 '회원' → '사용자'(5파일 22줄) |

## Q2 '도메인' 조사

`cashnest-backend/src` 전체 grep 결과 '도메인'은 2건뿐이다.
- 변경: `CategoryUsageHandler.java` 5행(코드 패키지 의미)
- 제외: `SignupRequestTest.java` 43행 "도메인 label"(이메일 도메인)

## Q4 바꾼 문자열과 판단

- `CategoryController` 46·58·77·97·98·113·117행, `LedgerController` 43·51·61·76·80·97·98·108·112행, `LedgerSearchCondition` 30·33행: "로그인한 회원의" → "로그인한 사용자의", "다른 회원의" → "다른 사용자의". 조사 변화 없음.
- `AuthController` 35행 `@Tag` description "회원가입, 로그인, …" → "가입, 로그인, …"; 57행 summary "회원가입" → "가입", description "회원을 만든다" → "사용자를 만든다".
  - 판단: 1차 Q1 결정(주석은 '가입')과 맞췄다. 'tag 이름 인증 아래의 가입'으로 맥락이 분명해 '사용자 가입'보다 짧은 쪽을 골랐다.
- `UserController` 16행 `@Tag(name = "회원", description = "로그인한 회원 정보 조회")` → `@Tag(name = "사용자", description = "로그인한 사용자 정보 조회")`, 24행 description "로그인한 회원의" → "로그인한 사용자의". Swagger UI 그룹 이름이 '사용자'로 바뀐다.
- diff 확인: 바뀐 22줄이 모두 `@Tag`·`@Operation`·`@ApiResponse`(description 이어붙임 줄 포함)·`@Schema`의 문자열 인자다. API 응답 코드·식별자·경로·예외 message 변경 없음.
- 바꾸지 않음: `CategoryCreateApiTest.java` 91행 fixture `"다른회원"`(카테고리 이름 데이터). 사용자에게 가는 예외·검증 message에는 '회원'이 없다.
- `OpenApiDocsTest`에 기존 '회원' 단언은 없었다. 그래서 단언 1개만 추가했다.

## 검증 (PL 직접 실행, 메인 작업 폴더)

| 항목 | 커밋 | 명령 | 종료 코드 | 결과 |
|---|---|---|---|---|
| Q2 주석 외 코드 변경 | b1ddd56 | `node verify-be.cjs <repo> 8c02856 HEAD` | 0 | files=1 codeChanged=0 nonJavaYml=0 |
| red 확인 | a37c8f3 | `./gradlew test --tests "com.cashnest.global.config.OpenApiDocsTest"` | 1 | 12 tests 중 1 실패. tag 목록 [통계, 거래, 카테고리, 인증, 태그, 회원]에 "사용자" 없음(예상한 red) |
| 빌드·테스트 | e37c09c | `cd cashnest-backend; ./gradlew build --rerun-tasks` | 0 | BUILD SUCCESSFUL in 4m 7s, 447 tests(446 + 추가 1), 실패 0, 오류 0, 건너뜀 0 |
| 보호 경로 | e37c09c | `git diff --name-only 8c02856 HEAD` | 0 | `cashnest-backend/src/**/*.java` 7개만. 문서·`.claude/` 변경 없음 |

- 줄바꿈: 바뀐 파일 모두 index·작업 트리 LF 유지(`git ls-files --eol`).
- Reviewer 생략(PL 판단): 바뀐 것은 Swagger 설명 문자열과 주석 1줄, 테스트 1개다. 필수 리뷰 대상의 동작 변경이 없고, 생성된 API 문서는 테스트로 확인했다.
- 시간: Gradle 출력 기준 단일 테스트 1m 34s, 전체 빌드 4m 7s. 그 밖의 구간은 측정하지 않음. 재호출 없음.
- 병합 안 함: develop·develop-ledger 병합은 메인 세션이 한다. 같은 시각 CTO가 만든 `docs/reports/cto/proposals/term-user-over-member/`(미추적)는 건드리지 않았고 커밋에 넣지 않았다.

## 코드와 어긋나게 된 문서 (수정하지 않음, CTO 제안 대상)

`cashnest-backend/docs/`
- `api/02-swagger.md` 31·375행 `@Tag(name = "인증", description = "회원가입, …")` 예시, 57·90·118행 "다른 회원의", 111행 "로그인한 회원의", 201행 tag 표 `UserController | 회원`, 264행 `@Parameter(description = "회원 id")`, 365행 "태그 6(거래, 카테고리, 인증, 회원, 태그, 통계)"
- `comment/01-javadoc.md` 24행 "회원의 거래 1건", 32행 `@param userId 회원 id`, 59·60행 "다른 회원의", 80행 "로그인한 회원의"
- `01-stack-and-structure.md` 69행 패키지 설명 `user/ # 회원, 소셜 계정`
- `security/01-cookie-auth.md` 146행 "같은 회원의 만료 행"
- `test/01-test.md` 7행 "다른 회원 리소스의 404"
- 참고('도메인' 일반어로 쓰임, 이번 기준과 같은 판단이 필요한지 CTO 확인): `01-stack-and-structure.md` 80행, `exception/02-exception-code.md` 43행

그 밖
- `docs/ai-process/05-code-language.md` 34행 `@Tag(name = "인증", description = "회원가입, …")` 예시
- `docs/project/`(01-requirements 11건, 02-architecture 4건, 03-api-contract 9건, 04-data-model 29건)는 제품 요구사항 용어로 '회원'을 쓴다. 코드 문자열과 직접 대응하는 곳은 03-api-contract 7·43~45·59·66행 "다른 회원의 …"다. 기획 용어까지 바꿀지는 사용자 결정 사항이다.
