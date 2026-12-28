# API 계약

## 1. 공통
- 경로 `/api/**`, JSON(UTF-8). 성공 2xx + `{ data }`(본문 없으면 204), 실패 `{ code, message, details }`([BE 응답 형식](../../cashnest-backend/docs/api/01-response.md)). 페이지 `data`는 `{ items, page, size, totalElements, totalPages }`.
- 인증: 아래 표의 '인증'이 필요인 API는 유효한 `access_token` 쿠키가 있어야 한다. 없거나 잘못되면 401 `UNAUTHORIZED`.
- CSRF: 모든 POST·PUT·DELETE는 `X-XSRF-TOKEN` 헤더(값 = `XSRF-TOKEN` 쿠키)가 필요하다. 가입·로그인·재발급·로그아웃도 포함한다. 없거나 다르면 403 `FORBIDDEN`.
- 회원 id는 요청으로 받지 않고 인증 정보에서 얻는다. 경로의 id나 본문의 `categoryId`가 다른 회원의 리소스이면 없는 것과 같은 404로 응답한다.
- 날짜 `YYYY-MM-DD`(LocalDate), 연월 `YYYY-MM`(YearMonth). 시간대는 Asia/Seoul이다. '오늘'·'이번 달'은 BE의 `Clock`(Asia/Seoul) Bean으로 계산한다. 거래일은 시간이 없는 값이라 저장·조회 때 시간대 변환이 없다. 시각(Instant)은 ISO-8601 UTC 문자열(예 `2026-12-14T03:30:00Z`)이며 FE가 Asia/Seoul로 바꿔 표시한다.
- 허용 범위: 거래일 2000-01-01~2099-12-31, 연월 2000-01~2099-12. 밖이면 400 `INVALID_INPUT`.
- 금액: 정수(원), JSON 숫자. 거래 금액은 1~10,000,000,000(정수). 합계·차이 값도 정수이며 JSON 숫자로 보낸다.
- 비율: 백분율을 소수 첫째 자리까지 반올림(`BigDecimal`, `RoundingMode.HALF_UP`)한 JSON 숫자(예 `16.7`). 계산할 수 없으면 `null`. 계산은 BE가 하고 FE는 표시만 한다.
- 유형 enum: `INCOME`(수입), `EXPENSE`(지출). 그 밖의 값(예: `SAVING`)은 400이다. 요청 본문이면 `BAD_REQUEST`, 쿼리 파라미터면 `INVALID_INPUT`이다(아래 오류 형식).
- 문자열 입력(name, memo, tags의 각 값, keyword): 앞뒤 공백을 지운다. 선택 값이 빈 문자열이면 null.
- 오류 형식: 제약 위반은 400 `INVALID_INPUT` + details. 쿼리 파라미터 형식 오류(숫자·날짜·enum 값 오류. 예: `GET /api/categories?type=SAVING`)는 400 `INVALID_INPUT` + details(field는 파라미터 이름, reason "형식이 올바르지 않습니다."). JSON 본문을 읽을 수 없거나 본문의 enum 값이 틀리면(예: `POST /api/categories`의 `"type": "SAVING"`) 400 `BAD_REQUEST`(details 없음).
- 페이징: `page`(0부터, 기본 0), `size`(기본 20, 최대 100. 100보다 크면 100으로 처리: `spring.data.web.pageable.max-page-size: 100`).
- 정렬: `sort=<필드>,<asc|desc>`(여러 개 가능). 허용 필드는 API별로 정한다. 허용 밖이면 400 `INVALID_INPUT`. 항상 마지막에 `id desc`를 붙여 순서를 고정한다.
- 동시 요청으로 DB 유일 제약을 위반하면 해당 도메인의 409 코드로 응답한다. AI 사용량 행의 동시 생성은 예외다(§7, 오류로 응답하지 않는다).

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
`CategoryResponse`: `{ "id": 1, "type": "EXPENSE", "name": "식비", "color": "#F97316", "icon": "UTENSILS" }`
- 가입 때 복사된 기본 카테고리와 회원이 만든 카테고리는 응답이 같다(구별 필드 없음). 이름이 같은 카테고리가 여러 개일 수 있으므로 FE는 id로 구별한다. color는 `#RRGGBB` 대문자 HEX다(팔레트 색도 HEX). icon은 앱 고정 목록의 코드이고 그림은 FE가 코드로 정한다([데이터 모델 §4 색상·아이콘](./04-data-model.md)).

- `GET /api/categories?type=EXPENSE`: 내 카테고리를 반환한다. type 선택(없으면 두 유형 모두). 200 `{ "data": [CategoryResponse, ...] }`. 페이징 없음. 순서: type을 주면 sort_order 오름차순, 같으면 id 오름차순. type이 없으면 EXPENSE 먼저, 유형 안에서는 같은 순서. 오류: 400 `INVALID_INPUT`(type 값 오류. details field는 `type`), 401.
- `POST /api/categories`: 내 카테고리를 만든다. 요청 `{ "type": "EXPENSE", "name": "배달", "color": "#EF4444", "icon": "PIZZA" }`. type `@NotNull(message = "카테고리 유형을 선택해주세요.")`, name `@NotBlank(message = "카테고리 이름을 입력해주세요.")` `@Size(max = 20, message = "카테고리 이름은 {max}자 이하로 입력해주세요.")`(공백 제거 후 검사); color `@NotBlank(message = "색상을 선택해주세요.")` `@Pattern(regexp = "^#[0-9A-F]{6}$", message = "색상 형식이 올바르지 않습니다.")`(앞뒤 공백 제거·대문자 변환 후 검사, 대문자로 저장), icon `@NotNull(message = "아이콘을 선택해주세요.")`. 형식이 틀린 color는 400 `INVALID_INPUT` + details, 목록에 없는 icon 코드는 본문 enum 값 오류로 400 `BAD_REQUEST`. 이름·색상·아이콘이 같은 카테고리가 있어도 만든다. 새 카테고리는 그 유형의 맨 뒤에 놓인다. 201 `CategoryResponse`. 오류: 400, 401, 403.
- `PUT /api/categories/{id}` 요청 `{ "name": "외식", "color": "#F97316", "icon": "UTENSILS" }`(모두 필수, 검증은 생성과 같음): 내 카테고리(가입 때 복사된 기본 카테고리 포함)의 이름·색상·아이콘을 바꾼다. 유형은 바꿀 수 없다. 과거 거래의 목록·통계에도 새 이름이 보인다. 동시에 수정하면 마지막 저장이 남는다(버전 검사 없음). 200 `CategoryResponse`. 오류: 400, 404 `CATEGORY_NOT_FOUND`(없거나 다른 회원의 카테고리), 401, 403.
- `GET /api/categories/{id}/ledger-count`: 그 카테고리를 쓰는 내 거래 수. 200 `{ "data": { "ledgerCount": 30 } }`. 오류: 404 `CATEGORY_NOT_FOUND`(없거나 다른 회원의 카테고리), 401.
- `DELETE /api/categories/{id}`, `DELETE /api/categories/{id}?ledgerAction=MOVE&targetCategoryId=7`, `DELETE /api/categories/{id}?ledgerAction=DELETE`: 내 카테고리를 삭제한다(가입 때 복사된 기본 카테고리 포함). 쿼리는 그 카테고리를 쓰는 거래의 처리 방법이다: 없음(거래가 있으면 삭제하지 않음), `MOVE`(거래를 모두 targetCategoryId로 옮긴 뒤 삭제), `DELETE`(거래를 모두 삭제한 뒤 삭제, 되돌릴 수 없음). targetCategoryId는 `MOVE`일 때만 필수이고 같은 유형의 내 다른 카테고리여야 한다. 두 쿼리는 record로 받는다(BE 입력 검증 규칙 7). 거래 처리와 카테고리 삭제는 함께 성공하거나 함께 실패한다. 204. 오류: 400 `INVALID_INPUT`(ledgerAction 값 오류, `MOVE`인데 targetCategoryId 없음, `MOVE`가 아닌데 targetCategoryId 있음. details field는 쿼리 이름), 400 `CATEGORY_MOVE_TARGET_INVALID`(대상이 다른 유형이거나 삭제할 카테고리 자신), 404 `CATEGORY_NOT_FOUND`(없거나 다른 회원의 카테고리), 404 `CATEGORY_MOVE_TARGET_NOT_FOUND`(대상이 없거나 다른 회원의 카테고리, 처리 중 삭제됨), 409 `CATEGORY_LAST_IN_TYPE`(그 유형의 마지막 카테고리), 409 `CATEGORY_IN_USE`(처리 방법 없이 거래가 쓰는 카테고리를 삭제하려 함, 또는 처리 중 그 카테고리로 거래가 추가됨), 401, 403. 검사 순서·트랜잭션·동시성은 [데이터 모델 §4 삭제](./04-data-model.md).
- 삭제 흐름(FE, 설정의 수입·지출 카테고리 관리 화면): 그 유형의 카테고리가 1개뿐이면 삭제 버튼을 비활성화하고 '유형마다 카테고리가 하나 이상 있어야 합니다.'를 보인다. 삭제를 누르면 건수 조회 API를 부른다. 0건이면 ''쇼핑' 카테고리를 삭제할까요?' 확인 뒤 쿼리 없이 DELETE한다. 1건 이상이면 처리 방법 선택 창을 연다: ''쇼핑' 카테고리를 쓰는 거래가 30건 있습니다.' 아래 두 선택지 (1) '거래 30건을 다른 카테고리로 옮기고 삭제'(기본 선택. 같은 유형의 다른 카테고리 목록에서 대상을 고르며 첫 항목이 미리 선택됨, 실행 버튼 '옮기고 삭제') (2) '거래 30건도 함께 삭제'(실행 버튼 '거래 30건과 함께 삭제', 파괴적 동작 스타일). (2)의 실행 버튼을 누르면 한 번 더 확인한다: '거래 30건이 영구 삭제되며 되돌릴 수 없습니다. 삭제할까요?'. 409 `CATEGORY_IN_USE`, 404 `CATEGORY_MOVE_TARGET_NOT_FOUND`를 받으면 message를 보이고 목록과 건수를 다시 불러와 처음부터 진행한다. 성공하면 목록을 갱신한다.

## 4. 거래 (인증 필요)
`LedgerResponse`(단건과 목록 항목이 같은 형태): `{ "id": 10, "type": "EXPENSE", "amount": 12000, "ledgerDate": "2026-12-01", "categoryId": 1, "categoryName": "식비", "categoryColor": "#F97316", "categoryIcon": "UTENSILS", "memo": "점심", "paymentMethod": "카드", "tags": [{ "id": 3, "name": "점심" }, { "id": 7, "name": "회사" }] }`(memo, paymentMethod는 null 가능. categoryColor·categoryIcon은 거래 카테고리의 color·icon. tags는 태그가 없으면 빈 배열, 이름 오름차순)

- 생성·수정 요청 `{ "type": "EXPENSE", "categoryId": 1, "amount": 12000, "ledgerDate": "2026-12-01", "memo": "점심", "paymentMethod": "카드", "tags": ["점심", "회사"] }`
  - type `@NotNull(message = "거래 유형을 선택해주세요.")`
  - categoryId `@NotNull(message = "카테고리를 선택해주세요.")`
  - amount `@NotNull(message = "금액을 입력해주세요.")` `@Min(value = 1, message = "금액은 0원보다 커야 합니다.")` `@Max(value = 10000000000L, message = "금액은 100억 원 이하로 입력해주세요.")`. 소수는 400.
  - ledgerDate `@NotNull(message = "거래일을 입력해주세요.")`, 범위는 `@AssertTrue` 메서드 `isLedgerDateInRange`(message "거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다."). 범위 안의 미래 날짜는 허용한다.
  - memo `@Size(max = 200, message = "메모는 {max}자 이하로 입력해주세요.")`, 선택.
  - paymentMethod: 문자열, 선택. `@Size(max = 30, message = "결제수단은 {max}자 이하로 입력해주세요.")`. 앞뒤 공백 제거, 빈 문자열은 null.
  - tags: 태그 이름 문자열 배열, 선택(없거나 null이면 빈 배열). 각 값은 NFC 정규화와 앞뒤 공백 제거 뒤 검사하고, 대소문자를 무시해 같은 값이 여러 번 있으면 처음 것만 남긴다(요청 DTO의 compact constructor). 그 뒤 `@Size(max = 10, message = "태그는 {max}개까지 입력할 수 있습니다.")`, 원소 `@NotBlank(message = "태그를 입력해주세요.")` `@Size(max = 20, message = "태그는 {max}자 이하로 입력해주세요.")` `@Pattern(regexp = "^[가-힣A-Za-z0-9]*$", message = "태그는 한글, 영문, 숫자만 입력할 수 있습니다.")`(빈 값은 `@NotBlank`만 오류를 낸다). 원소 오류의 field는 `tags[0]` 형식이다. 내 태그 중 같은 이름(대소문자 무시)이 있으면 그 태그를 붙이고, 없으면 새로 만들어 붙인다. 수정(PUT)은 태그 전체를 요청 값으로 바꾼다.
  - 서비스 검사: 카테고리를 categoryId와 내 회원 id로 찾는다. 없거나 다른 회원의 카테고리면 404 `CATEGORY_NOT_FOUND`. 카테고리 유형이 거래 유형과 다르면 400 `LEDGER_CATEGORY_TYPE_MISMATCH`.
- 입력 순서(FE): 상단 수입·지출 탭으로 유형 선택 → 카테고리(필수) → 금액·거래일과 선택 입력(메모·태그 등). 캘린더 page(/calendar)는 서버에서 `GET /api/categories`(type 없이)를 한 번 받아 캘린더 view를 거쳐 입력·수정 팝업 폼에 넘기고([FE 구조 규칙 3](../../cashnest-frontend/docs/structure/01-directory.md)), 폼은 팝업이 열릴 때와 탭을 바꿀 때 그 유형의 첫 카테고리(응답 순서의 첫 항목)를 자동 선택한다. 카테고리 선택 단계(팝업 안)는 열릴 때마다 `GET /api/categories?type=<탭 유형>`으로 목록을 받는다. 선택 단계에서 새 카테고리를 등록하면(`POST`, type은 탭 유형) 그 카테고리가 선택되고 폼 단계로 돌아간다. 선택 단계는 수정·삭제를 하지 않는다. 설정의 수입·지출 카테고리 관리 화면이 `GET ?type=`, `POST`, `PUT`, `DELETE`를 쓴다. 탭 유형의 카테고리가 0개면(여러 탭 동시 삭제 등) 폼은 카테고리를 비워 두고 선택 단계에서 등록하도록 안내한다(제출하면 categoryId 필수 오류). 거래 수정 팝업의 처음 값은 선택한 날짜 목록의 `LedgerResponse`다(카테고리·태그 포함, 따로 `GET /api/ledgers/{id}`를 부르지 않는다).
- 캘린더 화면(FE, /calendar): 월 표시는 `GET /api/statistics/daily-summary?yearMonth=`(§5), 선택한 날짜 목록은 `GET /api/ledgers?from=<그날>&to=<그날>&size=100`(기본 정렬). 640px 미만의 날짜 칸 점(그날 income > 0이면 수입 점, expense > 0이면 지출 점)과 하단 패널 머리의 그날 수입·지출 합계도 daily-summary의 그날 항목으로 그린다(항목이 없으면 점 없음, 0원). 날짜 목록 응답을 더해 합계를 만들지 않는다. 100건을 넘는 날은 다음 page를 이어 받는다. 거래 저장·수정·삭제 뒤에는 `router.refresh()`로 두 조회를 다시 받는다. `/`는 현재 `/calendar`로 임시(307) 리다이렉트하며 쿼리를 그대로 넘긴다([FE 구조 규칙 4](../../cashnest-frontend/docs/structure/01-directory.md)).
- `POST /api/ledgers`: 201 `LedgerResponse`. 오류: 400, 404 `CATEGORY_NOT_FOUND`, 401, 403.
- `GET /api/ledgers/{id}`: 200 `LedgerResponse`. 오류: 404 `LEDGER_NOT_FOUND`, 401.
- `PUT /api/ledgers/{id}`: 전체 교체(요청은 생성과 같다). 동시에 수정하면 마지막 저장이 남는다(버전 검사 없음). 200 `LedgerResponse`. 오류: 400, 404 `LEDGER_NOT_FOUND`·`CATEGORY_NOT_FOUND`, 401, 403.
- `DELETE /api/ledgers/{id}`: 204. 오류: 404 `LEDGER_NOT_FOUND`, 401, 403.
- `GET /api/ledgers`: 쿼리 `from`, `to`(YYYY-MM-DD, 선택, 양 끝 포함), `type`, `categoryId`, `tagId`(태그 하나. 다른 회원의 tagId면 결과 0건), `keyword`(메모 부분 일치, 대소문자 무시, 검색어의 %와 _도 와일드카드가 아닌 글자 그대로 찾는다, `@Size(max = 50, message = "검색어는 {max}자 이하로 입력해주세요.")`), `page`, `size`, `sort`. 정렬 허용 필드 `ledgerDate`, `amount`, 기본 `ledgerDate,desc`. from이 to보다 늦으면 400(field `dateRangeValid`, "시작일은 종료일보다 늦을 수 없습니다."). 다른 회원의 categoryId를 주면 결과 0건(200). 200 `PageResponse<LedgerResponse>`. 여러 조건을 함께 주면 모두 만족하는 거래만 반환한다(AND).
- 1차에는 결제수단으로 필터·정렬·통계를 하지 않는다. 키워드 검색 대상도 아니다(메모만). 태그는 `tagId` 필터로 찾고 keyword 대상이 아니다.
- `GET /api/tags?keyword=점`: 내 태그 중 거래에 1건 이상 붙은 것을 반환한다. keyword 선택(앞뒤 공백 제거, NFC, `@Size(max = 20, message = "검색어는 {max}자 이하로 입력해주세요.")`), 있으면 이름이 keyword로 시작하는 태그만(대소문자 무시). 최대 20개(아래의 같은 이름 태그를 포함한 개수), 마지막 사용 시각 내림차순, 같으면 id 오름차순. keyword가 있고 내 태그 중 이름이 keyword와 대소문자 무시로 같은 태그(거래에 1건 이상 붙은 것)가 있으면 그 태그를 순서와 관계없이 첫 항목에 넣고, 나머지 접두 일치 태그를 위 순서로 이어 최대 20개를 채운다. 같은 태그는 두 번 나오지 않는다. 같은 이름 판정은 keyword의 앞뒤 공백 제거·NFC 정규화 뒤 lower(name) 비교로, 태그 저장 때 같은 태그를 찾는 기준과 같다. 200 `{ "data": [{ "id": 3, "name": "점심", "usageCount": 12, "lastUsedAt": "2026-12-14T03:30:00Z" }] }`. 오류: 400, 401. 쿼리는 record로 받는다(BE 입력 검증 규칙 7).
- FE는 태그 입력 중(디바운스 300ms) 이 API로 기존 태그를 보여 준다. 입력값과 대소문자 무시로 같은 이름이 결과에 있으면 '새로 만들기'를 보이지 않고 그 태그('#점심 12건, 마지막 사용 12월 14일 12:30')를 고르게 한다. 거래 검색 화면의 태그 필터 입력도 같은 API를 쓴다.
- 태그를 만드는 API는 따로 없다. '새로 만들기'를 누르면 폼의 태그 목록에 이름이 들어가고, 거래를 저장할 때 tags로 함께 만들어진다.

## 5. 통계 (statistics 패키지, 조회 전용, 인증 필요)
- 공통 쿼리 `yearMonth`(YYYY-MM, 선택, 기본은 이번 달). 월 범위는 그 달 1일부터 말일까지(ledger_date 양 끝 포함). 전월은 `YearMonth.minusMonths(1)`(1월의 전월은 전년 12월). 쿼리 파라미터는 record로 묶어 `@Valid`로 검증한다(BE 입력 검증 규칙 7).
- `GET /api/statistics/monthly-summary` (STAT-01)
  `{ "data": { "yearMonth": "2026-12", "income": 3000000, "expense": 1700000, "balance": 1300000 } }`
  - income = INCOME 거래 합계, expense = EXPENSE 거래 합계(카테고리와 관계없음).
  - balance = income − expense. 음수가 될 수 있다.
  - 거래가 없으면 모두 0.
- `GET /api/statistics/category-expenses` (STAT-02)
  `{ "data": { "yearMonth": "2026-12", "totalExpense": 1700000, "items": [{ "categoryId": 1, "categoryName": "식비", "color": "#F97316", "icon": "UTENSILS", "amount": 400000, "ratio": 23.5 }] } }`
  - 카테고리는 거래에 지정된 카테고리(id) 기준으로 합산한다. items의 categoryId·categoryName은 그 카테고리의 현재 값이다. 이름이 같은 카테고리가 여럿이면 항목도 따로 나온다. AI 리포트는 이 통계 결과를 쓰므로 같은 기준을 따른다(회원마다 분류가 다를 수 있음: [요구사항 §8](./01-requirements.md)).
  - EXPENSE 거래 전체. totalExpense는 STAT-01의 expense와 같다. 금액이 0보다 큰 카테고리만, amount 내림차순, 같으면 categoryId 오름차순.
  - ratio = amount ÷ totalExpense × 100(HALF_UP 1자리). 반올림 때문에 합이 100이 아닐 수 있다. totalExpense가 0이면 items는 빈 배열.
  - color·icon은 그 카테고리의 현재 값이다. FE는 차트 색에 color를 쓴다.
- `GET /api/statistics/monthly-trend` (STAT-03). 쿼리 `months`(정수, 기본 6, `@Min(value = 6, message = "조회 기간은 {value}개월 이상이어야 합니다.")`, `@Max(value = 12, message = "조회 기간은 {value}개월 이하여야 합니다.")`)
  `{ "data": { "items": [{ "yearMonth": "2026-07", "income": 0, "expense": 0 }] } }`
  - income·expense의 정의는 STAT-01과 같다. 기준 월(yearMonth)을 포함한 최근 months개월을 오래된 달부터 보낸다. 거래가 없는 달도 0으로 포함한다.
- `GET /api/statistics/category-expense-changes` (STAT-04)
  `{ "data": { "yearMonth": "2026-12", "previousYearMonth": "2026-11", "items": [{ "categoryId": 1, "categoryName": "식비", "color": "#F97316", "icon": "UTENSILS", "currentAmount": 400000, "previousAmount": 300000, "diff": 100000, "changeRate": 33.3 }] } }`
  - 카테고리는 거래에 지정된 카테고리(id) 기준으로 합산한다. items의 categoryId·categoryName은 그 카테고리의 현재 값이다. 이름이 같은 카테고리가 여럿이면 항목도 따로 나온다. AI 리포트는 이 통계 결과를 쓰므로 같은 기준을 따른다(회원마다 분류가 다를 수 있음: [요구사항 §8](./01-requirements.md)).
  - EXPENSE 거래 전체. 두 달 중 한 달이라도 금액이 있는 카테고리를 넣는다.
  - diff = currentAmount − previousAmount.
  - changeRate = previousAmount > 0이면 diff ÷ previousAmount × 100(HALF_UP 1자리, 음수 가능, 이번 달 0원이면 −100.0), previousAmount = 0이면 null(FE는 '신규' 등으로 표시).
  - 정렬: diff의 절댓값 내림차순, 같으면 categoryId 오름차순.
  - color·icon은 그 카테고리의 현재 값이다. FE는 차트 색에 color를 쓴다.
- `GET /api/statistics/daily-summary` (TXN-06 캘린더 화면). 공통 쿼리 `yearMonth`만 받는다(범위 2000-01~2099-12, 밖이면 400 `INVALID_INPUT`. 형식 오류는 400 `INVALID_INPUT` details field `yearMonth` "형식이 올바르지 않습니다."). 필터 쿼리(type·categoryId 등)는 받지 않는다.
  `{ "data": { "yearMonth": "2026-12", "income": 3000000, "expense": 1700000, "items": [{ "date": "2026-12-01", "income": 0, "expense": 12000, "count": 1 }] } }`
  - income·expense의 정의는 STAT-01과 같다(월 합계는 monthly-summary와 같은 값).
  - items는 거래가 1건 이상 있는 날만 date 오름차순으로 보낸다. 거래 없는 날은 빠지고 FE가 빈 칸으로 그린다. count는 그날 거래 수다.
  - 내 거래만 집계한다. 오류: 400, 401. 쿼리는 record로 받는다(BE 입력 검증 규칙 7).

## 6. 오류 코드
| code | 상태 | message |
|---|---|---|
| INVALID_INPUT, BAD_REQUEST, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, METHOD_NOT_ALLOWED, INTERNAL_ERROR | [BE 예외 코드](../../cashnest-backend/docs/exception/02-exception-code.md)의 시스템 공통 값 | |
| AUTH_INVALID_CREDENTIALS | 401 | 이메일 또는 비밀번호가 올바르지 않습니다. |
| AUTH_REFRESH_INVALID | 401 | 로그인이 만료되었습니다. 다시 로그인해주세요. |
| USER_EMAIL_DUPLICATED | 409 | 이미 가입된 이메일입니다. |
| CATEGORY_NOT_FOUND | 404 | 카테고리를 찾을 수 없습니다. |
| CATEGORY_IN_USE | 409 | 이 카테고리를 쓰는 거래가 있습니다. 거래를 옮기거나 함께 삭제해주세요. |
| CATEGORY_LAST_IN_TYPE | 409 | 유형마다 카테고리가 하나 이상 있어야 합니다. |
| CATEGORY_MOVE_TARGET_NOT_FOUND | 404 | 거래를 옮길 카테고리를 찾을 수 없습니다. |
| CATEGORY_MOVE_TARGET_INVALID | 400 | 거래는 같은 유형의 다른 카테고리로만 옮길 수 있습니다. |
| LEDGER_NOT_FOUND | 404 | 거래를 찾을 수 없습니다. |
| LEDGER_CATEGORY_TYPE_MISMATCH | 400 | 거래 유형과 카테고리 유형이 다릅니다. |
| AI_USAGE_LIMIT_EXCEEDED | 429 | AI 사용 한도를 초과했습니다. |
| AI_UNAVAILABLE | 503 | AI 응답을 받지 못했습니다. 잠시 후 다시 시도해주세요. |

## 7. AI 공통 (ai 패키지, 인증 필요)
AI를 쓰는 모든 API(upload의 스캔, ai-report의 리포트 생성, ai-chat의 질문)에 적용한다. 기능 API는 각 topic이 이 절을 따라 추가한다.

- 기능 구분 `feature`(enum, 이 순서):

| feature | 기간 `period` | 기본 한도 | 세는 단위 |
|---|---|---|---|
| `UPLOAD_SCAN` | `DAY` | 20 | 업로드 요청 1회(파일 1개). 안에서 AI를 여러 번 불러도 1회. 제공 템플릿 엑셀/CSV는 중복 의심에 AI를 부를 때만 센다 |
| `REPORT` | `MONTH` | 5 | 리포트 생성 요청 1회 |
| `CHAT` | `DAY` | 30 | 챗봇 질문 1회 |

  - 한도는 설정값이다(위는 기본값, 요구사항 §8 #5). 기간은 BE `Clock`(Asia/Seoul) 기준으로 `DAY`는 그날 00:00, `MONTH`는 그달 1일 00:00에 새로 센다.
- 처리 순서(요구사항 §8 #10):
  1. 입력 검증(파일 형식·크기, 요청 본문 등). 실패하면 그 오류(400 등)로 응답하고 차감하지 않는다.
  2. 한도 확인과 1회 차감. 이번 기간 사용량이 한도에 닿았으면 AI를 부르지 않고 429 `AI_USAGE_LIMIT_EXCEEDED`.
  3. AI 호출과 결과 만들기(응답 변환, 필요한 저장까지). 결과를 완성하지 못하면 이유와 관계없이 차감을 취소한다. AI 쪽 실패는 503 `AI_UNAVAILABLE`, 그 밖의 오류는 그 오류의 원래 상태와 코드(예: 저장 실패 500 `INTERNAL_ERROR`)로 응답한다.
  4. 결과를 완성한 뒤에는 취소하지 않는다. 응답을 보내는 중에 사용자의 연결이 끊겨도 1회로 센다(서버는 사용자가 받았는지 확실히 알 수 없다).
  - 동시 요청: 남은 횟수보다 많은 요청이 동시에 오면 남은 횟수만 진행하고 나머지는 429다. 사용량 행을 동시에 처음 만드는 경우는 BE가 내부에서 처리하며 409로 응답하지 않는다.
- 503 `AI_UNAVAILABLE`: AI 응답 시간 초과, 제공자 오류(OpenAI의 4xx·5xx. OpenAI의 429와 입력이 너무 긴 컨텍스트 초과 포함), 출력 token 한도로 잘린 응답, 내용 필터·모델의 거부, 응답 형식 오류(정한 구조화 타입으로 바꿀 수 없음), 빈 결과. 잘린 응답은 일부 내용이 있어도 사용자에게 보내지 않는다. 모두 차감을 취소한다. 로컬 LLM을 쓸 때도 같으며, 로컬 LLM에 연결할 수 없거나 모델이 없는 경우도 제공자 오류다. details는 빈 배열이고 message에 제공자 이름·상태 코드·원문 등 내부 정보를 넣지 않는다. BE는 자동으로 다시 시도하지 않는다. 사용자가 다시 요청하면 새 요청으로 1회 차감한다.
- 빈 결과의 범위: '응답 본문이 없거나 공백인 경우'와 '구조화 타입으로 바꾼 결과가 비어 있는(null) 경우'만 빈 결과다. 이 경우는 503이며 차감을 취소한다. 구조화 결과 안의 목록이 0건인 경우(예: 거래가 없는 영수증 사진, 거래가 없는 텍스트 파일)는 빈 결과가 아니며, 정상(200과 빈 목록)으로 볼지 실패로 볼지는 그 기능 topic(upload)이 정해 이 계약에 적는다.
- 429 `AI_USAGE_LIMIT_EXCEEDED`: details는 빈 배열이다. 남은 횟수와 초기화 시각은 `GET /api/ai/usages`로 확인한다.
- 안내 문구(AI-09): "AI가 만든 참고 정보이며 재무 자문이 아닙니다." BE 응답에는 문구 필드를 넣지 않는다. FE는 공통 상수 하나를 두고 모든 AI 결과 화면에 같은 문구를 보인다(상수와 표시는 upload topic이 만든다).
- 로컬·테스트의 AI 응답(기본 설정 `mock`): 모의 구현이 입력과 관계없는 기능별 고정 예시를 돌려준다(요구사항 §7.2). 한도·차감·오류 응답은 실제 구현과 같다.

`GET /api/ai/usages` (AI-08): 내 기능별 이번 기간 사용량. 조회 전용이라 CSRF 대상이 아니다.
`{ "data": { "items": [{ "feature": "UPLOAD_SCAN", "period": "DAY", "limit": 20, "used": 3, "remaining": 17, "resetAt": "2026-12-27T15:00:00Z" }, { "feature": "REPORT", "period": "MONTH", "limit": 5, "used": 0, "remaining": 5, "resetAt": "2026-12-31T15:00:00Z" }, { "feature": "CHAT", "period": "DAY", "limit": 30, "used": 0, "remaining": 30, "resetAt": "2026-12-27T15:00:00Z" }] } }`(2026-12-27 Asia/Seoul 기준 예)
  - items는 모든 feature를 위 표의 순서로 보낸다. 이번 기간 기록이 없는 기능은 used 0이다.
  - limit = 현재 설정 한도, used = 이번 기간 사용량, remaining = max(limit − used, 0)(한도를 낮춰 used가 더 클 수 있다).
  - used에는 처리 중인 요청도 들어간다. 그 요청이 실패하면 다시 줄어든다. FE는 AI 요청이 끝난 뒤(성공·실패 모두) 이 API를 다시 불러 남은 횟수를 갱신한다. 남은 횟수가 처리 중인 요청으로 다 찼으면 새 요청은 429이며, 앞 요청이 실패한 뒤에는 다시 보낼 수 있다.
  - resetAt = 다음 기간이 시작하는 시각(Asia/Seoul 00:00)을 ISO-8601 UTC로 보낸 값(§1). FE가 Asia/Seoul로 바꿔 표시한다.
  - 내 사용량만 보낸다. 오류: 401.
