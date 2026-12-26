# dashboard 1차 PL 보고 (design: none, BE STAT-01~04 + FE 기반)

- task: `dashboard` / 통합 브랜치: `develop-dashboard`(`develop` `02c39c5`에서 분기, 2026-12-26 16:20 KST)
- 기획: `docs/reports/pm/2026-12-26-dashboard.md`(확정판). 이번 1차는 5절 PA1·PA2·PA3만. PA4(화면)·PA5(메뉴)는 시안 채택·Recharts 승인 뒤 2차. Recharts는 설치하지 않는다.

## 1. 작업 분리

| 단위 | 브랜치 | 범위 | test-first | design | 의존 |
|---|---|---|---|---|---|
| PA1 (BE) | `develop-dashboard-PA1` | monthly-summary(S1~S4), monthly-trend(R1~R5) | `test` → PL 확인 → `implement` | none | 분기 |
| PA2 (BE) | `develop-dashboard-PA2` | category-expenses(C1~C4), category-expense-changes(D1~D5) | `test` → PL 확인 → `implement` | none | 분기, PA1과 병렬 |
| PA3 (FE 기반) | `develop-dashboard-PA3` | `features/statistics/{api,types,lib}` | `integrated` | none | 분기, BE와 병렬 |

- test-first 선택 사유: PA1·PA2는 금액 계산·데이터 소유권(필수 리뷰 대상, docs/README) → `test`. PA3는 화면 외형과 무관한 순수 함수·조회 함수로 필수 리뷰 대상이 아니다 → `integrated`.

## 2. 공유 파일 소유와 PL 결정

- `StatisticsController`·`StatisticsService`: **PA1 소유**(두 API 추가). PA2는 새 파일 `CategoryStatisticsController`(같은 `@RequestMapping("/api/statistics")`, 같은 Tag "통계")·`CategoryStatisticsService`를 만든다. 서로 같은 파일을 고치지 않는다.
- daily-summary 기존 파일(`DailySummaryQuery`·`DailySummaryResponse`·`DailySummaryQueryRepository(Impl)`·테스트 3개): 수정 금지. `DailySummaryQueryRepository`·`DailySummaryTestSupport`는 읽기 전용 재사용만 허용.
- `global/`·`build.gradle.kts`·마이그레이션·`application*.yml`: 수정 금지. 필요하면 멈추고 보고.
- R5 월 group by 방식(PL 결정): 기존 `DailySummaryQueryRepository.findDailySummary(userId, from, to)`를 범위 전체로 한 번 호출(일별 group by, `idx_ledgers_user_id_date` 사용, native 아님)하고 Java에서 `YearMonth`별로 합산한다. 빈 달(1999년 포함, R4)은 0으로 채운다. monthly-summary도 같은 조회를 써서 S3(daily-summary와 일치)를 구조로 보장한다.
- C2(totalExpense = monthly-summary expense): PA2는 PA1과 병렬이므로 같은 데이터의 daily-summary 월 expense와 같음을 단언한다(S3로 monthly-summary expense = daily-summary expense, 따라서 추이적으로 같다). 리터럴 기대값도 함께 단언한다.
- FE: `features/ledger`·`shared`·`app/`·`package.json`·lock·`next.config.ts`는 PA3 수정 금지. 다른 feature 함수 재사용이 구조 규칙상 막히면 statistics 안에 두거나 멈추고 보고.

## 3. 진행 기록

### 3.1 1회차 호출 (16:22 KST 동시 시작)
| PA | hook 판정 | 커밋 | 결과 |
|---|---|---|---|
| PA3 | ⚠ 보완 요구(16:24:32, step-result 누락) → ✅ 성공(16:24:47, 같은 agent) | test 55fd46c → feat 7f46a3b | red: npm test 종료 1(신규 5개 스위트 모듈 없음, 기존 551 통과). green: npm test 종료 0, 60파일 591건. build 종료 0(PA, BE_INTERNAL_URL=http://127.0.0.1:8081) |
| PA1 | ⏸ 보류(16:24:57, 테스트 검토 대기) | test 5138adf | ./gradlew test --tests 'com.cashnest.statistics.*' 종료 1, 59개 중 22개 AssertionError(red) |
| PA2 | ⏸ 보류(16:25:13, 테스트 검토 대기) | test 81b1163 | 같은 명령 종료 1, 53개 중 21개 AssertionError(red) |

- PM 기획 문서는 미추적 파일이라 PA worktree에 없었다. PA3는 지시서와 계약만 보고 구현했다. 재호출 지시서에는 메인 작업 폴더의 절대 경로를 적어 읽기 전용으로 쓰게 했다.
- PA3 판단 기록
  - FE 구조 규칙 3(도메인끼리 import 금지) 때문에 ledger 함수를 재사용하지 않았다. `formatWon` 등은 statistics 안에 새로 두었다.
  - 거래 검색 쿼리 이름 type·categoryId·from·to가 `parseLedgerSearch`와 같은 것을 확인했다.
  - 부호는 ledger와 같은 ASCII `-`·`+`를 쓴다.

### 3.2 테스트 사전 검토 (02-workflow 8절)
| 항목 | PA1 (5138adf) | PA2 (81b1163) |
|---|---|---|
| ① 실행·실패 원인 | 컴파일 성공. 새 동작 22개가 단언 실패. 검증 400·401은 골격에서 통과(정상) | 컴파일 성공. 새 동작 21개가 단언 실패. 400·401·빈 items는 통과(정상) |
| ② 커밋 구성 | test: 1개. 테스트 4파일(MonthlyStatisticsTestSupport 신규), 골격(controller·service 추가, dto 4개) | test: 1개. 테스트 4파일, 골격(새 controller·service, dto 4개) |
| ③ 수용 기준 대응 | S1~S4, R1~R4, yearMonth 오류·경계, B2 | C1~C4, D1~D5, 월 범위·INCOME 제외, long 합산, 기본 월, B2 |
| ④ 필수 대상 | 상태·응답·오류, 다른 회원 제외, 보안 필터 401 | 같음, 다른 회원 카테고리 제외 포함 |
| ⑤ 응답 형식 | 계약 §5 필드와 { data }를 STRICT 단언 | 같음 |
| ⑥ 기대값·경계 | **보완 필요 1건**: `rangeBefore2000IsFilledWithZeros`가 1999-12-31 거래를 DB에 직접 넣고 1999-12 expense를 5로 기대한다. 계약 §1의 거래일 범위(2000-01-01~)로는 생길 수 없는 데이터이고, R4 "1999년 달은 0"과 반대다. 나머지는 타당 | 33.3·66.7·16.7(합 100.2)·25.0·-66.7·-100.0·null·diff 0→0.0, 동률 categoryId 오름차순, D5 1999-12 null. 타당 |
| 판정 | test 단계로 재개해 보완(PA1 테스트 보완 1회 사용) | 통과 → implement |

- PA1 보완 재검토(9dc1362, hook ⏸ 보류 16:27:33)
  - diff는 지시와 정확히 같다: insert 1줄 삭제, 1999-12 기대값 (0,5) → (0,0)
  - red: `MonthlyTrendApiTest` 19개 중 11개 실패, rangeBefore2000IsFilledWithZeros "Expected 6 values but got 0"(AssertionError)
  - 통과. PL이 마지막으로 확인한 PA1 테스트 커밋은 9dc1362다.

### 3.3 PA3 병합·통합 검증
- 보호 경로 diff: 없음(변경은 cashnest-frontend/src/features/statistics 11파일)
- 병합: `2230011`(--no-ff)
- 통합 검증(PL, 메인 작업 폴더, 2230011)
  - `npm test`: 종료 0, 60파일 591건
  - `BE_INTERNAL_URL=http://127.0.0.1:8081 npm run build` 1회차: 종료 1. 원인은 12-14 dev 실행이 남긴 `.next/dev/types/validator.ts`가 지금은 없는 `src/app/page`를 참조한 것(git이 무시하는 생성물)
  - `.next/dev`만 지우고 재실행: 종료 0
- 정리: PA3 worktree 제거(clean), `develop-dashboard-PA3`·`worktree-agent-*` 브랜치 삭제. PA1·PA2의 이전 worktree는 clean을 확인하고 제거했다(브랜치 보존, §1-5 새 격리 재호출).

### 3.4 재호출
| 회차 | PA | resume | 단계 | 목적 |
|---|---|---|---|---|
| 2 | PA1 | 5138adf | test | R4 테스트 보완 |
| 2 | PA2 | 81b1163 | implement | 구현 |
| 3 | PA1 | 9dc1362 | implement | 구현 |

### 3.5 구현 결과와 병합
| PA | hook 판정 | 커밋 | PA 검증 | PL 확인 |
|---|---|---|---|---|
| PA2 | ✅ 성공(16:29:26) | feat 9378ca5 | `./gradlew build` 종료 0 | 81b1163 이후 테스트 diff 0줄. QueryDSL 1회 조회, `ledger.category` join + `category.userId = ledger.userId`, 전월 1일~이번 달 말일 CASE 합산, BigDecimal scale 1 HALF_UP, 정렬은 Java. FK `(category_id, user_id)`라 inner join으로 빠지는 거래 없음 |
| PA1 | ✅ 성공(16:32:21) | feat 5a23420 | `./gradlew build` 종료 0 | 9dc1362 이후 테스트 diff 없음(main 2파일). `findDailySummary`를 [start 1일, end 말일]로 1회 호출, Java에서 YearMonth 합산, 빈 달 0 |

- 병합: PA2 `2bb7216`, PA1 `2e45790`(충돌 없음). 소유를 나눠 두어 PA1과 PA2가 같은 파일을 고치지 않았다.
- 보호 경로: develop 대비 변경 파일이 모두 `cashnest-backend/src/`·`cashnest-frontend/src/` 아래였다(보고서 커밋 제외). 보호 경로 변경 없음.
- B1: ledger·category 패키지에서 `com.cashnest.statistics`를 grep한 결과 0건
- R5(PL 결정 결과): 월 group by는 기존 일별 group by 쿼리 1회 + Java 합산으로 했다. native·QueryDSL template은 쓰지 않았다.

## 4. 통합 검증 (PL, 메인 작업 폴더)
| 커밋 | 명령 | 종료 코드 | 결과 |
|---|---|---|---|
| 2e45790 | `cd cashnest-backend && ./gradlew build` | 0 | BUILD SUCCESSFUL 1m 40s, 테스트 515건 실패·오류·건너뜀 0(statistics 90건) |
| 2230011 | `cd cashnest-frontend && npm test` | 0 | 60파일 591건 |
| 2230011 | `BE_INTERNAL_URL=http://127.0.0.1:8081 npm run build` | 0 | (1회차 종료 1: 오래된 `.next/dev/types` 생성물 때문. `.next/dev`만 지우고 재실행) |

- FE 결과의 재사용: 2230011 이후 병합은 BE 파일만 바꿨다(cashnest-frontend 변경 없음). 그래서 FE 결과를 최종 커밋의 증거로 인용한다.

## 5. 로컬 실행 확인 (2.9, 기획 5.1 포트)
- 환경
  - DB: `cashnest-postgres` 127.0.0.1:5433(healthy)
  - BE: `cd cashnest-backend && ./gradlew bootRun --args='--spring.profiles.active=local --server.port=8081'`(2e45790)
  - FE: `cd cashnest-frontend && BE_INTERNAL_URL=http://127.0.0.1:8081 npx next start -H 127.0.0.1 -p 3001`(위 빌드 결과)
  - 설정 파일·.env·.env.local은 바꾸지 않았다. 8080·3000은 건드리지 않았다.
  - 확인 뒤 PL이 띄운 두 프로세스(PID 37907, 38303)를 kill했고, 8081·3001이 비었음을 확인했다.
- 방법: scratchpad의 Python 스크립트(urllib)로 요청했다. CSRF 쿠키는 `Secure` 속성이라 Python cookiejar가 http에서 보내지 않는다. 그래서 스크립트가 쿠키를 직접 관리했다. 브라우저는 127.0.0.1에서 이 쿠키를 보낸다(쿠키 동작 검수는 사용자 몫).
- 데이터(admin@cashnest.local, Clock 기준 이번 달 2026-12)
  - 2026-12: 수입 300만. 지출은 식비 30만+10만, '배달'(#EF4444) 5만, '배달'(#8B5CF6) 3만, 카페 2만
  - 2026-11: 수입 250만. 지출은 식비 30만, 교통 6만(전월에만 씀), 카페 2만
  - 2026-07: 수입 100만, 식비 10만
  - 2026-06: 식비 20만
  - 2027-01-01: 식비 7,777(다음 달 1일)
  - 다른 회원 stat-other@example.com: 2026-12 식비 999,999
- 결과: 32개 중 31개 통과. 실패 1건은 스크립트가 로그인 응답을 200으로 기대한 오류다(실제 204. 이후 인증 요청은 모두 성공)
  - STAT-01 2026-12: {3000000, 500000, 2500000}. 생략 시 2026-12. 2026-06 balance -200000. daily-summary와 같다
  - STAT-02: totalExpense 500000(= STAT-01 expense). 식비 400000 80.0, 배달(18) 50000 10.0, 배달(19) 30000 6.0, 카페 20000 4.0 순. 같은 이름 2개가 따로 나온다
  - STAT-03 6개월: 2026-07(1000000/100000), 08~10은 0, 11(2500000/380000), 12(3000000/500000). 12개월: 2026-01부터, 06 expense 200000
  - STAT-04: previousYearMonth 2026-11. 순서는 식비(+100000, 33.3), 교통(-60000, -100.0), 배달18(+50000, null), 배달19(+30000, null), 카페(0, 0.0)
  - 400 INVALID_INPUT
    - months=5 "조회 기간은 6개월 이상이어야 합니다.", 13 "…12개월 이하여야 합니다.", abc "형식이 올바르지 않습니다."(field months)
    - yearMonth=2100-01·2026-13(field yearMonth), 4개 API 모두
  - Q6
    - `monthly-trend?yearMonth=2000-03&months=6` → 200, 1999-10~2000-03, 1999년 달은 0
    - `yearMonth=2000-01&months=12` → 200, 1999-02~2000-01(12개)
    - `category-expense-changes?yearMonth=2000-01` → 200, previousYearMonth "1999-12"
  - 다른 회원: 자기 거래만 나온다(expense 999999, income 0). admin 결과에는 999999가 들어가지 않는다
  - 쿠키 없음: 4개 API 모두 401 UNAUTHORIZED
  - FE rewrites(3001 → 8081): 로그인 204, 4개 API 모두 200이고 값이 같다
- B4 응답 시간(측정값, 부하 시험 아님, 8081 직접 호출, 각 1회)
  - monthly-summary 118.8ms(기동 뒤 첫 통계 요청)
  - category-expenses 29.3ms
  - monthly-trend 8.6ms(12개월 5.3ms)
  - category-expense-changes 7.4ms
  - 3001을 거친 호출: 6.7~9.2ms
  - 모두 500ms 이내
- 범위 밖(2차): `/statistics` 화면 렌더와 브라우저 검수는 PA4·PA5와 함께 한다.
- 로컬 DB 상태: 확인용 거래 14건, 카테고리 '배달' 2개, 회원 stat-other@example.com이 5433 DB에 남아 있다. 2차 검수에서 데이터로 쓸 수 있다.

## 6. 리뷰에서 집중할 부분 (필수 리뷰 대상: 금액 계산·데이터 소유권)
- 소유권
  - `CategoryExpenseQueryRepositoryImpl`의 join on 조건(`category.userId = ledger.userId`)과 where `ledger.userId`
  - `DailySummaryQueryRepository` 재사용 경로의 user 조건
- 금액·비율
  - `CategoryStatisticsService.percent`: BigDecimal scale 1 HALF_UP. 음수 diff는 0에서 먼 쪽으로 반올림된다(-66.66… → -66.7)
  - totalExpense는 join 결과의 합이다. monthly-summary expense와 같다는 근거는 복합 FK
  - changeRate null 직렬화
- 월 범위: `StatisticsService.sumByMonth`가 1999년 시작 범위도 그대로 조회한다(R4)
- 컨벤션 참고(사소함)
  - `StatisticsService`에서 `DEFAULT_TREND_MONTHS` 상수가 인스턴스 필드 사이에 있다
  - `CategoryExpenseQueryRepositoryImpl.sumWhen`의 인자 타입을 import 없이 완전한 이름으로 썼다
  - `CategoryExpenseRow`를 repository 패키지에 두었다(dto 규칙과 맞는지)
- 하네스 준수: PA1·PA2가 각자 보고에서 "서비스·컨트롤러 파일을 python heredoc으로 수정했다"고 밝혔다. PA 지침의 '스크립트로 감싸기 금지'에 걸릴 수 있다. 결과물은 diff로 확인했다.

## 7. 시간·대기·재호출 (Asia/Seoul)
| 구간 | 시각 | 비고 |
|---|---|---|
| 분기·작업 분리 | 16:20 ~ 16:22 | |
| 1회차 PA1·PA2·PA3 병렬 | 16:22:08 ~ 16:25:13 | PA3 보고 형식 보완 요구 1회(hook 자동 재요청 뒤 성공, 복구 호출 없음) |
| 테스트 사전 검토, PA3 병합·FE 검증 | 16:25 ~ 16:28 | |
| 2회차 PA1(test 보완)·PA2(implement) | 16:26:23 ~ 16:29:26 | 재호출 사유: test → implement 전환과 PA1 테스트 보완 |
| 3회차 PA1(implement) | 16:28:06 ~ 16:32:21 | |
| 병합·BE 통합 빌드·로컬 실행 확인 | 16:32 ~ 16:37 | 종료 시각은 대략값(미측정) |

- 횟수: 구현 수정 0회, 테스트 보완 PA1 1회(한도 소진)·PA2 0회, 보고 복구 호출 0회
- 재호출은 모두 §1-5의 새 격리 호출로 했다(같은 세션 재개는 이 환경에서 지원하지 않는다). 매번 이전 worktree가 clean인지 확인하고 제거했고 브랜치는 보존했다.
- 정리: worktree가 남지 않았다(`git worktree list`에는 메인 작업 폴더만). PA1·PA2·PA3 브랜치와 `worktree-agent-*` 브랜치는 모두 삭제했다.

## 8. 2차(PA4·PA5)로 넘길 사항
- PA3 결과
  - `features/statistics/lib`: `parseStatisticsQuery`, `getAdjacentMonths`, `moveMonth`, `withMonths`, `toStatisticsQuery`, `formatWon`·`formatBalance`·`formatRatio`·`formatDiff`·`formatChangeRate`, `toDonutSlices`·`toTrendBars`, `toCategoryExpenseHref`
  - `features/statistics/api`: 서버 조회 4개
- PL이 정할 점
  - 부호: ledger와 같은 ASCII `-`·`+`로 둔다(PL 결정)
  - URL 함수는 쿼리 문자열만 만든다. PA4가 `/statistics?` 앞부분을 붙인다
- 의존: Recharts CTO 승인, `dashboard` 시안 채택
- 이 보고서와 PM 기획은 `develop-dashboard`에 커밋했다. 2차 PA worktree에서 읽을 수 있다.
