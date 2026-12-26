# dashboard 기획 (통계 API STAT-01~04, 통계 화면 `/statistics`, 메뉴)

- task: `dashboard` / 통합 브랜치: `develop-dashboard`(`develop` `02c39c5`에서 분기, 메인 세션)
- 상태: **확정판(2026-12-26)**. 사용자가 7절 Q1~Q7을 모두 추천안으로 확정했다("진행", 메인 세션 전달). 다음 호출 순서는 3절과 같다: CTO와 Design을 병렬로 호출하고, PL 1차(`design: none`)도 분기 뒤 병렬로 시작한다. PL 2차(`design: dashboard`)는 시안 채택과 차트 패키지 승인 뒤에 시작한다.
- 기준 커밋: `develop` `02c39c5`(auth → category → ledger 병합 완료, 하네스 공통 `.claude` 적용)
- 기준 문서: `docs/project/01-requirements.md`(STAT-01~04, §6 '통계' 행, §7.1, §8 #9·#12), `03-api-contract.md`(§1 공통(연월 범위·금액·비율·Clock), §5 통계 73~95행), `04-data-model.md`(`ledgers` 인덱스 `idx_ledgers_user_id_date`), FE `01-stack-and-structure.md`(§1 차트 Recharts, 라이브러리 도입 절차, 고른 버전 표), FE `component/01-server-client.md`(규칙 5 차트는 Client Component, 예 `features/statistics/components/CategoryChart.view.tsx`), FE `structure/01-directory.md`(175행 `/calendar`·`/` redirect), BE `01-stack-and-structure.md` 74행(`statistics/` 조회 전용).
- 이전 결정(ledger 기획 `docs/reports/pm/2026-12-17-ledger.md` 7.1 CAL): D1 메뉴는 캘린더·통계·설정, 통계 주소 `/statistics`. F1 통계 영역의 화면 구성은 dashboard topic에서 정한다. Q10 임시 메뉴에 '통계'는 dashboard topic에서 추가하고, 메뉴 본 디자인(헤더·하단 탭)도 dashboard topic에서 정한다.

## 0. 현재 상태 (develop `02c39c5`, 2026-12-26 확인)

- BE `com.cashnest.statistics`: `StatisticsController`, `StatisticsService`, `DailySummaryQuery`(`yearMonth` `@Pattern ^20\d{2}-(0[1-9]|1[0-2])$`), `DailySummaryResponse`, `DailySummaryQueryRepository(Impl)`, 테스트 `DailySummaryApiTest`·`DailySummaryDefaultMonthApiTest`·`DailySummaryTestSupport`. 이 중 daily-summary만 구현돼 있다. STAT-01~04 API 4개는 아직 없다.
- FE: `app/(main)/`에는 `calendar`, `ledgers`, `settings`만 있다. `features/statistics`는 없다. 헤더 `features/user/components/MainHeader.view.tsx`는 임시 메뉴(캘린더·설정)를 쓴다.
- 차트: FE 스택 문서 §1 표에 'Recharts(Client Component)'가 있으나 `package.json`에 없고 '고른 버전' 표에도 버전이 없다. 설치에는 CTO의 버전 확인과 사용자 승인이 필요하다(3절).
- DB: 새 마이그레이션이 필요 없다. 월 집계는 `idx_ledgers_user_id_date (user_id, ledger_date DESC, id DESC)`를 쓴다.
- 로컬 실행 환경(2026-12-26, 사용자 지시): 이 PC에서 다른 프로젝트 컨테이너가 127.0.0.1의 8080·3000 포트를 쓰고 있다. CashNest는 실행 인자로 포트만 바꿔 실행한다(5.1).
- 이 태스크와 관계없는 열린 항목(범위에 넣지 않음, 8절)
  - ledger 1·2차 리뷰 권장 사항(`docs/reports/pl/2026-12-22-ledger-2.md` §12): 사용자 결정 대기
  - CTO 제안 `commit-signature-guard-quoted-values-r2`: `decision.json` 없음, 사용자 결정 대기

## 1. 무엇을·왜

- 무엇을
  - BE `statistics` 패키지에 계약 §5의 STAT-01~04 API 4개를 추가한다: `monthly-summary`, `category-expenses`, `monthly-trend`, `category-expense-changes`.
  - FE에 통계 화면 `/statistics`(`app/(main)/statistics/page.tsx`, `features/statistics`)를 만든다. 화면에는 기준 월 이동, 월 요약, 카테고리별 지출 비중(도넛), 월별 추이(막대, 6·12개월 전환), 전월 대비 카테고리 증감이 들어간다. 카테고리 항목을 누르면 거래 검색으로 이동한다. 배치와 외형은 Design 라운드 `dashboard`의 채택안을 따른다.
  - 메뉴: 메뉴 본 디자인을 정한다(데스크톱 헤더와 640px 미만 표현, Q1 (A)). 메뉴는 캘린더·통계·설정이다. 통계 화면은 메뉴로만 들어가고 로그인 후 첫 화면은 `/calendar` 그대로다(Q7 (A)).
- 왜: 요구사항 §7.1 1차 구현 범위의 마지막 topic이다(project-setup → auth → category → ledger → **dashboard**). 핵심 가치 '한눈에 보는 통계'(§1.2)와 MVP '기본 통계 대시보드'(§7)를 채운다. 이 집계 결과는 2차 AI 리포트의 입력 기준이 된다(계약 §5 81·90행).

## 2. 요구사항과 수용 기준

공통 조건: 모든 API는 인증이 필요하다(쿠키가 없으면 401 `UNAUTHORIZED`). 조회 전용이라 CSRF 대상이 아니다. 성공 응답은 `{ data }`다. 내 거래만 집계한다. 금액은 `long`이고 JSON 숫자로 보낸다. 비율은 `BigDecimal` HALF_UP으로 소수 첫째 자리까지 계산한다. '이번 달'은 BE `Clock`(Asia/Seoul) 기준이다. `yearMonth` 검증은 daily-summary와 같다: 형식 오류이면 400 `INVALID_INPUT`이고 details의 field는 `yearMonth`, 문구는 "형식이 올바르지 않습니다."이다. 2000-01~2099-12 범위 밖도 400이고, 경계값은 허용한다. 쿼리는 record로 받는다(BE 검증 규칙 7). **금액 계산과 데이터 소유권은 필수 리뷰 대상이다**(docs/README 필수 리뷰 대상). 따라서 테스트를 구현보다 먼저 쓴다.

### 2.1 BE 월 요약 `GET /api/statistics/monthly-summary` (STAT-01, 계약 §5 74~78행)
| # | 수용 기준 |
|---|---|
| S1 | 200 `{ yearMonth, income, expense, balance }`. income은 INCOME 합계, expense는 EXPENSE 합계(카테고리와 무관), balance는 income − expense(음수 가능). 거래가 없으면 0·0·0 |
| S2 | 월 범위는 1일~말일(양 끝 포함)이다. 전월 말일·다음 달 1일 거래는 들어가지 않는다. 2월 말일과 윤년 2028-02-29를 테스트한다. 다른 회원 거래는 제외한다 |
| S3 | 같은 데이터에서 income·expense가 daily-summary의 월 income·expense와 같다(테스트로 단언) |
| S4 | `yearMonth` 생략 시 Clock 기준 이번 달(시각 고정 테스트, 기존 `DailySummaryDefaultMonthApiTest` 방식) |

### 2.2 BE 카테고리별 지출 `GET /api/statistics/category-expenses` (STAT-02, 계약 §5 79~84행)
| # | 수용 기준 |
|---|---|
| C1 | 200 `{ yearMonth, totalExpense, items[{ categoryId, categoryName, color, icon, amount, ratio }] }`. EXPENSE만 거래의 categoryId 기준으로 합산한다. name·color·icon은 카테고리의 현재 값이다(이름을 바꾼 뒤 조회하면 새 이름이 나오는지 테스트) |
| C2 | totalExpense는 monthly-summary의 expense와 같다. 금액이 0보다 큰 카테고리만 넣는다. 정렬은 amount 내림차순, 같으면 categoryId 오름차순이다 |
| C3 | ratio는 amount ÷ totalExpense × 100이다(HALF_UP 1자리). 경계 테스트: 1/3 → 33.3, 2/3 → 66.7, 1/6 → 16.7, 합이 100이 아닌 경우. totalExpense가 0이면 `items: []` |
| C4 | 이름이 같은 카테고리 두 개는 항목도 따로 나온다(요구사항 §8 #12). 다른 회원 거래·카테고리는 제외한다 |

### 2.3 BE 월별 추이 `GET /api/statistics/monthly-trend` (STAT-03, 계약 §5 85~87행)
| # | 수용 기준 |
|---|---|
| R1 | 200 `{ items[{ yearMonth, income, expense }] }`. 기준 월(`yearMonth`, 기본 이번 달)을 포함한 최근 months개월을 오래된 달부터 보낸다. 거래 없는 달도 0으로 넣는다(항목 수 = months). 연도 경계(2026-02 기준 6개월 → 2025-09~2026-02)를 테스트한다 |
| R2 | `months`: 기본 6, 허용 6~12. 5·13이면 400 `INVALID_INPUT`이고 문구는 "조회 기간은 6개월 이상이어야 합니다."·"조회 기간은 12개월 이하여야 합니다."(field `months`). 숫자가 아니면 400 `INVALID_INPUT`, field `months`, "형식이 올바르지 않습니다." |
| R3 | 각 달 값은 같은 데이터의 monthly-summary와 같다(테스트로 단언) |
| R4 | **(Q6 (A) 확정)** 기준 월이 2000년 초여서 범위가 1999년으로 넘어가면 그 달도 items에 넣고 income·expense를 0으로 보낸다. 400으로 거부하지 않고 계약 문서도 바꾸지 않는다. PL이 필수 테스트로 고정한다: `yearMonth=2000-03&months=6`이면 `1999-10`~`2000-03` 6개 항목이 오래된 달부터 나오고, 1999년 달은 0이다. `yearMonth=2000-01&months=12`이면 `1999-02`~`2000-01`이다. 결과를 PL 보고에 적는다 |
| R5 | 집계는 쿼리 한 번으로 하고 달마다 쿼리를 반복하지 않는다. native query는 쓰지 않는다(Repository 규칙). 월 단위 group by 방식(일별 group by 뒤 Java에서 월로 합산, QueryDSL template 등)은 PL이 정해 보고한다. template도 native에 해당하는지 판단이 서지 않으면 PL → CTO |

### 2.4 BE 전월 대비 카테고리 증감 `GET /api/statistics/category-expense-changes` (STAT-04, 계약 §5 88~95행)
| # | 수용 기준 |
|---|---|
| D1 | 200 `{ yearMonth, previousYearMonth, items[{ categoryId, categoryName, color, icon, currentAmount, previousAmount, diff, changeRate }] }`. 전월은 `minusMonths(1)`이다(2026-01 → 2025-12 테스트) |
| D2 | EXPENSE만 대상이다. 두 달 중 한 달이라도 금액이 있는 카테고리를 넣는다. diff는 current − previous이다 |
| D3 | changeRate: previous > 0이면 diff ÷ previous × 100(HALF_UP 1자리, 음수 가능). current = 0이면 −100.0. previous = 0이면 `null`(JSON에 null로 나가는지 단언) |
| D4 | 정렬은 \|diff\| 내림차순, 같으면 categoryId 오름차순이다(양수·음수 diff가 절댓값이 같을 때를 테스트) |
| D5 | **(Q6 (A) 확정)** `yearMonth=2000-01`이면 200이고 `previousYearMonth`는 `"1999-12"`, 전월 금액은 0이다. 따라서 이번 달 금액이 있는 카테고리의 changeRate는 null이다. PL이 테스트로 고정한다 |

### 2.5 BE 공통
| # | 수용 기준 |
|---|---|
| B1 | `statistics`는 ledger·category의 Entity(Q-class)를 읽기만 한다. ledger·category는 statistics를 import하지 않는다(grep). 새 오류 코드·새 테이블·마이그레이션은 없다 |
| B2 | 4개 API 모두 401 요청 테스트를 둔다(보안 필터 적용 MockMvc + Testcontainers). 계약에 없는 쿼리·필드는 만들지 않는다 |
| B3 | controller Swagger 설명·DTO `@Schema`·Javadoc을 한글로 쓴다(BE `api/02-swagger.md`, `comment/01-javadoc.md`) |
| B4 | 일반 조회 500ms 이내(비기능). 로컬에서 각 API 응답 시간을 PL 보고에 남긴다(측정값, 부하 시험 아님) |

### 2.6 FE 통계 화면 `/statistics` (요구사항 §6 '통계', Design `dashboard` 채택안)
| # | 수용 기준 |
|---|---|
| V1 | `app/(main)/statistics/page.tsx`(Server Component)가 URL의 기준 월(V11)과 추이 기간(V12)으로 STAT-01~04를 서버에서 병렬 조회한다(`Promise.all`, FE 서버 조회 규칙). 결과는 `features/statistics`의 view에 props로 넘긴다. `loading.tsx`·`error.tsx`를 둔다. FE는 `yearMonth`를 항상 명시해 보낸다(이번 달은 Asia/Seoul 기준) |
| V2 | 월 요약: 수입·지출·잔액(잔액은 BE balance를 그대로 쓴다. 음수일 때 부호와 색). 금액 표기는 캘린더와 같은 형식(천 단위 구분, 원) |
| V3 | 카테고리 비중: 도넛 차트. 조각 색은 응답 `color`, 범례·목록에 `CategoryIconView` + 이름 + 금액 + ratio%. ratio는 BE 값을 그대로 쓰고 FE에서 다시 계산하지 않는다. `items: []`이면 빈 상태 안내 |
| V4 | 월별 추이: 수입·지출 막대(또는 채택안의 형태). 기준 월을 포함한 months개월. 0원인 달도 축에 나온다 |
| V5 | 전월 대비 증감: 항목마다 카테고리, 이번 달·전월 금액, diff(증가·감소 부호와 색), changeRate%. `null`은 '신규'로 표시한다(계약 §5 93행). current 0원(−100.0%)도 표시한다 |
| V6 | 차트는 Client Component(`'use client'`)로 만들고 데이터 조회는 page에서 한다(FE 서버 컴포넌트 규칙 5). 차트 데이터 변환(응답 → 차트 입력, 금액·비율·'신규' 표기)은 순수 함수로 분리해 Vitest로 검증한다 |
| V7 | 접근성: 차트만으로 정보를 전하지 않는다. 같은 값을 목록·표·숨김 텍스트로도 읽을 수 있다. 색만으로 증감을 구분하지 않고 부호나 문구를 함께 쓴다 |
| V8 | 거래가 전혀 없는 회원은 4개 영역 모두 빈 상태(0원·안내)로 보이고 오류 화면이 나오지 않는다 |
| V9 | 데스크톱(1440×900)과 640px 미만에서 채택안 배치를 따른다. 차트가 영역을 넘치지 않고 렌더된다(서버 렌더·하이드레이션 경고 없음) |
| V10 | **(Q5 (A) 확정)** 카테고리 비중·증감 항목에서 거래 검색으로 이동한다: `/ledgers?type=EXPENSE&categoryId=<id>&from=<기준 월 1일>&to=<기준 월 말일>`. 증감 목록에서 이동할 때도 기준 월(이번 달) 범위를 쓴다. 쿼리 이름은 거래 검색 화면의 기존 URL 조건 변환 함수와 같아야 한다(PA3가 확인). URL 계산은 순수 함수로 두고 Vitest로 확인한다(말일·윤년 포함) |
| V11 | **(Q3 (A) 확정)** 기준 월: 이전·다음 달 이동, URL `?month=YYYY-MM`(캘린더와 같은 이름). `month`가 없거나 잘못되면(형식 오류, 2000-01~2099-12 범위 밖) 이번 달(Asia/Seoul)로 처리하고 오류 화면을 내지 않는다. 2000-01·2099-12에서는 범위 밖으로 가는 버튼을 비활성화한다. 파싱·이동 함수는 Vitest로 확인한다(1월↔12월, 경계) |
| V12 | **(Q4 (B) 확정)** 추이 기간 6·12개월 전환, URL `months`(기본 6, 허용 값은 6·12. 그 밖의 값은 6으로 처리). 월을 이동해도 `months`를 유지하고, 기간을 바꿔도 `month`를 유지한다. 전환 버튼은 현재 선택 상태를 보조기기에 전달한다 |

### 2.7 FE 메뉴 (Q1 (A)·Q7 (A) 확정)
| # | 수용 기준 |
|---|---|
| N1 | 메뉴는 캘린더(`/calendar`)·통계(`/statistics`)·설정(`/settings`)이다(D1). 현재 위치의 메뉴는 `aria-current="page"`로 표시한다(하위 경로 `/settings/categories/*`는 설정, `/ledgers`는 캘린더에서 들어가므로 표시 기준은 채택안·PL 결정에 따른다) |
| N2 | 메뉴 본 디자인을 채택안대로 만든다. 대상은 데스크톱 헤더와 640px 미만의 표현(하단 탭 등)이다. 캘린더 모바일 FAB·하단 패널, 거래 입력 바텀시트와 겹치거나 가리지 않아야 한다(사용자 검수). `MainHeader.view.tsx`의 임시 주석을 정리한다 |
| N3 | 통계 화면은 메뉴로만 들어간다. 로그인 후 첫 화면 `/calendar`, `/` → `/calendar` redirect, 캘린더 화면 배치(ledger-calendar B안)는 바꾸지 않는다 |

### 2.8 범위·구조
- G1: 계약에 없는 API·필드·오류 코드를 만들지 않는다. 바꿀 필요가 생기면 멈추고 PL → CTO로 올린다.
- G2: `package.json`·lock에는 CTO 검증을 거쳐 사용자가 승인한 Recharts 버전 하나만 추가한다(Q2 (A)). `build.gradle.kts`에는 새 의존성이 없다. 마이그레이션 V5 이상도 없다.
- G3: 보호 경로 변경은 CTO 제안 → 사용자 승인으로 반영된 것만 들어간다(FE 버전 표 등). PL은 병합 전에 `git diff`를 확인한다.
- G4: `/calendar`·`/ledgers`·`/settings`의 기존 동작이 바뀌지 않는다(메뉴 변경 외). 기존 테스트는 그대로 통과한다.
- G5: 저장소 설정 파일(`application*.yml`, `next.config.ts`, `package.json` scripts, `.env*`, `docker-compose.yml`)을 로컬 포트 때문에 바꾸지 않는다(5.1).

### 2.9 실행 확인과 사용자 검수
- PL 로컬 실행: 5.1의 포트로 메인 작업 폴더에서 실행한다. 계정은 `admin@cashnest.local`이고 HTTP 요청에 쿠키를 포함한다. DB 볼륨이 새로 만들어졌으므로 아래 거래를 먼저 만든다(POST에는 CSRF 헤더 포함): 이번 달·전월·6개월 전에 수입·지출을 섞고, 이름이 같은 카테고리 2개와 전월에만 쓴 카테고리를 넣는다. 확인할 항목:
  - 4개 API를 호출하고 수용 기준대로 나오는지(합계 일치, ratio, '신규' null, 정렬)
  - `months=5`·`13`·`abc`, `yearMonth=2100-01`·`2026-13`이 400인지
  - `yearMonth=2000-03&months=6`, `category-expense-changes?yearMonth=2000-01`이 200인지(Q6)
  - 다른 회원 거래가 빠지는지
  - FE rewrites(3001 → 8081)를 거쳐 `/statistics`가 렌더되는지
- 사용자 브라우저 검수: `http://127.0.0.1:3001`에서 채택 시안 PNG와 비교한다. 데스크톱과 모바일에서 확인할 항목:
  - 4개 영역, 빈 상태, 잔액 음수
  - 월 이동과 URL `month` 유지·잘못된 값 처리(V11), 6·12개월 전환(V12)
  - 카테고리 → 거래 검색 이동(V10)
  - 메뉴 본 디자인과 기존 화면이 겹치지 않는지(N2), 첫 화면이 `/calendar`인지(N3)

## 3. 스텝 판단

| 스텝 | 실행 | 사유 |
|---|---|---|
| Design | **실행** | 새 화면 `/statistics`(차트 4종 배치·정보 위계·빈 상태·모바일)와 메뉴 본 디자인(Q1 (A))이 있다. 라운드 이름은 `dashboard`, 3안 이상. 팔레트·타이포·헤더 톤(`auth-r2`·`category-r2`·`ledger-calendar` B안)과 `CategoryIconView` 칩은 재사용한다. 결정 사항은 모두 확정됐으므로 바로 호출한다 |
| CTO | **실행** | Q2 (A): Recharts는 스택 표에 있지만 설치·버전 고정은 아직이다. CTO가 확인할 항목: React 19.3.1·Next 16.4.6과의 호환성, 서버 렌더·`ResponsiveContainer` 하이드레이션 동작, 번들 영향, 버전. 'FE 고른 버전' 표(보호 문서 `cashnest-frontend/docs/01-stack-and-structure.md`) 반영은 제안 → 사용자 승인을 거친다. FE 구조 문서 트리에 `(main)/statistics/` 행을 추가하는 제안도 할 수 있다(선택). Q6 (A)로 계약 보충은 필요 없다 |
| PL | **실행** | BE API 4개, FE 화면·메뉴 구현. 금액 계산·데이터 소유권은 필수 리뷰 대상이다 |
| Reviewer | **실행** | 항상 실행한다. 메인 세션이 통합을 마친 최종본에 호출한다. 통계 계산식(계약 §5), 소유권, 차트 접근성, 디자인 일치를 본다 |

- **다음 호출 순서(메인 세션)**
  1. `develop`(`02c39c5`)에서 `develop-dashboard` 분기
  2. 병렬: **CTO**(Recharts 검증·버전 제안, 선택 시 FE 구조 트리 행), **Design** `dashboard`(6절 범위), **PL 1차**(`task: dashboard`, `design: none`: PA1·PA2 BE, PA3 FE 기반)
  3. 사용자: CTO 제안 승인·반려(🕓 승인 대기면 PA4만 멈춤), 시안 채택(🕓 채택 대기면 PA4·PA5만 멈춤. 메인 세션이 `selection.json` 기록)
  4. **PL 2차**(`design: dashboard`, 수정 라운드를 거치면 채택 라운드 폴더명): PA4 화면, PA5 메뉴
  5. 통합·로컬 실행 확인(2.9) → **Reviewer** → 사용자 최종 검수·`develop` 병합
- PL 지시서 Design 표기: BE(PA1·PA2)와 FE 기반(PA3)은 `design: none`, 화면·메뉴(PA4·PA5)는 `design: dashboard`.

## 4. 태스크 목록

| # | 태스크 | 의존 | 상태 |
|---|---|---|---|
| T0 | 사용자 기획 확인(7절 Q1~Q7) | - | **완료**(2026-12-26, 전부 추천안) |
| T1 | `develop`에서 `develop-dashboard` 분기(메인 세션) | T0 | 대기 |
| T2 | CTO: Recharts 검증·버전 제안(+ FE 구조 트리 행, 선택) | T0 | 대기 |
| T3 | 사용자: CTO 제안 승인·반려 → 승인분 문서 반영 | T2 | 대기 |
| T4 | Design `dashboard`: 통계 화면(데스크톱·모바일·빈 상태) + 메뉴 본 디자인 3안 이상 | T0 | 대기 |
| T5 | 사용자 시안 채택(`dashboard/selection.json`은 메인 세션이 기록) | T4 | 대기 |
| T6 | PL 1차(`design: none`): BE PA1·PA2, FE 기반 PA3 | T1 | 대기 |
| T7 | PL 2차(`design: dashboard`): 화면 PA4, 메뉴 PA5 | T3(PA4만), T5, T6(PA3 병합) | 대기 |
| T8 | 통합·로컬 실행 확인(2.9), Reviewer | T6, T7 | 대기 |
| T9 | 사용자 최종 검수 → 사용자가 `develop-dashboard` → `develop` 병합 | T8 | 대기 |

## 5. PL 전달 기획 (작업 분리안, 확정은 PL)

| 단위 | 범위 | 의존 | test-first | design | 비고 |
|---|---|---|---|---|---|
| PA1 (BE) | monthly-summary, monthly-trend: 쿼리 record(`yearMonth`, `months` 6~12), 응답 dto, service, QueryDSL 집계 | `develop-dashboard` 분기 | `test` | none | S1~S4, R1~R5(R4 1999년 경계 필수 테스트). 금액 계산 필수 리뷰 대상 |
| PA2 (BE) | category-expenses, category-expense-changes: 카테고리 join 집계, ratio·changeRate `BigDecimal` HALF_UP, 정렬 | `develop-dashboard` 분기, PA1과 병렬 | `test` | none | C1~C4, D1~D5(D5 2000-01 필수 테스트). 소유권(다른 회원 카테고리·거래 제외) |
| PA3 (FE 기반) | `features/statistics/{api,types,lib}`: 서버 조회 함수 4개, 통계 URL(`month`·`months`) 파싱·이동, 차트 데이터 변환·표기 함수('신규', 부호, 비율), 거래 검색 이동 URL 함수 | 분기, BE와 병렬 | `integrated` | none | V1·V5·V6·V10~V12 로직. 차트 패키지는 쓰지 않는다 |
| PA4 (FE 화면) | `app/(main)/statistics/{page,loading,error}.tsx`, 월 이동·요약·도넛·추이(6·12 전환)·증감 view(차트 Client Component), 빈 상태, 카테고리 이동 링크 | PA3 병합, CTO 차트 패키지 승인·반영, 시안 채택 | `integrated` | dashboard | V1~V12. 승인된 패키지만 설치(G2) |
| PA5 (FE 메뉴) | 메뉴 본 디자인: `MainHeader.view.tsx`(또는 채택안에 따른 메뉴 view), 640px 미만 표현, `aria-current` | 시안 채택 | `integrated` | dashboard | N1~N3. PA4와 파일 겹침 없음 → 병렬. 캘린더의 FAB·하단 패널과 겹침 확인. `(main)/layout.tsx` 수정이 필요하면 PA5가 소유 |

- 공유 파일 소유
  - `StatisticsController`·`StatisticsService`는 PA1·PA2가 함께 고친다. PL은 controller·service를 API별로 나누거나, 한 PA가 소유하고 다른 PA는 병합 뒤 이어 붙이게 한다. PL이 정해 지시서에 적는다.
  - 기존 daily-summary 파일은 동작을 바꾸지 않는다.
  - `package.json`·lock은 PA4만 고친다(승인된 Recharts 버전 1개).
  - 캘린더 화면(`features/ledger` 화면 파일)은 고치지 않는다. 메뉴 때문에 고쳐야 하면 PA5가 멈추고 PL에 보고한다.
- 고려점
  - 추이 12개월 집계는 월 group by가 필요하다. 일별 group by 결과를 Java에서 월로 합치면 `idx_ledgers_user_id_date`를 쓰고 native도 피할 수 있다(PL 판단). 1999년 달(R4)은 빈 달 채우기 로직으로 0이 되게 한다.
  - 카테고리 집계는 `ledgers` ↔ `categories`를 복합 키 `(category_id, user_id)` 조건으로 join한다. 두 쪽 모두 user 조건을 건다.
  - Recharts는 브라우저 크기 측정(`ResponsiveContainer`)으로 서버 렌더 결과와 처음 렌더가 다를 수 있다. CTO 검증 결과대로 처리한다(V9).
  - 차트 색은 카테고리 `color`(HEX) 그대로 쓴다. 밝은 색 조각의 대비는 범례·목록 텍스트로 보완한다(V7).

### 5.1 로컬 실행 환경 (2026-12-26 사용자 지시, PL·PA·Reviewer 전달)
- 이 PC에서는 다른 프로젝트 컨테이너가 127.0.0.1:8080·3000을 쓰고 있다. CashNest는 아래 포트로 실행한다.
  - DB: 컨테이너 `cashnest-postgres`, 127.0.0.1:5433에서 healthy다. 볼륨을 새로 만들어 비어 있다. BE를 기동하면 Flyway 마이그레이션과 테스트 계정(`admin@cashnest.local`) 생성이 진행된다. 거래 데이터는 2.9의 순서로 직접 만든다.
  - BE: `local` 프로파일, 실행 인자 `--server.port=8081`.
  - FE: `next dev -H 127.0.0.1 -p 3001`, 환경변수 `BE_INTERNAL_URL=http://127.0.0.1:8081`. 빌드 확인도 같은 값으로 한다: `BE_INTERNAL_URL=http://127.0.0.1:8081 npm run build`. rewrites 대상은 빌드에 기록되므로 빌드와 실행에 같은 값을 쓴다.
- 저장소 설정 파일은 바꾸지 않고 실행 인자·환경변수로만 바꾼다(G5). `.env.local`의 기존 값(8080)도 고치지 않는다. 명령에서 환경변수로 덮어쓴다.
- PL 보고에 쓴 포트와 명령을 기록한다. 8080·3000에 떠 있는 다른 프로젝트 컨테이너는 건드리지 않는다.
- Testcontainers 기반 BE 테스트는 자체 DB 컨테이너를 쓴다. 5433 DB와 무관하다.

## 6. 디자인 요청 범위 (Design `dashboard`)
- 화면: `/statistics` 데스크톱(1440×900)과 640px 미만, 상태별로 그린다: 일반, 거래 0건, 잔액 음수, 증감 '신규'·−100%.
- 요소:
  - 기준 월 이동(‹ 2026년 12월 ›, 경계 비활성)
  - 월 요약 3칸
  - 카테고리 도넛 + 범례·목록(항목에서 거래 검색 이동)
  - 월별 추이 + 6·12개월 전환
  - 전월 대비 증감 목록(막대 등, 항목에서 거래 검색 이동)
  - 메뉴 본 디자인: 캘린더·통계·설정, 데스크톱 헤더와 모바일 표현. 캘린더 화면(ledger-calendar B안)의 모바일 FAB·하단 패널과 함께 쓸 때를 보여 준다
- 제약:
  - 새 라이브러리를 가정하지 않는다. 차트 외형은 Recharts로 만들 수 있는 범위로 한다.
  - 계약 필드만 쓴다. 예를 들어 추이에 잔액선을 그리려면 FE 계산이 필요하므로 넣지 않는다(계약 §1 '계산은 BE').
  - 통계 진입은 메뉴만이다. 캘린더 화면에 링크를 추가하지 않는다(Q7 (A)).

## 7. 사용자 결정

### 7.1 결정됨 (2026-12-26, 사용자 "진행" = 전부 추천안, 메인 세션 전달)
| # | 질문 | 결정 | 반영 |
|---|---|---|---|
| Q1 | 메뉴 본 디자인의 범위 | **(A)** 이번 topic의 Design에서 메뉴 본 디자인(데스크톱 헤더 + 모바일 표현)까지 정한다 | N1·N2, 6절, PA5 |
| Q2 | 차트 라이브러리 | **(A)** Recharts. CTO가 버전·React 19/Next 16 호환·서버 렌더를 검증하고, 버전 표 반영을 사용자가 승인한 뒤 설치한다 | G2, 3절 CTO, PA4 의존 |
| Q3 | 기준 월 선택 | **(A)** 이전·다음 달 이동, URL `?month=YYYY-MM`, 잘못된 값은 이번 달, 범위 2000-01~2099-12 | V11 |
| Q4 | 월별 추이 기간 | **(B)** 6·12개월 전환(URL `months`) | V4·V12 |
| Q5 | 카테고리 항목 → 거래 검색 이동 | **(A)** 넣는다: `/ledgers?type=EXPENSE&categoryId=&from=&to=` | V10 |
| Q6 | 기준 월이 2000년 초여서 추이·전월이 1999년으로 갈 때 | **(A)** 계약 문구대로 1999년 달도 넣고 0으로 보낸다. 계약 변경 없음. PL이 테스트로 고정·보고 | R4·D5 |
| Q7 | 통계 화면 진입 위치 | **(A)** 메뉴로만 진입. 첫 화면은 `/calendar` 유지 | N3 |

- 추가 사용자 지시(로컬 실행 포트): BE 8081, FE 3001, `BE_INTERNAL_URL=http://127.0.0.1:8081`. 설정 파일 변경 없이 실행 인자로만 바꾼다 → 5.1, G5.

## 8. 범위 밖
- STAT-05~07(P1), 최신 AI 리포트 요약(§7.1 1차 제외), AI 전체, 예산·목표.
- 통계 필터(유형·태그·결제수단별 통계), 기간 직접 지정, 통계 내보내기, 추이의 잔액선(계약에 없음), 추이 기간 6·12 외의 값 선택.
- 로그인 후 첫 화면 변경, `/` redirect 변경, 캘린더 화면의 통계 링크(Q7 (A)).
- 계약 §5 1999년 경계 문구 보충(Q6 (A)로 하지 않음).
- 로컬 포트를 위한 저장소 설정 변경(5.1).
- ledger 1·2차 리뷰 권장 사항(`docs/reports/pl/2026-12-22-ledger-2.md` §12): 사용자 결정 대기 상태로 둔다. 같은 파일을 고칠 일이 생겨도 이 topic에서 처리하지 않는다.
- CTO 제안 `commit-signature-guard-quoted-values-r2`(하네스, 결정 대기): 이 topic과 관계없다.
- `develop` 병합과 push(사용자 몫). 보호 문서를 직접 수정하지 않는다(CTO 제안 → 사용자 승인).

## 9. 위험
- R1 Recharts와 React 19.3 / Next 16.4의 호환 문제나 하이드레이션 경고 → CTO 검증. 실패하면 사용자에게 차트 방식(SVG·CSS 직접 구현)을 다시 묻는다.
- R2 카테고리 색이 밝거나 서로 비슷하면 도넛 조각을 구분하기 어렵다 → 범례·목록 텍스트로 보완(V7). 색 자동 보정은 범위 밖이다.
- R3 이름이 같은 카테고리가 따로 나와 헷갈릴 수 있다 → 계약대로의 동작이다(§8 #12, 위험 감수 결정). 검수 안내에 적는다.
- R4 PA1·PA2의 controller·service 충돌 → PL이 소유를 정한다(5절).
- R5 메뉴 모바일 표현(하단 탭 등)이 캘린더 FAB·하단 패널과 겹칠 수 있다 → Design 시안에서 함께 보여 주고 사용자 검수(N2).
- R6 `.env.local`(8080)과 실행 포트(8081)가 달라 빌드·실행 값이 엇갈릴 수 있다 → 빌드와 실행 모두 명령에서 `BE_INTERNAL_URL`을 준다(5.1).

## 10. 시간·대기 기록
| 항목 | 내용 |
|---|---|
| 식별 | task `dashboard`, 역할 PM, 단계 기획(초안 → 확정판), 재개 대상 없음 |
| 시간 | 2026-12-26 초안·확정 시작·종료 시각 미측정(Asia/Seoul). 구간: 기획, 사용자 대기(Q1~Q7) |
| 대기 | 사용자 확인 Q1~Q7은 해소됐다(2026-12-26, 전부 추천안). 남은 대기는 CTO 제안 승인(PA4), 시안 채택(PA4·PA5) |
| 검증 | 문서·코드 확인(develop `02c39c5` 작업 트리). 빌드·테스트 실행 없음 |
