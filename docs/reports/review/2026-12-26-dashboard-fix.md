# dashboard-fix 재리뷰 (리뷰 권장 사항 수정본)

- task: `dashboard-fix`
- 리뷰 대상: `develop-dashboard-fix` effd32051043dbc7c3f7afdd00334d273a739372 (범위 develop 6dc138f..effd320)
- 시작·종료 시 `git rev-parse develop-dashboard-fix`가 지시서 커밋과 같았다. `git status --porcelain`은 `docs/reports/` 밖에 변경이 없었다.
- 근거 리뷰: `docs/reports/review/2026-12-26-dashboard.md`(R2·R3·R4, CategoryIconView 메모), `docs/reports/review/2026-12-26-dashboard-3.md`(R4)
- 기준: `cashnest-backend/docs/dto/01-record.md`, `docs/project/04-data-model.md` §4, `.claude/docs/ai-process/05-code-language.md`

## 결론

필수 지적 0건, 권장 지적 0건. 병합할 수 있다.

## 검증 증거 재사용

- PL 통합 검증 커밋은 acce829다. effd320과의 차이는 `docs/reports/pl/2026-12-26-dashboard-fix.md` 1파일뿐이라 코드 상태가 같다. 따라서 PL의 결과를 다시 실행하지 않고 그대로 쓴다.
  - BE `./gradlew build` 종료 0(515건)
  - FE `npm test` 종료 0(79파일 694건)
  - `BE_INTERNAL_URL`을 넣은 FE build 종료 0
- FE에는 eslint 설정이 없다. 타입 검사는 build의 TypeScript 단계에서 통과했다.

## 근거 지적 반영 확인

| 근거 | 반영 | 판단 |
|---|---|---|
| 1·2차 R2 (Tuple 수동 매핑) | `CategoryExpenseRow`에 `@QueryProjection`, 저장소는 `new QCategoryExpenseRow(...)` | 해소. 아래 ①
| 1·2차 R3 (record 위치) | `statistics/repository/` → `statistics/dto/` | 해소 |
| 1·2차 R4 (상수 순서, 전체 이름) | `DEFAULT_TREND_MONTHS`를 필드 위로, `BooleanExpression` import | 해소 |
| CategoryIconView 메모 (undefined 렌더 오류) | `CATEGORY_ICONS[icon] ?? CATEGORY_ICONS.ELLIPSIS`, 테스트 추가 | 해소. 아래 ③ |
| 3차 R4 (Picker 실패 단언 없음) | `mockRejectedValueOnce` 뒤 '다시 불러오기'가 보일 때 `queryByRole('status')` null 단언 | 해소. 테스트 이름과 범위가 맞다 |

## PL 확인 요청 판단

### ① `@QueryProjection` 선택이 규칙 4에 맞는가: 맞다

- `dto/01-record.md` 규칙 4의 표는 하나만 해당해도 쓰도록 정한다. 이 쿼리는 세 조건에 해당한다.
  - `groupBy`와 `CASE ... sum` 집계를 쓴다.
  - 생성자 인자가 6개다.
  - 금액 합계 `currentAmount`·`previousAmount`를 담는다.
- 1·2차 R2의 `Projections.constructor` 제안은 규칙 3(기본)만 보고 한 것이다. 규칙 4가 적용되는 상황이므로 PL의 판단이 문서에 더 맞다. 리뷰 제안보다 결정 문서가 우선한다.
- 규칙 4 본문의 "같은 타입끼리 순서가 바뀐 오류는 잡지 못한다"는 주의도 충족한다.
  - `currentAmount`·`previousAmount`는 둘 다 long이라 순서가 바뀌면 컴파일에서 잡히지 않는다.
  - `CategoryExpenseChangesApiTest`가 실제 DB에서 두 값을 따로 STRICT JSON으로 단언하므로 순서 오류를 잡는다.
- 형식은 규칙 4의 올바른 예와 같다(compact constructor에 어노테이션). 선례 `ledger/dto/TagSuggestionResponse`와도 같다.

### ② icon 응답 문자열이 그대로인가: 그대로다

- 이전에는 저장소에서 `row.get(category.icon).name()`으로 바꿨다. 지금은 서비스의 응답 Item 두 곳에서 `row.icon().name()`으로 바꾼다. 같은 `Enum.name()` 결과이므로 응답 문자열은 같다.
- 응답 DTO(`CategoryExpenseResponse.Item`, `CategoryExpenseChangeResponse.Item`)의 icon 타입은 그대로 String이다. API 계약이 바뀌지 않는다.
- `Category.icon`은 `@Enumerated(EnumType.STRING)`, `nullable = false`다. 따라서 `name()` 호출 위치가 옮겨져도 null로 생기는 새 위험이 없다.
- 두 API 테스트의 STRICT 단언이 바뀌지 않은 채 통과했다(PL 증거).

### ③ ELLIPSIS 대체 기준이 타당한가: 타당하다

- `docs/project/04-data-model.md` §4와 채택 시안에는 대체 규칙이 없다. 그러니 기존 목록 안에서 고르는 것이 맞다.
- §4 기본 목록에서 EXPENSE·INCOME의 '기타'가 모두 ELLIPSIS다. "분류되지 않음"이라는 뜻과 맞고, 새 아이콘을 들이지 않으므로 시각 변경도 가장 작다.
- 원·배경색·글자색·크기는 그대로다. 테스트가 원 클래스·배경색·`svg.lucide-ellipsis`를 단언한다.
- 정상 응답은 BE enum이라 이 경로를 타지 않는다. 계약이나 외형이 바뀌지 않는 방어 처리다.

## 정확성·보안·규칙

- 정확성: 동작 변경은 FE 대체 아이콘 하나다. BE는 매핑 방식만 바뀌었고 결과는 같다. 테스트 커밋 6eb17b3이 구현 커밋 6084e42보다 앞서고, 단언을 완화한 곳은 없다.
- 보안: 인증·권한·입력 경로 변경이 없다. 비밀값·설정·마이그레이션·보호 경로 변경도 없다.
- 규칙: 주석은 한글, 식별자는 영어다. 테스트 이름은 기존 파일 관례(영어 `it`)와 같다. 커밋에 AI 서명이 없다.
- design-match: 채택 디자인이 없는 작업이다(`design: none`). 정상 코드에서는 외형이 바뀌지 않는다.

## 참고 (지적 아님)

- `CATEGORY_ICONS[icon]`는 일반 객체 인덱싱이다. 그래서 `toString` 같은 프로토타입 키가 오면 대체되지 않는다. 다만 값은 BE enum에서만 오므로 현실적인 위험이 없어 지적하지 않는다.
