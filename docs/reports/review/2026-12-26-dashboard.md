# dashboard 리뷰 (develop 02c39c5 대비 develop-dashboard f2cdd73)

- task: `dashboard` / 리뷰 대상: `develop-dashboard` `f2cdd7385d213976ac26699cafff3af462f91f6a`
- 시작·종료 시 `git rev-parse develop-dashboard` = f2cdd73 일치. 작업 폴더 `git status --porcelain`에는 `docs/reports/cto/proposals/` 아래 미추적 폴더만 있고 코드 변경은 없다.
- 기준: docs/README 리뷰 기준·필수 리뷰 대상, 계약 §5, PM 기획, PL 1·2차 보고, dashboard-r2 A(selection.json), BE `docs/`(stack, dto/01-record, persistence), FE `docs/`(structure/01-directory, component/01-server-client, test/01-unit-test), 05-code-language, `.claude/agents/pa/pa.md`.

## 결론

**필수 지적 없음. 권장 6건.** 병합 가능하다.

## 검증 증거 (재사용)

| 대상 | 증거 | 재사용 근거 |
|---|---|---|
| BE | PL 1차 4절: 2e45790 `./gradlew build` 종료 0, 515건 | `git diff --stat 2e45790 f2cdd73 -- cashnest-backend`가 비어 있다 |
| FE | PL 2차 4절: 2aeb7c4 `npm ci`, `npm test` 66파일 643건, `npm run build` 종료 0 | `git diff --stat 2aeb7c4 f2cdd73`는 PL 보고서 1파일만 바뀌었다 |

같은 상태의 증거라 다시 실행하지 않았다(작업 흐름 9절).

## 1. 정확성

### BE (필수 리뷰 대상: 금액 계산·데이터 소유권)
- 소유권
  - `CategoryExpenseQueryRepositoryImpl:30-33`: `join(ledger.category, category).on(category.userId.eq(ledger.userId))`이고 where에 `ledger.userId.eq(userId)`가 있다. 다른 회원의 거래·카테고리는 빠진다.
  - V4의 FK `fk_ledgers_category (category_id, user_id) → categories (id, user_id)`와 `category_id NOT NULL` 때문에 inner join으로 빠지는 거래는 없다. Category에는 soft delete나 `@SQLRestriction`이 없다.
  - `DailySummaryQueryRepositoryImpl`을 재사용하는 경로도 `ledger.userId.eq(userId)` 조건을 쓴다.
  - 테스트: `otherMembersLedgersAndCategoriesAreExcluded`, `usesCurrentCategoryValuesSplitsSameNamesAndExcludesOtherMembers`, `otherMembersTransactionsAreExcluded`(summary·trend).
- totalExpense = STAT-01 expense
  - 두 값 모두 `ledger.type = EXPENSE`와 같은 날짜 범위로 합산한다. 위 FK 때문에 join이 행 수를 바꾸지 않는다.
  - 테스트 `totalExpenseEqualsDailySummaryExpense`로 확인했고, PL 로컬 실행 결과(500000 = 500000)와도 같다.
- percent
  - `BigDecimal.valueOf(part)×100 ÷ whole`, scale 1, HALF_UP. 계약 §5와 같다.
  - 음수는 0에서 먼 쪽으로 반올림된다(-66.66… → -66.7). 반올림 기준인 .x5에서도 HALF_UP은 절댓값 기준으로 올린다. 계약이 "HALF_UP, 음수 가능"이라 일치한다.
  - 테스트: `changeRateIsRoundedHalfUpToOneDecimalAndCanBeNegative`, `ratioOneSixthRoundsUpTo16Point7AndSumNeedNotBeHundred`.
  - 0으로 나누는 경우는 없다. ratio는 total > 0일 때만 계산하고(빈 목록이면 호출되지 않음), changeRate는 previous = 0이면 null이다.
- changeRate null: Jackson 설정에 NON_NULL 같은 포함 규칙이 없어 기본값으로 `null`이 직렬화된다. 테스트는 `jsonPath(...).value((Object) null)`과 STRICT JSON의 `"null"`로 확인한다.
- 이번 달 0원이면 −100.0이다(`zeroCurrentIsMinusHundredAndZeroPreviousIsJsonNull`).
- 정렬: amount 내림차순 → categoryId, |diff| 내림차순 → categoryId로 계약과 같다. 0원 카테고리는 필터로 제외한다.
- 1999년 경계
  - `sumByMonth`가 [start, end] 달을 모두 0으로 채운 뒤 조회 결과를 합산한다. 2000-01·12개월 요청은 1999-02부터 시작한다.
  - STAT-04의 2000-01 요청은 previousYearMonth가 1999-12다.
  - 테스트 `rangeBefore2000IsFilledWithZeros`(PL이 보완한 9dc1362), `twelveMonthsFrom200001StartsAt199902`, `lowerBoundaryYearMonthHasPreviousYearMonth199912AndNullChangeRate`.
- 월 범위: `atDay(1)`~`atEndOfMonth()`로 양 끝을 포함한다. 윤년 테스트가 있다.
- 금액은 모두 long이다(`amountsAboveIntRangeAreSummedAsLong`).
- 검증: `@Pattern ^20\d{2}-…`로 범위를 2000-01~2099-12로 제한한다. `months`는 `@Min(6)`/`@Max(12)`이고 메시지가 계약 문구와 같다.

### FE
- page는 4개 API를 `Promise.all`로 조회한다. 4xx는 message를 보이고 401·5xx는 기존 방식으로 처리한다(ledgers와 같다). `error.tsx`의 `retry` prop도 기존 ledgers와 같고 Next 16 타입에 있다.
- `?tab=`
  - 잘못된 값은 기본 탭이 된다. 기본 탭이면 쿼리에서 생략하고, 월 이동·기간 전환·탭 전환 모두 나머지 값을 유지한다(사용자 확정 내용과 같다).
  - 테스트 `statisticsTab.test.ts`, `Statistics.view.test.tsx`.
- 표기: 비율·증감률은 BE 값을 `toFixed(1)`로만 표시하고 다시 계산하지 않는다. null은 '신규'로 표시한다.
- 추이 기준 월 강조는 라벨 문자열로 비교한다. 최대 12개월 연속이라 'N월' 라벨이 겹치지 않는다.
- 메뉴 `findCurrentMenuKey`는 접두어와 같거나 접두어 + `/`일 때만 일치한다. `/statisticsx`는 null이다.
- `CategoryChip.view.tsx:15`의 `icon as CategoryIconProps['icon']`
  - 기존 `features/ledger/components/LedgerCategoryIcon.view.tsx:4`와 같은 방식이다.
  - BE는 `CategoryIcon` enum의 `name()`만 보내고, FE 유니언은 BE enum과 같은 코드 목록이다.
  - 다만 PL 보고의 "알 수 없는 코드는 CategoryIconView의 처리에 맡긴다"는 사실과 다르다. `CATEGORY_ICONS[icon]`이 undefined이면 렌더 오류가 난다. 규칙상 허용된 import(구조 규칙 3의 예외 두 컴포넌트)이고 선례와 같아 지적하지 않는다. 참고 사항이다.

## 2. 보안
- 모든 API는 `@AuthenticationPrincipal Long userId`를 서비스에 넘긴다. 쿠키 없이 요청하면 401이다(4개 API 테스트, PL 로컬 확인).
- FE 서버 조회는 검증한 month(정규식·범위)와 6|12 months만 URL에 넣는다. 링크의 categoryId는 BE가 보낸 숫자다.
- 비밀값·설정 파일 변경 없음. 마이그레이션·보호 경로 변경은 CTO 승인 커밋의 FE docs 3파일뿐이다.

## 3. 아키텍처·컨벤션
- 레이어 단방향(controller → service → repository)이다. statistics → ledger·category Q 클래스 참조는 기존 daily-summary와 같은 방향이다.
- service public 메서드에 Javadoc이 있고 controller에는 Javadoc 없이 Swagger 어노테이션만 있다. 규약과 같다.
- DTO는 record이고 `List.copyOf`를 쓴다.
- 차트 규칙(CTO 1aef56a 반영분)
  - `CategoryChart.view.tsx:23-24`: 부모 `size-[170px] sm:size-[250px]` + `PieChart responsive style={{width:'100%', aspectRatio:1}}`
  - `TrendChart.view.tsx:44-45`: 부모 `h-[250px] sm:h-[380px]` + `BarChart responsive style={{width:'100%', height:'100%'}}`
  - 둘 다 자리 높이를 정한다. 높이 없는 부모 안의 ResponsiveContainer는 없다. 차트 view는 `'use client'`이고 데이터는 서버 page에서 props로 받는다.
- jsdom 테스트: 차트 SVG를 단언하지 않는다. 변환 함수(`statisticsChart`·`statisticsBar` 테스트)와 목록·'표로 보기' 텍스트로 확인한다. 규칙과 같다.
- 주석 언어: diff에 나온 파일에서 영어 문장 주석은 없다. 남은 영어는 `currentAmount - previousAmount`, `YYYY-MM`, `2026-12-26 12:00 KST`, 테스트 ID(`// B2`, `// S4`) 같은 식·코드 값이라 허용 범위다. FE `it` 문자열이 영어인 것은 05의 "테스트 이름은 지금 방식 그대로"에 해당한다.

## 4. CTO 적용 커밋 1aef56a
- `01-stack-and-structure.md`: 표의 두 행과 Recharts 설명 한 줄이 proposal `fe-recharts-version`의 change와 문구까지 같다.
- `component/01-server-client.md`: 규칙 5의 문단(데이터 조회 문장 다음)과 ✅/❌ 예시(기존 ❌ 금지 예 블록 다음)가 proposal `fe-chart-size-and-test`의 위치·문구와 같다.
- `test/01-unit-test.md`: '대상 아님' 다음 줄에 같은 문구가 들어갔다.
- decision.json은 둘 다 approved이고, 사용자 답변 '①② 모두 승인'과 맞는다.
- package.json에는 dependencies 두 줄만 추가됐고, lock에는 새 패키지 35개와 reselect 5.3.0 → 5.4.0이 생겼다. proposal의 예상과 같다.

## 5. 하네스 준수 (PA1·PA2 python heredoc)
- `.claude/agents/pa/pa.md:20`은 "스크립트 파일에 담아 실행하기, `bash -c`·`node -e`·`python -c`… 로 감싸기"를 금지한다. `python <<EOF` heredoc은 열거된 형태가 아니다. 그래도 인라인 스크립트로 파일을 쓰는 같은 우회 형태이고 hook의 `FILE_WRITE` 휴리스틱도 피할 수 있으므로 **지침 위반으로 본다**.
- 결과물 영향은 없다고 판단한다.
  - PA1 5a23420의 변경은 `StatisticsController`·`StatisticsService` 2파일이고, PA2 9378ca5는 statistics repository·service 4파일이다. 모두 지시 범위 안이고 보호 경로가 아니다.
  - 테스트 커밋(9dc1362, 81b1163) 이후 테스트 파일 diff는 0이다.
  - 최종 코드는 위 1~3절에서 직접 검토했다.
- 2차 지시서에는 금지 규칙을 다시 적었고, PA4·PA5 보고에는 스크립트 사용이 없다. 재발 방지는 지시서 반복보다 규칙 자체가 확실하다. 아래 권장 R6을 본다.

## 6. 디자인 일치 (dashboard-r2 A)
- 데스크톱
  - 흰 헤더와 알약 메뉴(현재 항목 primary 배경)
  - 왼쪽 고정 요약 칼럼(`sm:w-[300px]`, 월 이동·잔액·수입·지출)
  - 오른쪽 밑줄 탭 3개
- 모바일
  - 헤더는 로고와 로그아웃만 있다.
  - 하단 탭바는 60px, 흰색, 현재 탭에 상단 3px primary 인디케이터가 있다. 아이콘이 위, 라벨이 아래다.
  - 통계 탭은 3등분(`flex-1`)이다.
  - 캘린더 패널은 `bottom-[60px]`로 옮겼고 FAB는 패널과 함께 움직인다.
- PL이 알린 시안과 다른 두 곳(모바일 월 이동 위치, 기준 월 강조 방식)은 사용자 검수 항목으로 넘어가 있다(권장 R5).

## 7. 지적

### 필수
없음.

### 권장
| # | 파일:줄 | 문제 | 수정점 |
|---|---|---|---|
| R1 | `cashnest-frontend/package-lock.json` (34곳) | npm 10.9.9로 다시 만든 lock에서 기존 플랫폼 바이너리 항목의 `"libc"` 필드 34개가 빠졌다. 버전 변경은 없다. Linux(glibc/musl)에서 설치할 때 musl·gnu 선택적 바이너리를 모두 받을 수 있다. 런타임 로더가 맞는 것을 고르므로 동작은 깨지지 않는다. 다만 libc를 쓰는 npm(스택 문서 확인 환경 npm 11.13.0)으로 다음에 설치하면 lock에 같은 34곳이 다시 생긴다 | 스택 문서의 npm 11.x로 `npm install`을 다시 실행해 libc를 복원한다. 또는 lock을 만드는 npm 버전을 문서에 정한다(CTO 판단) |
| R2 | `cashnest-backend/src/main/java/com/cashnest/statistics/repository/CategoryExpenseQueryRepositoryImpl.java:27-40` | `dto/01-record.md` 규칙 3은 projection 기본을 `Projections.constructor`로 정한다. 이 코드는 `Tuple`로 받아 수동으로 매핑한다. icon enum → String 변환 때문으로 보인다 | `CategoryExpenseRow.icon`을 `CategoryIcon` 타입으로 두고 `Projections.constructor`를 쓴다(서비스나 응답 변환에서 `name()`). 또는 Tuple을 쓴 사유를 주석으로 남긴다 |
| R3 | `cashnest-backend/src/main/java/com/cashnest/statistics/repository/CategoryExpenseRow.java:1` | projection 결과 record를 `repository` 패키지에 두었다. 기존 projection(`DailySummaryResponse.DailyItem`)과 규칙 예시는 `dto/`에 있다 | `statistics/dto/`로 옮긴다 |
| R4 | `cashnest-backend/src/main/java/com/cashnest/statistics/service/StatisticsService.java:26-29`, `CategoryExpenseQueryRepositoryImpl.java:43` | 상수 `DEFAULT_TREND_MONTHS`가 인스턴스 필드 사이에 있다. `sumWhen` 인자 타입을 import 없이 `com.querydsl.core.types.dsl.BooleanExpression` 전체 이름으로 썼다 | 상수를 필드 위로 올리고 `BooleanExpression`을 import한다 |
| R5 | `cashnest-frontend/src/features/statistics/components/Statistics.view.tsx:88`, `TrendChart.view.tsx:27-41` | 채택안 A와 다른 두 곳이 있다. 모바일 월 이동이 요약 카드 안에 있고(시안은 카드 위), 기준 월 강조에 배경 박스가 없다. 사용자 승인 없이 시안과 다르게 구현했다 | 사용자 검수에서 수용 여부를 받는다. 수용하지 않으면 시안대로 고친다 |
| R6 | `.claude/agents/pa/pa.md:20` (CTO 대상) | 금지 목록에 heredoc(`python <<EOF`, `node <<EOF`, `bash <<EOF`)이 없어 PA1·PA2가 위반을 인지하지 못했다 | CTO 제안으로 금지 목록에 "heredoc으로 인터프리터에 코드 넘기기"를 추가하는 것을 검토한다 |

참고(지적 아님)
- `MainHeader.view.test.tsx:5,28`: `mockPathname`을 테스트 사이에 초기화하지 않는다. 현재 결과에는 영향이 없다.
- `ChangesPanel.view.tsx:74`: ▲▼ 문자가 링크 이름에 들어가 스크린 리더가 기호 이름을 읽는다. 부호(+/-)가 같은 정보를 주므로 화살표에 `aria-hidden`을 두는 것을 검토할 수 있다.
- 캘린더 패널을 60px 올렸으므로 작은 화면(예: 375×667)에서 달력 아래쪽이 접힌 패널에 더 가려지는지는 브라우저 검수로 확인한다(PL 6절 검수 항목에 있다).
