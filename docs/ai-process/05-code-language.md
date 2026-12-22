# 소스 코드의 언어 (주석·문서화 문자열)

> 적용: `cashnest-backend/`, `cashnest-frontend/`의 소스·테스트 코드

## 핵심 규칙
1. 주석과 문서화 문자열은 한글로 쓴다.
2. 영어는 식별자·기술 용어·코드 값에만 섞는다.
3. 코드 이름과 기계가 읽는 문자열은 기존 규칙 그대로 둔다.
4. 기존 영어 주석은 영역별로 한 번 일괄 변환한다. 변환이 끝난 영역에서는 영어 문장 주석이 남아 있으면 리뷰가 지적한다. 변환 전 영역은 그 주석을 새로 쓰거나 고칠 때만 한글로 바꾼다.

---

## 규칙 1. 주석과 문서화 문자열은 한글로 쓴다

대상:
- 한 줄·블록 주석(`//`, `/* */`, JSX의 `{/* */}`)
- Javadoc, TSDoc/JSDoc의 본문과 태그 설명(`@param`, `@return`, `@throws` 뒤의 설명). 태그 이름과 `{@link}`·`{@code}`는 그대로 쓴다
- 테스트 코드 안의 설명 주석
- `TODO`·`FIXME` 주석의 본문(접두어는 그대로)
- Swagger(springdoc) 어노테이션의 사람이 읽는 문자열: `@Tag`의 `name`·`description`, `@Operation`의 `summary`·`description`, `@ApiResponse`의 `description`, `@Parameter`의 `description`, `@Schema`의 `description`. `example` 같은 값은 실제 값 그대로 쓴다

어노테이션을 어디에 어떻게 붙이는지는 BE 문서가 정하고, 언어는 이 문서를 따른다.

✅ 올바른 예
```java
/**
 * refresh token 쿠키로 새 access token을 발급한다.
 *
 * @param refreshToken 요청 쿠키의 refresh token 값
 * @return 새로 발급한 토큰 정보
 */
```
```java
@Tag(name = "인증", description = "회원가입, 로그인, 로그아웃, 토큰 재발급")
@Operation(summary = "토큰 재발급", description = "refresh token으로 새 access token을 발급한다.")
@ApiResponse(responseCode = "401", description = "refresh token이 없거나 만료됨")
```
```tsx
// 임시 헤더. 공통 내비게이션은 이후 topic에서 만든다.
```

❌ 금지 예
```java
// ❌ 설명 문자열이 영어 문장
@Operation(summary = "get new Token", description = "Reissue tokens using the refresh token")
```
```tsx
// ❌ 새로 쓴 주석이 영어 문장
// Temporary header. The common navigation is made in a later topic.
```

## 규칙 2. 영어는 식별자·기술 용어·코드 값에만 섞는다

| 영어로 쓰는 것 | 예 |
|---|---|
| 클래스·메서드·변수 이름 | `AuthController`, `reissue()`, `useLedgerForm` |
| 약어·기술 용어 | refresh token, access token, JWT, CSRF, HttpOnly, Spring Security |
| API 경로·필드·enum 값·예외 코드 | `/api/auth/reissue`, `ledgerDate`, `EXPENSE`, `AUTH_INVALID_CREDENTIALS` |
| HTTP 메서드·상태 | POST, 401 |

한글로 굳은 일반어(토큰, 쿠키, 카테고리, 거래, 화면)는 한글로 쓴다. 문장 안의 식별자는 Javadoc `{@code}`·`{@link}`, TSDoc 백틱이나 `{@link}`로 감싼다.

✅ 올바른 예
```java
/**
 * 같은 이름(대소문자 무시)의 태그가 있으면 새로 만들지 않고 그 태그를 붙인다.
 * 요청의 {@code tags}가 null이면 빈 목록으로 본다.
 */
```
```ts
/** `month` 쿼리가 형식에 맞지 않으면 이번 달로 바로잡는다. */
```

❌ 금지 예
```java
// ❌ 기술 용어를 억지로 우리말로 바꿔 뜻이 흐려짐
@Operation(summary = "토큰 재발급", description = "갱신 표식으로 새 접근 표식을 발급한다.")
```

## 규칙 3. 코드 이름과 기계가 읽는 문자열은 그대로 둔다

이 문서의 대상이 아니다. 각 기존 규칙을 따른다.
- 식별자, 파일·폴더 이름: [FE 이름 규칙](../../cashnest-frontend/docs/structure/02-naming.md), [BE 구조](../../cashnest-backend/docs/01-stack-and-structure.md)
- 테스트 이름: BE 테스트 메서드 이름(영어 camelCase)과 FE `describe`·`it` 문자열은 지금 방식 그대로 쓴다
- 로그 메시지, 개발자용 예외 메시지(예: `fetchMe failed: ${status}`), 사용자에게 보이는 `message`(이미 한국어 규칙: [BE 검증](../../cashnest-backend/docs/dto/03-validation.md) 규칙 5, [BE 예외 코드](../../cashnest-backend/docs/exception/02-exception-code.md) 규칙 5)
- 도구 지시 주석: `eslint-disable-next-line ...`, `@ts-expect-error`, `@SuppressWarnings`
- 커밋 메시지 prefix, 브랜치 이름
- 도구가 생성한 파일(shadcn/ui 생성 파일 등)과 외부에서 가져온 코드의 주석

❌ 금지 예
```ts
// ❌ 식별자를 한글로 지음
const 거래목록 = await getLedgers();
// ❌ 도구 지시 주석을 번역해 동작하지 않음
// 린트 끄기: react-hooks/exhaustive-deps
```

## 규칙 4. 기존 영어 주석은 영역별로 한 번 일괄 변환한다

사용자 결정(2026-12-22)으로 BE·FE의 기존 영어 주석을 한글로 한 번 일괄 변환한다.

| 영역 | 범위 | 변환 상태 |
|---|---|---|
| FE | `cashnest-frontend/src/` 전체(테스트 파일 포함) | 변환 전(일괄 변환 승인됨, 순서: FE → BE swagger 병합 → Lombok 전환 병합 → BE) |
| BE | `cashnest-backend/src/main/`, `cashnest-backend/src/test/` | 변환 전(일괄 변환 승인됨, 순서: FE → BE swagger 병합 → Lombok 전환 병합 → BE) |

- 변환 작업: 주석·문서화 문자열만 바꾸는 별도 커밋으로 한다. 코드·문자열 값·포맷은 바꾸지 않는다. 규칙 1·2대로 한글로 쓰고, 영어는 식별자·기술 용어·코드 값에만 남긴다. 뜻을 바꾸지 않는다(번역하면서 내용을 고치거나 줄이지 않는다).
- 변환하지 않는 것: 규칙 3의 대상(테스트 이름, 로그·예외 메시지 등 문자열, 도구 지시 주석 `eslint-disable-*`·`@ts-expect-error`·`@SuppressWarnings`, 도구가 생성한 파일의 원래 주석, 외부에서 가져온 코드·라이선스 문구), 주석 처리된 코드, 그대로 인용한 외부 문구(스펙·오류 메시지 원문). 생성 파일에 우리가 덧붙인 주석(예: `shared/ui/dialog.tsx`의 variant 설명)은 변환한다.
- 변환이 develop에 병합되면 위 표의 상태를 '변환 완료(YYYY-MM-DD, 커밋)'로 바꾼다(CTO 제안으로 갱신).
- 변환 완료 영역: 새로 쓰는 주석은 한글이다. 영어 문장 주석이 남아 있으면 그 파일을 고치는 작업에서 한글로 바꾸고, 리뷰는 diff에 보인 파일의 잔존 영어 주석을 지적한다.
- 변환 전 영역: 새로 쓰거나 내용을 고치는 주석만 한글로 쓴다. 같은 파일의 다른 영어 주석은 그대로 두고, 주석만 바꾸는 변경을 다른 작업에 섞지 않는다. 리뷰는 새로 쓰거나 고친 주석만 본다.

✅ 올바른 예 (일괄 변환 커밋)
```diff
-// Rethrow so the Security handlers decide 401 or 403. Without this the catch-all below answers 500.
+// Security 핸들러가 401·403을 정하도록 다시 던진다. 이것이 없으면 아래의 catch-all이 500으로 응답한다.
```

✅ 올바른 예 (변환 전 영역에서 주석 내용을 고치는 작업)
```diff
-// Temporary header (menu 홈·설정 only). The common navigation is made in a later topic.
+// 임시 헤더(메뉴: 캘린더·설정만). 공통 내비게이션은 이후 topic에서 만든다.
```

❌ 금지 예
```diff
 // ❌ 변환 전 영역에서 작업과 무관한 주석 번역을 기능 커밋에 섞음
-// Returns the unwrapped data.
+// 감싼 응답을 벗긴 data를 돌려준다.
```
```diff
 // ❌ 일괄 변환에서 도구 지시 주석을 번역해 동작하지 않음
-// eslint-disable-next-line react-hooks/exhaustive-deps
+// 린트 끄기: react-hooks/exhaustive-deps
```
```diff
 // ❌ 변환하면서 뜻을 바꿈(원문은 비밀값을 메시지에 넣지 말라는 뜻)
-// the message must never contain the secret value
+// 메시지를 짧게 쓴다
```
