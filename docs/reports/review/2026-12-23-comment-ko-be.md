# 리뷰: BE 영어 주석 일괄 한글화 (comment-ko-be)

- 날짜: 2026-12-23
- task: comment-ko-be / design: none
- 대상: `develop-comment-ko-be` `8686cb6..4841c98`, `cashnest-backend` 73개 파일(+349/-350). PA1 62b4285(main java 16·yml 3), cc37440(test category·global·support·user 30), PA2 f90f432(test ledger·statistics 24), 병합 커밋 2개
- 기준: `docs/ai-process/05-code-language.md` 규칙 1~4, CTO 제안 comment-korean-bulk-convert(승인됨)

## 결론
필수 1건(F1)이 있다. `JwtCookieAuthenticationFilter.java:33-34` 번역에서 부정이 어디까지 걸리는지 흐려졌다. 그래서 "이 요청을 새 로그인으로 취급한다"로 읽힐 수 있다. 보안(CSRF) 동작의 이유를 설명하는 주석이라 고쳐야 한다. 그 밖에는 주석 말고 바뀐 줄이 없고, 변환하지 않아야 하는 대상도 그대로다. 나머지 번역은 뜻을 지켰다. 권장 4건, 참고 몇 건을 남긴다.

## 실행 증거
- 재사용: PL의 주석 제거 비교(`verify-be.cjs 8686cb6 HEAD`, 17:35, 종료 0, files=73 codeChanged=0. 코드 변경 커밋 8299d2c에서는 31/31 DIFF로 잡아 자체 검증함). PA1 cc37440·PA2 f90f432는 각각 `./gradlew build --rerun-tasks`를 종료 0으로 마쳤다(446 tests, 실패 0). 검토 대상 상태가 같고 의심도 없어서 다시 실행하지 않았다. PL이 같은 작업 폴더에서 빌드 중이라 Gradle도 실행하지 않았다.
- 직접 실행(읽기 전용): `git diff 8686cb6 4841c98 -- cashnest-backend`(전체 +/- 줄 대조), `git diff --stat ... -- cashnest-backend/src/main/resources/db`(변경 0), 한글이 없는 주석 줄 grep(`src/` 전체).

## 1. 주석 외 변경 없음: 확인(PL 증거 재사용)
- 변경 파일 73개는 모두 `cashnest-backend/src/` 아래에 있다. 마이그레이션 SQL(`src/main/resources/db`)은 바뀌지 않았다.
- diff의 +/- 줄을 모두 보았다. 바뀐 것은 Java 주석·Javadoc, 그리고 yml의 `#` 주석뿐이다. 코드 줄 끝 주석(`// 11자, 31바이트` 등)에서도 앞의 코드 부분은 그대로다.

## 2. 변환 제외 규칙: 준수
- 테스트 메서드 이름, 문자열 리터럴(`"형식이 올바르지 않습니다."`, `"JWT secret must be at least ..."`, 텍스트 블록 SQL)은 바뀌지 않았다.
- `{@code}`·`{@link}`, `@throws`·`@param` 태그 이름, enum·오류 코드(`CATEGORY_IN_USE`, `LAST_IN_TYPE`, `INVALID_INPUT`), 제약 이름(`fk_ledgers_category`, `uk_tags_user_id_lower_name`)은 영어 그대로다.
- `application-local.yml` 등 yml은 값 부분을 건드리지 않았다(`import: optional:file:.env[.properties]` 그대로).

## 3. 번역 정확성
main 16개 파일과 test 54개 파일에서 바뀐 주석 전체(약 350줄)를 원문과 하나하나 맞대 보았다. 보안 관련 주석인 `GlobalExceptionHandler`(401·403 rethrow), `CsrfCookieRepository`(MockMvc가 SameSite를 출력하지 않는 이유), `JwtTokenProvider`(비밀값을 메시지에 넣지 않음, 예외를 던지지 않음), `application-local.yml`(local 전용, 해시 포함)은 원문과 뜻이 같다. 문제가 된 곳은 아래 F1 하나다.

### F1 의심 사례 판단: 뜻이 흐려짐(필수)
원문: `Lets SessionManagementFilter see the context as already saved, so it does not treat this request as a new login and clear the XSRF-TOKEN cookie (CsrfAuthenticationStrategy).`
원문에서 `does not`은 `treat ... and clear ...` 전체에 걸린다. 즉 새 로그인으로 취급하지 않고, 그래서 쿠키도 지우지 않는다는 뜻이다.
번역 "그러면 이 요청을 새 로그인으로 취급해 XSRF-TOKEN 쿠키를 지우지 않는다"에서 "~해"는 원인·순서를 잇는 연결 어미다. 그래서 부정이 마지막 "지우지"에만 걸린 것으로 읽힌다. 그러면 "새 로그인으로 취급한다. 그 결과 쿠키를 지우지 않는다"가 된다. 이것은 실제 동작과 반대다. 새 로그인으로 취급되면 CsrfAuthenticationStrategy가 쿠키를 지우기 때문이다. 보안 필터의 동작 근거를 적은 주석이고, 이 주석이 있어서 `saveContext` 호출을 지우지 않게 된다. 그래서 필수로 본다.

## 4. 잔존 영어 주석: 영어 문장 주석 없음
`src/` 전체에서 한글이 없는 주석 줄을 다시 찾았다. PL이 찾은 8줄에 더해 같은 성격의 줄이 더 있다.
- 시험 항목 번호만 있는 Javadoc: `/** X5 */`(CategoryDeleteApiTest:141,154), `/** U4 */`(CategoryUpdateApiTest:242,255), `/** M2 */`·`/** M3 */`·`/** M4 */`(LedgerSchemaTest:69,96,105,114,133), `/** C1, C2, C3 */`(CsrfApiTest:21), `/** L1, L2, L3, L4 */`·`/** P1 (W1) */`·`/** P2 (W1) */`(LoginApiTest:19,46,64), `/** O1, O2, O3 */`(LogoutApiTest:13), `/** R1, R2 */`(UsersMeApiTest:21), `/** AC1 */`~`/** AC3 */`(CsrfCookieKeptApiTest:69,81,93). 모두 문서의 항목 ID라 번역할 대상이 아니다.
- 코드 값: `// ---- (5) MOVE`, `// ---- (6) DELETE`(CategoryLedgerDeleteApiTest:143,172. action 값), `// ---- keyword (Q3)`(LedgerSearchFilterApiTest:151. 쿼리 파라미터 이름), `// 11`·`// 12`·`// 16`·`// 17`(SignupRequestTest:69-72), `// DEL(0x7F)`(SignupRequestTest:92. 제어 문자 이름과 코드 값).
- `// ---- fixture`(LedgerApiTestSupport:127): 같은 파일의 다른 주석에서도 fixture를 기술 용어로 영어 그대로 쓴다. 이 줄만 따로 볼 이유가 없다.

모두 규칙 2의 식별자·기술 용어·코드 값에 해당한다. 남겨도 된다.

## 지적
### 필수
- F1 `cashnest-backend/src/main/java/com/cashnest/global/security/JwtCookieAuthenticationFilter.java:33-34`: 부정이 "지우지"에만 걸려 "새 로그인으로 취급한다"로 읽힌다(위 3절). 수정 예:
  `// SessionManagementFilter가 context를 이미 저장된 것으로 보게 한다. 그래야 이 요청을 새 로그인으로 취급하지 않고,`
  `// 따라서 XSRF-TOKEN 쿠키도 지우지 않는다(CsrfAuthenticationStrategy).`

### 권장
- R1 `cashnest-backend/src/test/java/com/cashnest/statistics/DailySummaryApiTest.java:118`: 원문 `and exceed the int range`는 이 테스트의 합계가 int 범위를 실제로 넘는다는 말이다(6,000,000,000). 번역 "넘을 수 있다"는 가능성으로 약해졌다. 수정 예: `... 날짜별 값의 합이며 int 범위를 넘는다`.
- R2 `cashnest-backend/src/test/java/com/cashnest/user/dto/SignupRequestTest.java:77`: `// no letter`를 "문자 없음"으로 옮겼다. 그런데 "문자"는 character로도 읽힌다. 입력 `12345678!@#$`에도 문자는 있어서 뜻이 모호하다. 바로 아래 줄의 "특수문자 없음"과도 헷갈린다. 수정 예: `// 영문자 없음`.
- R3 `cashnest-backend/src/test/java/com/cashnest/ledger/LedgerSqlHook.java:19`: "소문자로 바꾼 문장이 {@code sqlPrefix}로 시작하는 다음 문장이 ..."에는 "문장이"가 두 번 나와 주어를 잘못 읽기 쉽다. 수정 예: `/** 소문자로 바꾼 SQL이 {@code sqlPrefix}로 시작하는 다음 문장에서 동작을 한 번 실행한다. */`.
- R4 `cashnest-backend/src/test/java/com/cashnest/ledger/LedgerApiTestSupport.java:194`: "tag_id 대 \"link id|...\"로 돌려준다"의 "대"는 map을 뜻하는 표현으로 굳지 않았다. 수정 예: `/** 거래의 연결을 tag_id를 키, "link id|created_at epoch 초"를 값으로 하는 map으로 돌려준다. */`.

권장 4건은 모두 주석만 바꾸는 것이다. F1을 고치는 커밋에 함께 넣어도 규칙 4에 맞는다.

### 참고(지적 아님)
PA별로 나눠 번역해서 생긴 표기 차이다. 뜻은 맞는다. 해당 파일을 다음에 고칠 때 맞추면 된다.
- user: "회원"(대부분)과 "사용자"(`ApiTestSupport.java:117`, 같은 파일의 refresh_tokens 설명)가 섞여 있다.
- handler: "handler 인터페이스"(`CategoryUsageHandlerStructureTest.java:14`, `LedgerStructureTest.java:43`)와 "공통 핸들러"(`CategoryDeleteApiTest.java:169`), "Security 핸들러"(`GlobalExceptionHandler`)가 섞여 있다.
- entity: "entity"(`QueryDslGenerationTest.java:13`)와 "엔티티"(`LedgerStructureTest.java:22`)가 섞여 있다. service: "가입 service"(`UserRegisteredEventTest.java:22`)와 "서비스"(ledger 테스트들)가 섞여 있다.
- 항목 번호 앞 띄어쓰기: `P4 (W6):`, `R3 (R1과 R2는 ...)`(띄움)와 `R3(회귀 방지)`, `DS1~DS7(ledger ...)`(붙임)가 섞여 있다.
- `CategoryApiTestSupport.java:143` "테스트가 마지막 하나 경우에 닿게 한다"는 어색하다("유형의 마지막 카테고리인 경우를 테스트할 수 있게 한다" 정도면 자연스럽다). `CategoryDeleteApiTest.java:83` "수입이 모두 없어져도"의 "모두"는 원문(`the income is gone`)에 없다. 테스트는 수입을 1개 남기므로 "수입이 줄어도"가 더 가깝다. 둘 다 뜻을 해칠 정도는 아니다.

## 재리뷰 (PA3 e914a4c, 통합 병합 b7c4d23)

### 결론
통과다. F1은 해소됐고 R1~R4도 원문 뜻에 맞게 반영됐다. 수정 diff는 지적한 5곳의 주석 줄만 바꿨다. 새 지적은 없다.

### 실행 증거
- 재사용: PL의 주석 제거 비교(`verify-be.cjs 8686cb6 HEAD`, HEAD b7c4d23, 종료 0, files=73 codeChanged=0). PA3가 e914a4c에서 `./gradlew build --rerun-tasks`를 실행해 종료 0(446 tests, 실패 0). 주석만 바뀐 같은 상태라 다시 실행하지 않았다. PL이 같은 작업 폴더에서 빌드 중이라 Gradle을 실행하지 않았다.
- 직접 실행(읽기 전용): `git diff 4841c98 b7c4d23`(5 files, +6/-6), `git show 8686cb6:<파일>`로 원문 영어 주석 대조, `git log`로 커밋 메시지 확인(서명 trailer 없음).

### 1. F1: 해소
- 수정 후 `JwtCookieAuthenticationFilter.java:33-34`: "그래야 이 요청을 새 로그인으로 취급하지 않고, 따라서 XSRF-TOKEN 쿠키도 지우지 않는다(CsrfAuthenticationStrategy)."
- 부정이 "취급하지 않고"와 "지우지 않는다" 두 곳에 각각 붙었다. 원문 `does not treat ... and clear ...`의 뜻(새 로그인 취급도, 쿠키 삭제도 하지 않음)과 같다. "따라서"가 둘 사이의 인과(취급하지 않으니 CsrfAuthenticationStrategy가 쿠키를 지우지 않음)도 전한다. 지적에서 제시한 수정 예와 같다.

### 2. R1~R4: 반영, 뜻 일치
- R1 `DailySummaryApiTest.java:118` "int 범위를 넘는다": 원문 `exceed the int range`와 같다.
- R2 `SignupRequestTest.java:77` "영문자 없음": 원문 `no letter`와 같다. 입력 `12345678!@#$`에 영문자가 없다는 뜻이 분명하고, "특수문자 없음"과도 구별된다.
- R3 `LedgerSqlHook.java:19` "소문자로 바꾼 내용이 {@code sqlPrefix}로 시작하는 다음 SQL 문이 동작을 한 번 실행시킨다.": 제시한 수정 예와 문구는 다르다. 그래도 원문 `The next statement whose lower-cased text starts with {@code sqlPrefix} triggers the action once`의 구조(text는 "내용", statement는 "SQL 문")를 그대로 옮겼다. 주어도 한 번만 나와 모호하지 않다. 문제없다.
- R4 `LedgerApiTestSupport.java:194` "tag_id를 키, ... 값으로 하는 map": 원문 `as tag_id to "link id|..."`의 map 구조를 정확히 옮겼다. 반환 타입 `Map<Long, String>`과도 맞는다.

### 3. 수정 범위: 주석 5곳만
- 변경 파일은 위 5개뿐이고 모두 `cashnest-backend/src/` 아래에 있다. 바뀐 줄은 `//` 주석 2줄, Javadoc 2줄, 그리고 줄 끝 주석 1줄이다. 줄 끝 주석은 `SignupRequestTest:77`이며 앞의 코드 부분은 그대로다.
- 코드 줄은 바뀌지 않았다. PL의 주석 제거 비교 결과(codeChanged=0)와도 맞는다. 커밋 메시지(e914a4c, b7c4d23)에 서명 trailer가 없다.

### 지적
없음. 1차 리뷰의 참고 항목은 지적이 아니므로 재리뷰 대상에서 뺐다.
