# API 계약 (1차)

## 1. 공통
- 경로 `/api/**`, JSON(UTF-8). 성공 2xx + `{ data }`(본문 없으면 204), 실패 `{ code, message, details }`([BE 응답 형식](../../cashnest-backend/docs/api/01-response.md)). 페이지 `data`는 `{ items, page, size, totalElements, totalPages }`.
- 인증: 아래 표의 '인증'이 필요인 API는 유효한 `access_token` 쿠키가 있어야 한다. 없거나 잘못되면 401 `UNAUTHORIZED`.
- CSRF: 모든 POST·PUT·DELETE는 `X-XSRF-TOKEN` 헤더(값 = `XSRF-TOKEN` 쿠키)가 필요하다. 가입·로그인·재발급·로그아웃도 포함한다. 없거나 다르면 403 `FORBIDDEN`.
- 회원 id는 요청으로 받지 않고 인증 정보에서 얻는다. 경로의 id나 본문의 `categoryId`가 다른 회원의 리소스이면 없는 것과 같은 404로 응답한다.
- 날짜 `YYYY-MM-DD`(LocalDate), 연월 `YYYY-MM`(YearMonth). 시간대는 Asia/Seoul이다. '오늘'·'이번 달'은 BE의 `Clock`(Asia/Seoul) Bean으로 계산한다. 거래일은 시간이 없는 값이라 저장·조회 때 시간대 변환이 없다.
- 허용 범위: 거래일 2000-01-01~2099-12-31, 연월 2000-01~2099-12. 밖이면 400 `INVALID_INPUT`.
- 금액: 정수(원), JSON 숫자. 거래 금액은 1~10,000,000,000(정수). 합계·차이 값도 정수이며 JSON 숫자로 보낸다.
- 비율: 백분율을 소수 첫째 자리까지 반올림(`BigDecimal`, `RoundingMode.HALF_UP`)한 JSON 숫자(예 `16.7`). 계산할 수 없으면 `null`. 계산은 BE가 하고 FE는 표시만 한다.
- 유형 enum: `INCOME`(수입), `EXPENSE`(지출), `SAVING`(저축).
- 문자열 입력(name, memo): 앞뒤 공백을 지운다. 선택 값이 빈 문자열이면 null.
- 오류 형식: 제약 위반은 400 `INVALID_INPUT` + details. 쿼리 파라미터 형식 오류는 400 `INVALID_INPUT`(details의 reason "형식이 올바르지 않습니다."). JSON 본문을 읽을 수 없거나 enum 값이 틀리면 400 `BAD_REQUEST`(details 없음).
- 페이징: `page`(0부터, 기본 0), `size`(기본 20, 최대 100. 100보다 크면 100으로 처리: `spring.data.web.pageable.max-page-size: 100`).
- 정렬: `sort=<필드>,<asc|desc>`(여러 개 가능). 허용 필드는 API별로 정한다. 허용 밖이면 400 `INVALID_INPUT`. 항상 마지막에 `id desc`를 붙여 순서를 고정한다.
- 동시 요청으로 DB 유일 제약을 위반하면 해당 도메인의 409 코드로 응답한다.

## 2. 인증 (user 패키지)
| API | 인증 | 성공 |
|---|---|---|
| GET /api/auth/csrf | 불필요 | 204 + `Set-Cookie: XSRF-TOKEN` |
| POST /api/auth/signup | 불필요 | 201 |
| POST /api/auth/login | 불필요 | 204 + 두 토큰 쿠키 |
| POST /api/auth/refresh | 불필요(refresh_token 쿠키) | 204 + access_token 쿠키 |
| POST /api/auth/logout | 불필요 | 204 + 두 쿠키 삭제 |
| GET /api/users/me | 필요 | 200 |

- `GET /api/auth/csrf`: CSRF 쿠키를 발급한다. FE는 `XSRF-TOKEN` 쿠키가 없으면 가입·로그인 전에 호출한다. 최초 발급 시점을 Spring 설정의 동작에 맡기지 않고 계약으로 고정한다.
- `POST /api/auth/signup` 요청 `{ "email": "user@example.com", "password": "abcd1234!@#$" }`. 검증은 아키텍처 §4.1의 이메일·비밀번호 규칙. 응답 201 `{ "data": { "id": 1, "email": "user@example.com" } }`. 쿠키를 발급하지 않는다(자동 로그인 없음). FE는 가입 성공 후 같은 값으로 로그인 요청을 보낸다. 오류: 400 `INVALID_INPUT`, 409 `USER_EMAIL_DUPLICATED`, 403.
- `POST /api/auth/login` 요청 `{ email, password }`(검증: 아키텍처 §4.1, 가입 규칙 미적용). 오류: 400, 401 `AUTH_INVALID_CREDENTIALS`, 403.
- `POST /api/auth/refresh`: 오류 401 `AUTH_REFRESH_INVALID`(두 쿠키 삭제 Set-Cookie 포함), 403.
- `POST /api/auth/logout`: Access Token이 만료돼도 로그아웃할 수 있도록 인증을 요구하지 않는다. refresh 쿠키가 없거나 DB에 없어도 204. 오류: 403.
- `GET /api/users/me`: 200 `{ "data": { "id": 1, "email": "admin@cashnest.local" } }`. 오류: 401.
- FE의 401 재발급·재시도는 `/api/auth/` 경로를 제외한다(FE 쿠키 인증 규칙 4). `/api/users/me`는 재시도 대상이다.

## 3. 카테고리 (인증 필요)
`CategoryResponse`: `{ "id": 3, "type": "EXPENSE", "name": "식비" }`

- `GET /api/categories?type=EXPENSE`: type 선택. 200 `{ "data": [CategoryResponse, ...] }`. 페이징 없음. id 오름차순.
- `POST /api/categories` 요청 `{ "type": "EXPENSE", "name": "배달" }`. type `@NotNull(message = "카테고리 유형을 선택해주세요.")`, name `@NotBlank(message = "카테고리 이름을 입력해주세요.")` `@Size(max = 20, message = "카테고리 이름은 {max}자 이하로 입력해주세요.")`(공백 제거 후 검사). 201 `CategoryResponse`. 오류: 400, 409 `CATEGORY_NAME_DUPLICATED`(같은 회원·같은 유형의 같은 이름), 401, 403.
- `PUT /api/categories/{id}` 요청 `{ "name": "외식" }`(name 검증 동일). 유형은 바꿀 수 없다. 동시에 수정하면 마지막 저장이 남는다(버전 검사 없음). 200 `CategoryResponse`. 오류: 400, 404 `CATEGORY_NOT_FOUND`, 409 `CATEGORY_NAME_DUPLICATED`, 401, 403.
- `DELETE /api/categories/{id}` (인증 필요, CSRF 필요): 204. 오류: 404 `CATEGORY_NOT_FOUND`(없거나 다른 회원의 카테고리), 409 `CATEGORY_IN_USE`, 401, 403.

## 4. 거래 (인증 필요)
`TransactionResponse`(단건과 목록 항목이 같은 형태): `{ "id": 10, "type": "EXPENSE", "amount": 12000, "transactionDate": "2026-12-01", "categoryId": 3, "categoryName": "식비", "memo": "점심", "paymentMethod": "카드" }`(memo, paymentMethod는 null 가능)

- 생성·수정 요청 `{ "type": "EXPENSE", "categoryId": 3, "amount": 12000, "transactionDate": "2026-12-01", "memo": "점심", "paymentMethod": "카드" }`
  - type `@NotNull(message = "거래 유형을 선택해주세요.")`
  - categoryId `@NotNull(message = "카테고리를 선택해주세요.")`
  - amount `@NotNull(message = "금액을 입력해주세요.")` `@Positive(message = "금액은 0원보다 커야 합니다.")` `@Max(value = 10000000000L, message = "금액은 100억 원 이하로 입력해주세요.")`. 소수는 400.
  - transactionDate `@NotNull(message = "거래일을 입력해주세요.")`, 범위는 `@AssertTrue` 메서드 `isTransactionDateInRange`(message "거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다."). 범위 안의 미래 날짜는 허용한다.
  - memo `@Size(max = 200, message = "메모는 {max}자 이하로 입력해주세요.")`, 선택.
  - paymentMethod: 문자열, 선택. `@Size(max = 30, message = "결제수단은 {max}자 이하로 입력해주세요.")`. 앞뒤 공백 제거, 빈 문자열은 null.
  - 서비스 검사: 카테고리를 (categoryId, 회원 id)로 찾고 없으면 404 `CATEGORY_NOT_FOUND`. 카테고리 유형이 거래 유형과 다르면 400 `TRANSACTION_CATEGORY_TYPE_MISMATCH`.
- `POST /api/transactions`: 201 `TransactionResponse`. 오류: 400, 404 `CATEGORY_NOT_FOUND`, 401, 403.
- `GET /api/transactions/{id}`: 200 `TransactionResponse`. 오류: 404 `TRANSACTION_NOT_FOUND`, 401.
- `PUT /api/transactions/{id}`: 전체 교체(요청은 생성과 같다). 동시에 수정하면 마지막 저장이 남는다(버전 검사 없음). 200 `TransactionResponse`. 오류: 400, 404 `TRANSACTION_NOT_FOUND`·`CATEGORY_NOT_FOUND`, 401, 403.
- `DELETE /api/transactions/{id}`: 204. 오류: 404 `TRANSACTION_NOT_FOUND`, 401, 403.
- `GET /api/transactions`: 쿼리 `from`, `to`(YYYY-MM-DD, 선택, 양 끝 포함), `type`, `categoryId`, `keyword`(메모 부분 일치, 대소문자 무시, `@Size(max = 50, message = "검색어는 {max}자 이하로 입력해주세요.")`), `page`, `size`, `sort`. 정렬 허용 필드 `transactionDate`, `amount`, 기본 `transactionDate,desc`. from이 to보다 늦으면 400(field `dateRangeValid`, "시작일은 종료일보다 늦을 수 없습니다."). 다른 회원의 categoryId를 주면 결과 0건(200). 200 `PageResponse<TransactionResponse>`.
- 1차에는 결제수단으로 필터·정렬·통계를 하지 않는다. 키워드 검색 대상도 아니다(메모만).
- 대시보드의 최근 거래는 `GET /api/transactions?size=5`(기본 정렬)를 쓴다.

## 5. 통계 (statistics 패키지, 조회 전용, 인증 필요)
- 공통 쿼리 `yearMonth`(YYYY-MM, 선택, 기본은 이번 달). 월 범위는 그 달 1일부터 말일까지(transaction_date 양 끝 포함). 전월은 `YearMonth.minusMonths(1)`(1월의 전월은 전년 12월). 쿼리 파라미터는 record로 묶어 `@Valid`로 검증한다(BE 입력 검증 규칙 7).
- `GET /api/statistics/monthly-summary` (STAT-01)
  `{ "data": { "yearMonth": "2026-12", "income": 3000000, "expense": 1200000, "saving": 500000, "balance": 1300000, "savingRate": 16.7 } }`
  - balance = income − expense − saving. 음수가 될 수 있다.
  - savingRate = income > 0이면 saving ÷ income × 100(소수 첫째 자리 HALF_UP), income = 0이면 null. 100을 넘을 수 있다.
  - 거래가 없으면 합계는 모두 0, savingRate는 null.
- `GET /api/statistics/category-expenses` (STAT-02)
  `{ "data": { "yearMonth": "2026-12", "totalExpense": 1200000, "items": [{ "categoryId": 3, "categoryName": "식비", "amount": 400000, "ratio": 33.3 }] } }`
  - 지출(EXPENSE)만. 금액이 0보다 큰 카테고리만, amount 내림차순, 같으면 categoryId 오름차순.
  - ratio = amount ÷ totalExpense × 100(HALF_UP 1자리). 반올림 때문에 합이 100이 아닐 수 있다. totalExpense가 0이면 items는 빈 배열.
- `GET /api/statistics/monthly-trend` (STAT-03). 쿼리 `months`(정수, 기본 6, `@Min(value = 6, message = "조회 기간은 {value}개월 이상이어야 합니다.")`, `@Max(value = 12, message = "조회 기간은 {value}개월 이하여야 합니다.")`)
  `{ "data": { "items": [{ "yearMonth": "2026-07", "income": 0, "expense": 0, "saving": 0 }] } }`
  - 기준 월(yearMonth)을 포함한 최근 months개월을 오래된 달부터 보낸다. 거래가 없는 달도 0으로 포함한다.
- `GET /api/statistics/category-expense-changes` (STAT-04)
  `{ "data": { "yearMonth": "2026-12", "previousYearMonth": "2026-11", "items": [{ "categoryId": 3, "categoryName": "식비", "currentAmount": 400000, "previousAmount": 300000, "diff": 100000, "changeRate": 33.3 }] } }`
  - 지출만. 두 달 중 한 달이라도 금액이 있는 카테고리를 넣는다.
  - diff = currentAmount − previousAmount.
  - changeRate = previousAmount > 0이면 diff ÷ previousAmount × 100(HALF_UP 1자리, 음수 가능, 이번 달 0원이면 −100.0), previousAmount = 0이면 null(FE는 '신규' 등으로 표시).
  - 정렬: diff의 절댓값 내림차순, 같으면 categoryId 오름차순.

## 6. 오류 코드
| code | 상태 | message |
|---|---|---|
| INVALID_INPUT, BAD_REQUEST, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, METHOD_NOT_ALLOWED, INTERNAL_ERROR | [BE 예외 코드](../../cashnest-backend/docs/exception/02-exception-code.md)의 시스템 공통 값 | |
| AUTH_INVALID_CREDENTIALS | 401 | 이메일 또는 비밀번호가 올바르지 않습니다. |
| AUTH_REFRESH_INVALID | 401 | 로그인이 만료되었습니다. 다시 로그인해주세요. |
| USER_EMAIL_DUPLICATED | 409 | 이미 가입된 이메일입니다. |
| CATEGORY_NOT_FOUND | 404 | 카테고리를 찾을 수 없습니다. |
| CATEGORY_NAME_DUPLICATED | 409 | 이미 사용 중인 카테고리 이름입니다. |
| CATEGORY_IN_USE | 409 | 거래에 사용 중인 카테고리는 삭제할 수 없습니다. |
| TRANSACTION_NOT_FOUND | 404 | 거래를 찾을 수 없습니다. |
| TRANSACTION_CATEGORY_TYPE_MISMATCH | 400 | 거래 유형과 카테고리 유형이 다릅니다. |
