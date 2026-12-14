# 외부 리뷰 기준 md 수정점 검토

- 작성일: 2026-12-01
- 기준: `develop` `9471a3c`
- 상태: **검토용. 아무것도 반영하지 않았다.** 제안 7건은 모두 결정 전이고 `decision.json`을 만들지 않았다. md 규칙·코드·hook은 바꾸지 않았다. 다른 PC에서 검토할 수 있도록 이 문서와 제안 파일만 `develop-harness-docs-review` 브랜치에 올렸고, `develop`에는 병합하지 않았다.
- 이 문서는 작성 시점의 기록이다.

## 1. 요약

- 외부 리뷰 6개 항목 중 **2개는 맞고 4개는 일부만 맞다.**
- CTO가 처방을 줄여 제안 7건을 올렸다(hook 판정 ✅ 성공). 7건 모두 병합을 막지 않는다(`blocking: false`).
- CTO 추천: 7건 모두 승인.
- 메인 세션 추천: **5건 승인, 2건 수정 요청.** 수정 요청 2건은 CTO 보고 이후 현재 PA 규칙·설정 파일과 대조하다 발견했다(3절).

## 2. 리뷰 항목별 판정

| 리뷰 항목 | 판정 | 확인 내용 |
|---|---|---|
| 1. 하네스 변경 검증 기준 | 일부 맞음 | `test: na` 허용 동작은 리뷰 설명과 같다(`step-common.js` `validateTest`). 그러나 PA는 `.claude/`를 수정할 수 없다. 실제 빈틈은 hook을 바꾸는 CTO 단계에 실행 확인 요구가 없다는 점이다 |
| 2. 고정 기준 커밋과 재개 | 일부 맞음 | 첫 호출에서 기준이 어긋나는 경로는 찾지 못했다(백그라운드 호출 같은 예외는 미확인). 부족한 것은 PA 재호출 절차다. 재호출은 실행해 보지 않았다 |
| 3. API 계약 승인 주체 | 맞음 | `01-roles.md`는 "PL 승인", `02-workflow.md` §3은 CTO 문서화와 사용자 승인. `persistence/01-repository.md`의 "native query는 CTO 승인"도 같은 문제다 |
| 4. 승인 취소·부분 적용 | 일부 맞음 | "열린 상태로 남는다"까지만 있고, 재개할 때 확인할 것과 취소 때 처리가 없다. 실제로 발생한 적은 없다 |
| 5. BE 테스트 전략·브라우저 검수 | 일부 맞음 | BE 테스트 문서는 없다. 특히 실행 명령·증거 형식, 보안 필터를 거치는 요청 테스트 방법이 빠져 있다. 브라우저 검수는 PL 실행 확인과 사용자 검수 항목으로 이미 나뉘어 있다. FE 테스트 문서의 착수 전 문구는 맞는 지적이다 |
| 6. 과거 보고서 구분 | 맞음 (처방은 과함) | `2026-12-01-project-setup-status.md`에 이미 처리된 CTO 반영이 대기로 남아 있다 |

### 확인 범위
- 메인 세션이 파일로 직접 확인: `validateTest` 코드, 두 문서의 승인 문장, `pa.md`·`pa.js`·`pl.md`의 커밋·자동 수정 규칙, BE에 `springSecurity` 언급이 없는 것, FE 테스트 문서 문구, `settings.json`의 항목.
- CTO 보고에만 있고 메인 세션이 다시 실행하지 않은 것: `guard-protected.js`를 입력 JSON으로 실행한 결과(차단 종료 2, 허용 종료 0), step hook의 기록 위치 확인.

## 3. 결정 추천

### 3.1 승인 추천 5건

| 제안 id | 변경 요약 | 대상 | 우선순위 |
|---|---|---|---|
| `approval-owner-wording` | API 계약 변경과 native query를 "CTO 제안 → 사용자 승인"으로 통일. PL은 요청과 영향 정리 | `01-roles.md`, BE `persistence/01-repository.md` | auth 전 |
| `be-test-guide` | BE 테스트 문서 1개 추가. 보안 필터 예제는 "검증 전" 표시 | BE `docs/test/01-test.md`(신규), BE `CLAUDE.md`, `docs/README.md` | auth 전 |
| `fe-test-doc-current` | FE 테스트 문서의 착수 전 문구 정리 | FE `docs/test/01-unit-test.md` | 낮음 |
| `cto-approval-cancel-resume` | 재개 때 diff 확인, 취소 때 되돌릴지는 사용자 결정 | `04-cto-approval.md` | 낮음 |
| `reports-point-in-time` | 과거 보고서의 미결 항목은 현재 상태 확인 후 진행 | `02-workflow.md` | 낮음 |

### 3.2 수정 요청 추천 2건

#### (1) `workflow-pa-recall`: 빌드 실패의 자동 수정이 막힐 수 있음
- **현재 제안:** 이전 worktree에 커밋하지 않은 변경이 있으면 PA를 다시 호출하지 않는다.
- **문제:** `pa.md`는 "지시서의 브랜치에 커밋한다"고만 하고, 실패했을 때도 커밋하라고 명시하지 않는다. `pa.js`는 `commit`이 `pass`가 아니면 커밋을 검사하지 않는다. PA가 빌드에 실패하고 커밋 없이 끝나면, 기존의 "빌드·테스트 실패 자동 수정 1회"를 실행할 수 없다.
- **추천 수정:** PA가 실패·보류로 끝날 때도 변경이 있으면 자기 브랜치에 **미완료임을 표시해 커밋**하고 커밋 해시를 보고한다. 커밋할 수 없으면 worktree를 보존하고 사용자에게 보고한다. 비밀값 파일은 커밋하지 않는다.

#### (2) `harness-hook-change-test`: 일부 설정 변경은 완료 처리가 불가능
- **현재 제안:** `.claude/hooks/`나 `.claude/settings.json`을 바꾸면 바뀐 동작마다 통과 1건과 차단 1건을 hook 파일 실행으로 확인한다. 못 하면 `applied`로 보고하지 않는다.
- **문제:** `settings.json`에는 `hooks` 외에 `worktree`도 있다. `worktree.baseRef`처럼 허용·차단 동작이 없는 설정은 이 조건을 만족할 수 없다.
- **추천 수정:** 통과·차단 실행 확인은 **hook 동작 변경에만** 적용한다. 그 밖의 설정은 효과를 확인할 방법과 결과를 기록한다(예: PA의 시작 커밋 확인). 검증하지 못하면 완료 처리하지 않는 원칙은 유지한다.

## 4. 받지 않은 리뷰 처방

| 처방 | 받지 않은 이유 |
|---|---|
| 모든 hook 변경에 5가지 사례 필수, 전용 테스트 | 바뀐 동작의 통과·차단 확인으로 줄였다. 별도 테스트 스크립트·폴더는 관리 대상이 늘어난다 |
| 모든 PA 호출에 `baseCommit`과 실행 번호 | 첫 호출에서는 효과를 확인하지 못했다. 재호출에 필요한 정보만 남겼다 |
| 취소·부분 적용의 상황별 상세 규칙, 자동 원복 | 기존 도구(`git diff`, `-r2` 제안, `decision.json`)를 쓰는 짧은 규칙으로 충분하다 |
| 외부 API 테스트 방식 | 1차에 AI 연동이 없다 |
| 브라우저별 검수 시나리오·결과 기록 | 로컬 전용, 사용자 1명인 현재 규모에 과하다 |
| 보고서 기준 커밋 명시·완료 상태 갱신·진행 현황 문서 지정 | 보고서를 계속 관리하는 비용이 든다. 읽는 쪽 규칙 한 줄로 대신한다 |

## 5. 참고 사항

- 같은 파일을 고치는 제안: `harness-hook-change-test`와 `cto-approval-cancel-resume`(`04-cto-approval.md`), `workflow-pa-recall`과 `reports-point-in-time`(`02-workflow.md`). CTO 분석상 고치는 위치가 달라 따로 결정할 수 있다.
- 위 규칙들은 문서와 에이전트 지시일 뿐 hook이 강제하지 않는다.
- **이번 리뷰 범위 밖이지만 auth 전에 정리할 불일치:** `04-data-model.md` §3은 재발급 실패 때 Refresh Token 행을 삭제한다고 하고, `02-architecture.md` §4.3은 401과 쿠키 삭제만 한다(만료 행은 로그인할 때 삭제). 아직 제안을 만들지 않았다.
- auth는 대기 중이다.

## 6. 결정할 때

제안별로 **승인 / 반려 / 수정 요청** 중 하나를 알려준다. "추천대로"는 3.1의 5건 승인·반영, 3.2의 2건 수정 요청(`-r2` 작성)을 뜻한다. `-r2` 승인과 `develop` 병합은 다시 확인받는다.

## 7. 제안 원문

아래는 각 `docs/reports/cto/proposals/<id>/proposal.json`의 내용을 그대로 옮긴 것이다. 3.2의 수정 추천은 반영돼 있지 않다.

### 7.1 approval-owner-wording (메인 세션 추천: 승인)

**'PL 승인'·'CTO 승인' 표현을 '사용자 승인'으로 맞춘다 (API 계약 변경, native query)**

- 대상 파일: `docs/ai-process/01-roles.md`, `cashnest-backend/docs/persistence/01-repository.md`

#### 이유

역할 문서 한 곳은 'API 계약 변경은 PL 승인이 필요하다'고 쓰고, 작업 절차는 계약을 CTO가 문서화하고 사용자가 승인한다고 쓴다. PA나 PL이 'PL이 승인했으니 계약을 바꿔 구현해도 된다'고 읽을 수 있다. 같은 문제가 BE Repository 문서에도 있다. 'native query는 CTO 승인을 받는다'는 CTO 지침의 '당신의 동의는 승인이 아니다'와 맞지 않는다. 결정은 사용자가 한다는 원칙에 맞게 두 문장만 고친다.

#### 바뀔 내용

~~~~text
[docs/ai-process/01-roles.md] 소통 규칙의 'PA는 자기 작업 단위만 작업한다 ...' 항목 끝 문장 '계약 변경은 PL 승인이 필요하다.'를 다음으로 바꾼다:
'API 계약 변경이 필요하면 PL이 필요성과 영향 범위를 정리해 CTO에게 요청한다. CTO가 제안하고 사용자가 승인한 뒤 문서와 구현에 반영한다.'

[cashnest-backend/docs/persistence/01-repository.md] 규칙 3의 첫 문장 'native query가 꼭 필요하면(QueryDSL로 표현할 수 없는 경우) CTO 승인을 받는다.'를 다음으로 바꾼다:
'native query가 꼭 필요하면(QueryDSL로 표현할 수 없는 경우) 구현을 멈추고 PL을 통해 CTO에게 요청한다. CTO가 제안하고 사용자가 승인한 뒤 쓴다.'
(❌ 예제의 주석 '승인 없는 native query'는 그대로 둔다.)
~~~~

#### CTO 추천

승인. auth topic 착수 전에 적용한다. 외부 리뷰의 추천 문장과 뜻이 같고, 요청 경로(PL을 통해 CTO에게)를 기존 역할 문서 35행에 맞췄다.

#### 대안

(1) 01-roles.md만 고침: native query 문장은 남지만 실제로 쓰일 일이 드물다. 같은 종류의 모순이라 함께 고치는 편이 낫다. (2) 'PL 승인'을 남기고 'PL은 계약 문서와 다른 구현을 승인할 수 없다'를 덧붙임: 문장이 늘고 PL 승인이 무엇을 뜻하는지 더 모호해진다.

#### 반려하면

계약 변경과 native query의 승인 주체가 문서마다 다르게 남는다. PL이나 CTO의 동의만으로 계약과 다른 구현이 들어갈 수 있다.

### 7.2 be-test-guide (메인 세션 추천: 승인)

**BE 테스트 문서 추가 (실행 명령, 실제 DB, 필수 대상, 보안 필터 적용)**

- 대상 파일: `cashnest-backend/docs/test/01-test.md`, `cashnest-backend/CLAUDE.md`, `docs/README.md`

#### 이유

FE에는 테스트 문서(cashnest-frontend/docs/test/01-unit-test.md)가 있지만 BE에는 없다. BE 테스트 규칙은 입력 검증, DTO record, 데이터 모델, 아키텍처에 흩어져 있고, 다음 두 가지는 어디에도 없다. (1) 실행 명령과 PA·PL이 test 증거로 쓸 내용(FE는 `npm test`로 정해져 있다). (2) 인증·CSRF·소유권을 확인하는 요청 테스트를 어떻게 만드는가. 지금 있는 요청 테스트(NotFoundResponseTest)는 `MockMvcBuilders.webAppContextSetup(context).build()`로 만들어 Spring Security 필터를 거치지 않는다. auth topic의 PA가 이 형태를 그대로 따라 CSRF 403·인증 401 테스트를 쓰면 보안 필터를 거치지 않은 요청을 테스트하게 된다.
외부 리뷰가 제안한 항목 중 '외부 API를 실제 호출하지 않는 방식'은 1차에 AI 연동이 없어(02-architecture.md 5행) 넣지 않는다. 마이그레이션·DTO 경계값은 이미 있는 문서를 링크만 한다. 내용을 반복하지 않아 문서는 짧게 유지한다.

#### 바뀔 내용

~~~~text
[cashnest-backend/docs/test/01-test.md] 새 파일. 내용 전체:

# 테스트 (JUnit 5, Testcontainers)

- 실행: `cashnest-backend`에서 `./gradlew test`. Docker가 실행 중이어야 한다(Testcontainers). PA·PL의 test 증거는 이 명령의 종료 코드와 결과(테스트 수, 실패한 테스트 이름)다. 상세 결과는 `build/reports/tests/test/index.html`.
- DB를 쓰는 테스트는 `@SpringBootTest` + `@Import(TestcontainersConfiguration.class)`로 실제 PostgreSQL(`postgres:16-alpine`)에서 실행한다. 스택에 없는 DB(H2 등)는 쓰지 않는다. 프로파일은 지정하지 않는다(접속 정보는 `@ServiceConnection`이 넣고, `local` 전용 테스트 계정은 생기지 않는다).
- 필수 대상(세부 규칙은 링크한 문서를 따른다):
  1. DTO 제약의 경계값: [입력 검증의 테스트](../dto/03-validation.md)
  2. API 요청: 성공 응답, 잘못된 요청의 400, 인증이 필요한 API의 401, CSRF 헤더 없는 POST·PUT·DELETE의 403, 다른 회원 리소스의 404([API 계약 §1](../../../docs/project/03-api-contract.md))
  3. 직접 작성한 쿼리와 projection의 실행 결과: [DTO record 규칙 3](../dto/01-record.md)
  4. `docs/project/`의 '필수 테스트' 항목(마이그레이션, 테스트 계정 등): 해당 topic에서 만든다

## 규칙 1. 인증·CSRF를 거치는 요청 테스트는 보안 필터를 적용한다

> ⚠ 검증 전: auth topic에서 아래 예제로 403·401이 실제로 나오는지 확인한 뒤 표기를 지운다.

✅ 올바른 예
```java
// user/controller/AuthControllerTest.java
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AuthControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    void loginWithoutCsrfHeaderReturnsForbidden() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "user@example.com", "password": "abcd1234!@#$"}
                                """))
                .andExpect(status().isForbidden());
    }
}
```

❌ 금지 예
```java
// ❌ 보안 필터 없이 만든 MockMvc: CSRF·인증 검사를 거치지 않아 403·401 테스트가 의미 없다
mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
```

보안과 무관한 응답 형식 테스트(예: `global/error/handler/NotFoundResponseTest`)는 필터 없이 만들어도 된다.

[cashnest-backend/CLAUDE.md] '## 문서' 목록 끝에 추가: '- [test/01-test.md](docs/test/01-test.md) — 테스트 실행, 실제 DB, 필수 대상, 보안 필터 적용'

[docs/README.md] '하위 프로젝트 문서'의 BE 목록 끝(security/01-cookie-auth.md 다음)에 추가: '  - [test/01-test.md](../cashnest-backend/docs/test/01-test.md) — BE 테스트 실행, 실제 DB, 필수 대상, 보안 필터 적용'
~~~~

#### CTO 추천

승인. auth topic 착수 전에 적용한다. 규칙 1은 ⚠ 검증 전으로 두고 auth PA가 확인한 결과로 표기를 지운다.

#### 대안

(1) 외부 리뷰안(DTO·서비스·Repository·인증·마이그레이션·외부 API·실행 명령을 모두 담은 테스트 전략 문서): 한 곳에서 다 보이지만 기존 문서 내용을 반복하고, 1차에 없는 외부 API 항목이 들어간다. (2) 새 파일 대신 BE 스택 문서 §3 표에 '테스트' 행 추가: 파일은 늘지 않지만 예시 코드를 넣을 자리가 없어 피드백(2026-11-30, 규칙마다 예시 코드)과 맞지 않는다. (3) auth PL 지시서에만 적음: 문서는 그대로지만 이후 topic마다 반복해야 한다.

#### 반려하면

BE test 증거의 형식은 PA마다 달라질 수 있고, 보안 필터 없이 만든 요청 테스트가 리뷰 전까지 발견되지 않을 수 있다.

### 7.3 fe-test-doc-current (메인 세션 추천: 승인)

**FE 테스트 문서에서 project-setup 착수 전 문구를 현재 상태로 정리**

- 대상 파일: `cashnest-frontend/docs/test/01-unit-test.md`

#### 이유

FE 테스트 문서에 project-setup 전에 쓴 문구 두 개가 남아 있다. '버전은 project-setup에서 확인해 고른다'는 이미 버전을 골라 스택 문서에 적었고, 'project-setup에서 테스트를 1개 이상 만든다(테스트 파일이 없을 때 종료 코드는 확인 필요)'는 이미 테스트가 생겨 더 이상 할 일이 아니다. 남겨 두면 다음 PA가 버전을 다시 고르거나 끝난 확인을 다시 할 수 있다.

#### 바뀔 내용

~~~~text
[cashnest-frontend/docs/test/01-unit-test.md]
(1) 3행 '버전은 project-setup에서 확인해 고른다.'를 '버전은 [스택 문서의 고른 버전](../01-stack-and-structure.md)을 따른다.'로 바꾼다.
(2) 14행 '- project-setup에서 설정과 함께 테스트를 1개 이상 만든다(테스트 파일이 없을 때 `vitest run`의 종료 코드는 확인 필요).'를 지운다.
~~~~

#### CTO 추천

승인. 급하지 않으므로 다른 승인과 함께 적용하면 된다.

#### 대안

(1) 14행을 지우지 않고 '(project-setup에서 완료)'를 덧붙임: 기록은 남지만 규칙 문서에 이력이 쌓인다. 이력은 git과 보고서에 있다. (2) 그대로 둠: 변경이 없지만 오래된 지시가 남는다.

#### 반려하면

끝난 착수 지시가 규칙처럼 남는다. 영향은 작다.

### 7.4 cto-approval-cancel-resume (메인 세션 추천: 승인)

**승인 취소와 일부만 적용한 뒤 다시 적용하는 방법을 승인 절차에 적는다**

- 대상 파일: `docs/ai-process/04-cto-approval.md`

#### 이유

승인 절차는 '일부만 적용했거나 실패하면 승인이 열린 상태로 남는다'까지만 적혀 있다. 다음 두 경우의 처리가 없다. (1) 다시 적용할 때: CTO가 이미 바뀐 부분을 어떻게 확인하는지, 승인 뒤 다른 변경으로 대상 문장이 달라졌으면 어떻게 하는지. (2) 사용자가 승인을 취소할 때: 누가 무엇을 기록하는지, 이미 수정된 파일은 어떻게 하는지. hook 동작상 메인 세션이 decision.json을 rejected로 바꾸면 다음 CTO 단계에서 resolved로 닫히지만, 이미 바뀐 파일은 그대로 남는다.
외부 리뷰의 처방 중 자동 원복이나 상태 관리 체계는 넣지 않는다. 기존 도구(git diff, decision.json, -r2 제안)로 처리하는 두 항목만 더한다.

#### 바뀔 내용

~~~~text
[docs/ai-process/04-cto-approval.md] 2절의 항목 '승인은 `applied`가 기록될 때까지 유효하다. 일부만 적용했거나 실패하면 열린 상태로 남는다.' 끝에 이어 쓴다:
'다시 적용할 때 CTO는 대상 파일의 `git diff`로 이미 반영된 부분을 확인하고 남은 부분만 적용한다. 승인 뒤 다른 변경으로 대상 문장이 달라져 승인한 내용을 그대로 적용할 수 없으면 수정하지 않고 `<id>-r2`를 만든다.'
그 다음에 항목을 추가한다:
'- 사용자가 승인을 취소하면 메인 세션이 `decision.json`을 `rejected`로 바꾸고 `note`에 취소 사유를 쓴다. 이미 수정된 대상 파일은 `git diff`로 사용자에게 보여주고, 되돌릴지는 사용자가 정한다(되돌리기는 메인 세션이 한다).'

hook 코드는 바꾸지 않는다. 이 규칙은 hook이 강제하지 않는다.
~~~~

#### CTO 추천

승인하되 급하지 않다. auth 착수와 무관하므로 다른 승인과 함께 적용하면 된다. harness-hook-change-test도 같은 파일 2절을 고치므로 함께 승인되면 한 번에 적용한다.

#### 대안

(1) 외부 리뷰안(취소, 승인 후 다른 작업의 대상 파일 변경, 일부 수정 후 중단, 재개 확인 주체를 모두 상황별로 기술): 빠짐은 적지만 아직 일어난 적 없는 상황을 길게 적게 된다. (2) decision.json에 `cancelled` 값 추가: 취소와 반려를 구분하지만 proposals.js·cto.js 변경과 리뷰가 필요하다. (3) 그대로 둠: 실제로 일어났을 때 사용자에게 묻는다. 변경은 없지만 그때마다 처리 방법을 새로 정해야 한다.

#### 반려하면

취소·부분 적용이 생기면 그때 사용자와 처리 방법을 정한다. 지금 작업에는 영향이 없다.

### 7.5 reports-point-in-time (메인 세션 추천: 승인)

**보고서는 작성 시점의 기록이며, 과거 보고서의 미결 항목은 현재 상태를 확인한 뒤 진행한다**

- 대상 파일: `docs/ai-process/02-workflow.md`

#### 이유

project-setup 진행 현황 보고서는 'T6 CTO 문서 반영: 대기'로 끝나 있지만, 그 뒤 문서 반영 제안이 승인·적용됐다. 보고서를 고치지 않는 것은 문제가 아니지만, 다음 작업의 PM·PL이 이 보고서를 읽고 미결 항목을 다시 수행할 수 있다. 외부 리뷰는 기준 커밋 명시, 종료 상태·후속 링크 갱신, 지정된 진행 현황 문서를 제안했지만, 보고서를 계속 갱신하거나 새 현황 문서를 두는 것은 이 프로젝트에 비해 관리 비용이 크다. 읽는 쪽의 규칙 한 줄로 충분하다.

#### 바뀔 내용

~~~~text
[docs/ai-process/02-workflow.md] §5의 마지막 항목 다음에 추가:
'- 보고서는 작성 시점의 기록이며 나중에 고치지 않아도 된다. 과거 보고서의 대기·미결 항목은 현재 문서와 git 상태로 처리 여부를 확인한 뒤 진행한다.'
~~~~

#### CTO 추천

승인하되 급하지 않다. workflow-pa-recall도 같은 파일(§1)을 고치므로 함께 승인되면 한 번에 적용한다.

#### 대안

(1) 외부 리뷰안(보고서에 기준 커밋·작성 시점 명시, 종료 시 완료 표시나 후속 링크, 진행 현황 문서 지정): 상태가 분명해지지만 보고서를 계속 관리해야 하고 새 문서가 생긴다. (2) PM이 topic을 닫을 때 현황 보고서 끝에 '종료' 한 줄을 남기도록 pm.md에 추가: 비용은 작지만 이미 끝난 보고서에는 적용되지 않는다. (3) 그대로 둠: 영향은 작지만 오래된 '대기'를 다시 수행할 위험이 남는다.

#### 반려하면

과거 보고서의 미결 항목을 다시 수행하는지는 각 역할의 판단에 맡겨진다. 영향은 작다.

### 7.6 workflow-pa-recall (메인 세션 추천: 수정 요청, 3.2 참조)

**PA를 다시 호출할 때 기존 PA 브랜치에서 이어서 작업하는 절차**

- 대상 파일: `docs/ai-process/02-workflow.md`, `.claude/agents/pl/pl.md`, `.claude/agents/pa/pa.md`

#### 이유

PL은 자동 수정 1회, 질문에 대한 답, 다른 PA 응답 전달 때 PA를 다시 호출한다. 그런데 지금 PA 규칙은 첫 호출만 가정한다. 다시 호출된 PA는 새 worktree에서 'HEAD == develop-<topic>'을 확인한 뒤 '지시서의 브랜치를 만든다'. 이때 두 가지가 맞지 않는다. (1) 브랜치 develop-<topic>-PA<N>은 이미 있어 새로 만들 수 없고, 이전 worktree가 그 브랜치를 체크아웃하고 있으면 git이 다른 worktree에서 체크아웃하는 것을 거부한다. (2) 그사이 PL이 다른 PA를 병합했으면 develop-<topic>은 앞으로 갔지만 이 PA 브랜치는 이전 기준이라, '최신 커밋과 같은지' 비교 자체가 재호출의 기준으로 맞지 않는다. auth topic은 BE·FE와 보안 리뷰가 있어 자동 수정이 쓰일 가능성이 높다.
외부 리뷰의 '다른 PA 병합으로 첫 시작 확인이 정상 worktree에서도 어긋난다'는 지적은 현재 흐름에서 발생 경로를 확인하지 못했다. PL은 develop-<topic>을 메인 폴더에 체크아웃한 채 병합하고, PA worktree는 호출 시점의 그 HEAD에서 만들어지므로 첫 호출에서는 둘이 같다. 그래서 지시서의 baseCommit 고정은 넣지 않고 재호출만 다룬다.

#### 바뀔 내용

~~~~text
[docs/ai-process/02-workflow.md] §1의 5번 항목 끝에 추가:
'PA를 다시 호출할 때(자동 수정, 질문에 대한 답, 보류 뒤 재개)는 기존 PA 브랜치에서 이어서 작업한다. PL은 이전 worktree에 커밋하지 않은 변경이 없는지 확인하고(`git -C <worktree> status --porcelain`의 출력이 비어 있어야 한다) 그 worktree만 제거한 뒤(브랜치는 남긴다), 지시서에 `resume: develop-<topic>-PA<N> <마지막 커밋>`과 자동 수정 사용 여부를 적는다. 커밋하지 않은 변경이 있으면 다시 호출하지 않고 보고한다. 다시 호출된 PA는 위 시작 확인 대신 그 브랜치를 체크아웃하고 HEAD가 적힌 커밋과 같은지 확인한다.'

[.claude/agents/pl/pl.md] 책임 4번 끝에 추가: '다시 호출할 때는 `docs/ai-process/02-workflow.md` §1-5의 재호출 절차를 따른다.'

[.claude/agents/pa/pa.md] 규칙의 첫 항목 끝에 추가: '지시서에 `resume: <브랜치> <커밋>` 줄이 있으면 이 확인 대신 `git checkout <브랜치>`를 실행하고 `git rev-parse HEAD`가 그 커밋과 같은지 확인한다. 다르면 구현하지 말고 두 값을 PL에게 보고한다.'

hook 코드는 바꾸지 않는다. pa.js의 커밋 검사(PA 브랜치의 최신 커밋이며 develop-<topic>에 없는 새 커밋)는 재호출에도 그대로 맞는다. 이 절차는 에이전트 지시로만 적용되며 hook이 강제하지 않는다.
~~~~

#### CTO 추천

승인. auth topic 착수 전에 적용한다. 첫 재호출 때 PL이 worktree 제거·체크아웃이 문서대로 되는지 보고에 남기고, 다르면 CTO가 고친다.

#### 대안

(1) 외부 리뷰안(지시서에 baseCommit, 실행 번호, 재개 시 마지막 커밋·미커밋 변경·남은 검증·자동 수정 횟수 확인): 더 꼼꼼하지만 첫 호출의 baseCommit은 위 이유로 효과가 확인되지 않았고, 항목이 늘어 지시서가 길어진다. 이 제안은 그중 재호출에 필요한 것(마지막 커밋, 미커밋 변경, 자동 수정 여부)만 남겼다. (2) 재호출은 새 브랜치 PA<N+1>을 develop-<topic>에서 만들고 이전 커밋을 cherry-pick: 체크아웃 충돌은 없지만 브랜치가 늘고 병합·삭제 규칙이 복잡해진다. (3) 재호출을 금지하고 매번 사용자에게 보고: 단순하지만 자동 수정 1회 규칙이 사실상 쓰이지 않는다.

#### 반려하면

PA 재호출 때 브랜치 생성·체크아웃이 실패하거나 PA가 기준 불일치로 멈춘다. 자동 수정 1회가 실제로는 사용자 보고로 끝난다.

### 7.7 harness-hook-change-test (메인 세션 추천: 수정 요청, 3.2 참조)

**hook·설정을 바꿀 때 적용한 쪽이 hook을 직접 실행해 확인한다**

- 대상 파일: `docs/ai-process/04-cto-approval.md`

#### 이유

hook(.claude/hooks/)은 보호 경로라 PA는 바꿀 수 없고, 실제로는 CTO(승인 제안) 또는 메인 세션(사용자 지시)이 바꾼다. 그런데 이 두 경로에는 실행 확인 규칙이 없다. CTO 단계는 success에 pass가 필요한 항목이 없고(03-step-feedback.md 2절 표), PL을 거치더라도 변경 파일이 .claude/뿐이면 test를 na로 둘 수 있다. 그래서 차단 로직이 깨져도(예: 막아야 할 쓰기를 통과시킴) 리뷰 글 읽기만으로 끝날 수 있다.
외부 리뷰는 허용·거부, 승인 없음, 잘못된 입력, 기록 누락, Windows·worktree 경로를 모든 변경에 필수로 제안했지만, 이 프로젝트의 hook 변경 빈도에 비해 과하다. 바뀐 동작에 대해서만 통과 1건·차단 1건을 실행하고, 경로 처리를 바꿀 때만 Windows·worktree 경로를 넣는다. 별도 테스트 스크립트나 테스트 폴더는 만들지 않는다.

#### 바뀔 내용

~~~~text
[docs/ai-process/04-cto-approval.md] 2절의 마지막 항목('반려된 제안은 ...') 다음에 아래 3개 항목을 추가한다.
'- `.claude/hooks/`나 `.claude/settings.json`을 바꾸는 제안은 `change`에 확인할 사례를 적는다. 바뀐 동작마다 통과 1건과 차단(또는 보완 요구) 1건 이상이다. 경로 처리를 바꾸면 Windows 경로(`\`)와 worktree 경로(`.claude/worktrees/<name>/`) 사례를 넣는다.
- 적용한 뒤 CTO는 사례마다 입력 JSON을 Write로 임시 폴더에 만들고 `node <hook 파일> < <입력 파일>`로 실행한다. step hook은 기록 파일을 쓰므로 `CLAUDE_PROJECT_DIR`을 임시 폴더로 지정한다(이때 git 브랜치·커밋 검사는 확인할 수 없으므로 그렇게 적는다). 명령, 종료 코드, 출력을 `docs` evidence에 쓴다. 실행하지 못했거나 결과가 기대와 다르면 `applied`로 보고하지 않는다.
- 메인 세션이 사용자 지시로 hook·설정을 직접 고칠 때도 같은 사례를 실행해 결과를 사용자에게 보여준다.'

hook 코드는 바꾸지 않는다. 이 규칙은 문서와 CTO 지시로만 적용되며 hook이 강제하지 않는다.
~~~~

#### CTO 추천

승인. 다음 hook 변경부터 적용한다. hook 강제(아래 대안 2)는 이 규칙이 실제로 빠지는 일이 생기면 그때 검토한다.

#### 대안

(1) 외부 리뷰안 그대로(모든 hook 변경에 5가지 사례 필수, 실패 시 완료 처리 금지): 빠짐이 적지만 작은 수정에도 비용이 크다. (2) cto.js가 applied 제안의 files에 .claude/hooks/·.claude/settings.json이 있으면 `harness-test` check의 pass를 요구: 누락을 hook이 막지만 hook 변경과 그 변경의 Reviewer 리뷰가 필요하다. (3) .claude/hooks/test/에 사례 스크립트를 두고 `node`로 일괄 실행: 회귀 확인이 쉬워지지만 새 파일·관리 대상이 생기고 PA 금지 규칙(스크립트로 감싸기)과 헷갈릴 수 있다. (4) 03-step-feedback.md의 test 예외에서 .claude/ 변경을 빼기: PL·PA는 .claude/를 바꾸지 못하므로 실제 변경 경로(CTO·메인 세션)를 잡지 못한다.

#### 반려하면

hook 변경은 지금처럼 글 검토(Reviewer)만으로 확인된다. 차단 로직이 깨지면 다음 작업에서 막혀야 할 수정이 통과한 뒤에야 알게 된다.
