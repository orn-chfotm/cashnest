# category / transaction 재설계 재개 문서 (2026-12-15)

새 세션·에이전트가 이 문서만 읽고 이어서 작업할 수 있게 현재 상태, 확정 결정, 대기 중인 선택, 다음 순서를 모은다. 권위 있는 문서는 `docs/project/01~04`와 영역 docs이며, 이 문서는 진행 기록이다. 문서와 어긋나면 `docs/project`가 우선한다.

## 1. 현재 상태

- 브랜치: `develop-auth`가 `ee733fa`까지 원격에 푸시됨. `develop-category`는 아직 만들지 않았다(`develop-auth`에서 분기 예정). `develop` 병합 시점은 사용자가 서비스 검증 후 결정한다.
- auth 작업은 끝났다(비밀번호 확인 칸, 보기 토글 aria-label 포함, FE 테스트 70개, 로그인 끝까지 검증).
- 승인된 category 제안 8건이 문서 9개에 반영됐으나 **미커밋** 상태다(`git status`로 확인). 커밋·푸시는 사용자 지시가 있어야 한다.
- 설계 방향이 여러 번 바뀌었다. 아래 3절이 최종이며, 옛 PM 기획서(`2026-12-15-category.md`)와 보류 제안 일부는 옛 방향이다.

## 2. 확정된 설계 (최종)

- 유형(1차 카테고리)은 INCOME·EXPENSE 두 개, 앱 고정 enum. 사용자 커스텀 불가. 거래 입력 폼 상단 수입/지출 2탭으로 정한다.
- 2차 카테고리는 태그에 가까운 분류다. 이름·색상·아이콘 중복 허용. 색상(12색)·아이콘(36개, lucide-react)은 고정 목록에서 고르는 필수값.
- 모든 카테고리는 회원 소유 행이다(`user_id` NOT NULL). 가입 시 기본 목록(`default_categories` 템플릿 테이블)을 회원에게 복사한다(동기 `UserRegisteredEvent` 리스너, 기존 회원·admin은 V3의 INSERT…SELECT). 복사된 기본도 수정·삭제 가능. 관리자는 없다.
- 저축 개념 폐지(`is_saving`, 저축 분리 통계, 저축률). 기본 '저축'은 일반 지출 카테고리. 저축 목표(GOAL-03)는 우선 구현 대기.
- 거래의 카테고리는 필수, 미선택 선택지 없음. 폼 진입 시 해당 유형의 `sort_order` 1번을 자동 선택한다.
- 카테고리 선택 화면(같은 경로에서 전체 화면 전환, P1)에서는 선택과 등록만 가능. 수정·삭제는 설정 메뉴의 "수입 카테고리 관리"와 "지출 카테고리 관리"에서만 한다(같은 `CategoryManageView`에 type만 넘김, category topic이 담당).
- 태그: 회원별 `tags` 테이블 + 거래 연관(`transaction_tags`). 한글·영문·숫자만, 공백·특수문자 불가, 대소문자는 `lower` 유일 인덱스 + NFC. 입력 중 실시간 중복·특수문자 검사, 검증 통과 시에만 `"태그" 새로 만들기` 버튼. 같은 이름이 있으면 기존 태그 선택을 유도하며 `#태그명 N건, 마지막 사용 시각`을 보여 준다. 거래 저장 때 BE가 찾거나 만든다. 거래당 10개·태그당 20자. 거래 검색은 `tagId` 필터, 조회·자동완성은 `GET /api/tags?keyword=`. 요구사항 TXN-07.
- 폼 진입: `page.tsx`가 서버에서 type 없이 카테고리 목록을 조회해 첫 카테고리를 자동 선택. 선택 화면은 열 때마다 `GET /api/categories?type=`로 다시 받음. 선택 화면에서 뒤로 가기는 보완 없음(P1).
- 마지막 1개 삭제 불가: 유형별 마지막 카테고리는 `409 CATEGORY_LAST_IN_TYPE`(자동 선택 보장).
- FE 비밀번호 확인 칸은 FE 전용이며 BE에서 재검증하지 않는다.

## 3. 승인·반영 상태 (제안 폴더: `docs/reports/cto/proposals/`)

| 상태 | 제안 |
|---|---|
| 승인·반영됨 | `category-flat-custom-r2`, `saving-concept-removal`, `category-color-icon-r2`, `transaction-tags-r2`, `transaction-form-category-flow-r2`, `fe-category-picker-structure-r2`, `category-request-example-sync-r3`, `category-query-enum-error` |
| 반려(대체됨) | `category-flat-custom`, `category-color-icon`, `transaction-tags`, `transaction-form-category-flow`, `fe-category-picker-structure`, `category-request-example-sync`, `category-request-example-sync-r2` |
| revise | `category-delete-rules` → `category-delete-rules-r2`로 재작성 |
| 승인 대기 | `category-delete-rules-r2` |
| 보류(r2에 흡수 예정) | `category-in-use-check-owner` (r2 승인 시 "r2로 대체" 반려 기록) |

사용자 승인 없이 `decision.json`을 쓰지 않는다. "추천대로 승인"이 제안서를 보기 전에 온 경우는 승인으로 기록하지 않고 내용을 보여 준 뒤 다시 받는다.

## 4. 답을 기다리는 선택 (이어서 진행할 것)

### 4.1 `category-delete-rules-r2` 쟁점 (사용자 요구: 거래가 쓰는 카테고리는 바로 삭제를 막고, 거래 전부 삭제 / 거래 전부 다른 카테고리로 이동 두 선택지)

| 쟁점 | 추천 | 대안 |
|---|---|---|
| A. API 형태 | A1: `DELETE /api/categories/{id}`에 `transactionAction=MOVE|DELETE`, `targetCategoryId`(MOVE 때 필수). 쿼리 없이 쓰이면 409 `CATEGORY_IN_USE` | A2 별도 POST, A3 DELETE 본문, A4 FE가 요청 둘로 나눔 |
| N. 확인 문구의 건수 | N1: `GET /api/categories/{id}/transaction-count` (FailResponse를 바꾸지 않음) | N2 409에 건수, N3 목록에 건수 |
| P. 의존 방향 | P1: category가 `CategoryUsageHandler` interface 선언, transaction이 구현 | P2 거래 Repository 직접 사용, P3 서비스 상호 호출 |
| C. 트랜잭션 | C1: `CategoryService`의 `@Transactional` 한 메서드, 잠금 없음, FK 위반을 409·404로 변환, 일괄 삭제 시 `transaction_tags` 먼저 삭제 | C2 비관적 잠금, C3 건수 확인값 전달 |
| E. 오류 코드 | E1: 404 `CATEGORY_MOVE_TARGET_NOT_FOUND`, 400 `CATEGORY_MOVE_TARGET_INVALID`, 쿼리 조합 오류 400 `INVALID_INPUT` | E2 400 하나, E3 재사용 |
| F. 확인 절차 | F1: 0건이면 확인 창 하나, 1건 이상이면 건수 선택 창(기본 "옮기고 삭제"), 거래 삭제는 "되돌릴 수 없습니다" 최종 확인 한 번 더, 마지막 1개는 삭제 버튼 비활성화 | F2 이름 입력, F3 확인 없음, F4 되돌리기 |

이 제안에 함께 처리할 정정: `04-data-model.md` §5 `transactions.category_id` 행의 FK 표기(단순 FK → 소유 복합 FK `(category_id, user_id)`), 공용 유형 enum 위치(BE 구조 §2), 삭제 규칙 서술 위치(아래 4.2). 승인되면 `category-in-use-check-owner`를 반려로 기록한다.

### 4.2 삭제 규칙 후속 반영이 필요한 위치 (r2 승인 후 CTO가 적용)

- `docs/project/01-requirements.md`: TXN-04의 삭제 문장, 유형별 마지막 1개 문장.
- `docs/project/04-data-model.md`: §4 '삭제', 규칙 목록의 삭제 조건, §5의 `idx_transactions_category_id_user_id` 설명(옛 "커스텀" 용어).
- `docs/project/03-api-contract.md`: §3 DELETE 오류 목록, §4 입력 순서 문단의 0개 처리 문장, §6 오류 코드 표.
- `cashnest-backend/docs/01-stack-and-structure.md` §2: category↔transaction 의존 방향, 유형 enum 위치, 사용 여부 확인 interface.
- FE `CategoryManageView`의 확인 흐름.

### 4.3 그 밖의 대기

- 문서 반영 9개 파일과 제안 폴더들의 커밋 시점(삭제 규칙 r2 반영 후 한 번에 할지). 푸시도 사용자 지시 후.
- `context-compact-rule/` 제안은 category와 무관한 별건이며 커밋하지 않는다.

## 5. 다음 작업 순서

1. 4.1을 사용자에게 승인받는다 → `decision.json` 기록 → `category-in-use-check-owner` 반려 기록 → CTO가 4.2를 적용한다.
2. 문서 반영분을 사용자 지시로 커밋(푸시 별도).
3. PM이 `docs/reports/pm/2026-12-15-category.md`를 새 설계로 다시 쓴다. 고칠 점: 관리 화면 범위(설정 메뉴 2항목은 category topic), "카테고리 병합" 범위 밖 항목과 Q5 안내 문구(삭제 시 이동·삭제 선택지로 바뀜), `UserRegisteredEvent` 제거 계획 취소(Q2), 저축 폐지, 태그, 자동 선택.
4. Design: 거래 입력 폼(수입/지출 탭, 카테고리 선택 화면, 아이콘·색상 선택, 메모, 태그 입력)과 설정의 카테고리 관리 화면 두 개를 새로 의뢰한다. 옛 `docs/artifacts/design/category/`는 삭제했다. 시안이 채택되지 않으면 `gate-design.js`가 PL 호출을 막는다. `selection.json`은 사용자의 답을 받은 메인 세션만 쓴다.
5. `develop-auth`에서 `develop-category` 분기 → PL 첫 호출. category topic은 DB·BE API와 설정 관리 화면, transaction topic은 거래 폼·선택 화면·태그·삭제 시 거래 처리. 구현 순서는 4.1의 구현 분담을 따른다(category: 쿼리 없는 삭제·마지막 1개 검사·FK 위반 409 변환, transaction: 건수 조회·`transactionAction`·interface 구현·FE 선택 창).
6. 마이그레이션: V3(기본 목록 템플릿, 색상·아이콘 컬럼, 회원 복사, 저축 제거), V4(태그).

## 6. 작업 규칙 메모

- 사용자는 텍스트로 정리된 설명을 선호한다(질문 도구 거절 이력). 선택지는 설명·장단점·예시·추천과 함께 제시한다.
- 승인된 문서 수정은 CTO만, 제안 → 사용자 승인 → 적용 순서(`docs/ai-process/04-cto-approval.md`).
- 커밋·푸시는 사용자 지시 때만. 커밋 메시지에 AI 서명을 넣지 않는다.
- 로컬 실행은 `cashnest-backend`가 작업 폴더여야 `.env`가 읽힌다. FE는 `cashnest-frontend`에서 `npm ci`, dev 서버가 켜져 있을 때 메인 폴더에서 `npm ci`를 실행하지 않는다.

---

## 2026-12-16 갱신 (이 절이 위 내용보다 우선)

- category topic은 `develop-category`에 구현·커밋 완료(PL 1~4차: 보고서 `docs/reports/pl/2026-12-16-category*.md`). 위 3·4절의 "승인 대기"(`category-delete-rules-r2` 포함)는 모두 승인·반영됐다.
- 최신 설계·수용 기준은 `docs/reports/pm/2026-12-15-category.md`(색 HEX 직접 선택, V3 HEX 시드, transactions V4·그 밖 V5~)를 따른다.
- 다음: 사용자가 로컬 DB를 재생성(`docker compose down -v` → `docker compose up -d postgres` → 8080 BE 재시작)하고 브라우저 검수 → 남은 선택(R2·R3·아이콘 한국어 라벨·404 갱신) 결정 → `develop` 병합(develop-auth 먼저, develop-category 나중) → transaction topic PM 기획.
