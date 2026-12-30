# 앞 지적에 대한 회신
F6~F15를 원문과 대조했고 모두 타당해 수용했다. 고친 내용은 `git diff`와 아래 원문에 있다. 제안과 다르게 고친 곳만 적는다.
- F6: 'Markdown' 대신 저장소에서 쓰는 'md'를 썼다. 기술 추천안 행을 2절 표에도 더했다.
- F9: 성공 조건은 exec-options.md 1절의 '응답 확인 조건' 한 곳에 두고 SKILL.md 5절이 가리키게 했다.
- F14: cto.md의 예시 두 개에 검토 기록과 생략 이유를 넣었다.

# 되물은 것에 대한 답
- F11: 있다. 제안에 '측정 뒤 채울 자리'를 만들어 승인받고, 적용할 때 보고서의 값만 채운 사례가 여러 건이다. 허용 범위는 제안이 미리 정한 자리뿐이다.
- F10: 해석이 맞다. Reviewer는 직접 확인한 근거가 있으면 이견이 남아도 판정하고, 이견을 보고서에 적는다. 무조건 넘기는 것이 아니다.

# 질문
1. F6~F15의 수정이 지적을 해소했는가? 풀리지 않은 것만 findings에 같은 번호로 적어 달라.
2. 이번 수정으로 새로 생긴 모순이나 어색한 문장이 있는가?
3. 반대로, 이 지침이 지나치게 무겁거나 형식에 치우쳐 실제로 지켜지지 않을 곳이 있는가?

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. 취향 차이는 지적하지 않는다.

# 원문: SKILL.md
---
name: codex-consult
description: Codex(codex exec)와 근거를 주고받으며 함께 검토하는 방법. CTO가 md 문서의 변경안이나 기술 추천안을 정하기 전과 Reviewer가 최종 판정을 내리기 전에 사용한다.
---

# Codex와 함께 검토하기

Codex는 다른 관점에서 함께 고민하는 상대다. 의견을 한 번 받고 끝내지 않고, 서로 묻고 답하며 결론을 만든다. 호출 명령과 옵션은 [exec-options.md](references/exec-options.md)에 있다.

## 1. 지킬 것

1. **응답을 끝까지 듣는다.** 답을 받기 전에는 작업을 끝내거나 안을 고르지 않는다. 호출이 실패하면 5절을 따른다.
2. **일방적으로 통보하지 않는다.** Codex의 지적마다 수용, 반박, 추가 질문 중 하나로 답하고 이유를 보낸다. Codex가 되물으면 답한다.
3. **근거를 함께 보낸다.** Codex는 이 세션의 대화를 모른다. 여기서만 아는 사실, 사용자 결정, 이유를 요청에 직접 적는다.
4. **의견을 그대로 옮기지 않는다.** 지적한 파일과 줄을 직접 확인하고 판단한다. 동의했다는 것은 근거가 아니다.
5. **결정 권한은 그대로다.** Codex의 동의는 사용자 승인이나 리뷰 통과가 아니다. 파일은 Claude 역할이 자기 권한 안에서 고치고 Codex는 읽기만 한다.
6. **비밀값과 개인정보를 보내지 않는다.** 요청 내용과 Codex가 읽은 파일은 외부 서비스(OpenAI)로 간다. `.env`, 키, 토큰, 실제 사용자 데이터는 요청에 넣지 않고, 읽지 말라고 요청에 적는다.

## 2. 언제 묻는가

| 역할 | 시점 | 묻는 것 |
|---|---|---|
| CTO | `proposal.json`을 확정하기 전 | 한글 문장의 구문과 형식, 다른 문서와의 모순, 빠진 대안과 위험 |
| CTO | 승인된 제안에서 적용할 때 채우기로 한 문장이나 측정값을 대상 파일에 쓰기 전 | 문장의 구문과 형식, 근거와의 일치 |
| CTO | 기술 추천안을 정하기 전 | 근거의 허점, 놓친 대안과 위험 |
| Reviewer | 판정을 내리기 전 | 빠진 테스트, 틀린 단언, 놓친 결함, 자기 지적이 맞는지, 문서와 코드의 일치 |

승인된 문장을 글자 그대로 옮기기만 할 때는 다시 묻지 않는다. 승인 범위를 벗어나는 내용은 Codex가 권해도 바로 고치지 않고, 새로 제안해 사용자 승인을 받는다.

## 3. 요청에 넣을 것

Codex가 요청 파일과 저장소만 보고 답할 수 있어야 한다. 첫 요청에는 아래 제목을 그대로 쓰고, 해당하는 내용이 없으면 '없음'과 이유를 적는다. 이어서 물을 때는 앞 지적에 대한 회신, 달라진 근거와 검토 대상, 추가 질문만 적는다.

```markdown
# 목적
무엇을 결정하거나 확인하려는지, 답을 어디에 쓰는지

# 배경
이 세션에서만 아는 사실과 진행 상황

# 이미 정해진 것
사용자 결정과 날짜, 바꿀 수 없는 조건과 그 이유

# 근거
읽을 파일 경로와 줄, 기준 브랜치와 커밋, 실행한 명령과 결과. 확인한 사실과 추정을 나눠 적는다

# 검토 대상
파일 경로나 문장 전문. 아직 파일에 없는 문장은 여기에 그대로 붙인다

# 내 생각과 자신 없는 점
지금 판단과 이유, 확인하지 못한 것

# 질문
번호를 붙인 구체적인 질문. 'OK인가요?'처럼 근거 없이 답할 수 있는 질문은 쓰지 않는다

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. 확인하지 못한 것은 추정이라고 적는다
한글 파일은 UTF-8로 읽는다. 읽지 못한 파일이 있으면 추측하지 말고 unverified에 적는다
```

한글 문장을 검토받을 때는 질문에 다음을 넣는다: 문법과 호응, 뜻이 둘로 읽히는 곳, 불필요하게 어려운 말, 용어와 문체의 통일, 표·목록·링크 형식, 고친 뒤에도 원래 뜻이 유지되는지. 기준 문서가 있으면 경로를 함께 적는다.

## 4. 주고받는 순서

1. 요청을 쓰고 새 대화를 시작한다. 출력의 `thread_id`를 적어 둔다.
2. 응답을 모두 읽고 지적마다 파일이나 출처를 직접 확인한다. 답하지 않은 질문이 있는지, Codex가 검토 대상을 실제로 읽었는지도 본다.
3. 같은 대화로 답을 보낸다(`codex exec resume <thread_id>`). 지적 번호마다 다음을 적는다.
   - 수용: 판단을 어떻게 바꿨는지. 문안을 바꿨으면 고친 문장, 파일을 고쳤으면 diff를 함께 적는다. Reviewer는 보고서에 넣을 지적과 근거를 적는다
   - 반박: 따르지 않는 이유와 근거
   - 추가 질문: 이해하지 못한 것, 새로 생긴 고려점
4. 끝나는 조건을 만족할 때까지 2~3을 되풀이한다. **첫 응답에 대한 답과 그 회신까지가 최소 한 번의 왕복이다.** 지적이 없어도 자신 없는 점이나 반대로 볼 만한 점을 한 번 더 묻는다.

끝나는 조건:
- 모든 지적에 답했고, Codex가 그 답을 확인했으며, 양쪽의 질문이 남지 않았다.
- 끝내 의견이 갈린 쟁점은 그 쟁점의 논의만 끝낼 수 있다. 같은 쟁점에서 새 근거 없이 같은 주장이 두 번 연속 오간 경우이며, 표현만 바꾼 주장은 새 근거가 아니다. 남은 질문과 다른 지적은 계속 검토한다.

이견이 남으면 합의한 것처럼 적지 않고 두 의견과 근거를 나란히 적는다. 자기 권한 안의 일은 직접 확인한 근거로 스스로 판단한다. 판단할 정보나 권한이 부족하면 `blocked`로 보고해 호출자에게 넘긴다. 사용자가 정할 일은 메인 세션이 사용자에게 묻는다.

## 5. 응답을 받지 못했을 때

- 오래 걸리면 기다린다. 백그라운드로 돌렸으면 끝난 것을 확인하기 전에 작업을 마치지 않는다.
- [응답 확인 조건](references/exec-options.md)을 하나라도 만족하지 못하면 오류를 읽고 원인을 고쳐 한 번 다시 부른다.
- 응답은 왔지만 Codex가 판단에 필요한 자료를 확인하지 못했으면, 자료를 보완해 같은 대화로 다시 묻는다.
- 그래도 검토를 마칠 수 없으면(사용 한도, 로그인, 설치 문제 포함) Codex 의견을 지어내거나 생략하지 않는다. 작업을 `blocked`로 보고하고 원인과 필요한 조치를 적는다. Codex 없이 진행할지는 사용자가 정한다.

## 6. 기록

- 역할의 보고서 폴더 아래 `codex/<task>/`에 둔다: CTO는 `docs/reports/cto/codex/<task>/`, Reviewer는 `docs/reports/review/codex/<task>/`. 다른 역할은 `docs/reports/<role>/codex/<task>/`.
- 파일은 순서대로 `01-request.md`, `01-response.json`, `02-request.md`, `02-response.json`으로 둔다.
- 단계 피드백에서 관련 check의 evidence에 기록 폴더, 왕복 횟수, 수용·반박한 지적 수, 남은 이견을 적는다. 사용자에게는 결론에 영향을 준 의견과 남은 이견을 알린다.

# 원문: exec-options.md
# codex exec 호출 방법

> 확인: codex-cli 0.179.0, Windows Git Bash (2026-12-30). 버전이 다르면 `codex exec --help`와 `codex exec resume --help`로 옵션을 확인한다.

## 1. 새 대화

요청은 Write로 파일에 쓰고 표준 입력으로 넘긴다. 긴 요청을 명령에 직접 적으면 따옴표가 깨지고 보호 hook이 본문을 명령으로 오해할 수 있다. 저장소 루트(PA는 자기 worktree)에서 실행한다.

```bash
D='docs/reports/cto/codex/example-task'   # Reviewer는 docs/reports/review/codex/example-task
set -o pipefail
codex exec --sandbox read-only --ignore-user-config \
  -c 'approval_policy="never"' -c 'windows.sandbox="unelevated"' \
  -C "$PWD" --json --output-schema .claude/skills/codex-consult/references/response.schema.json \
  -o "$D/01-response.json" - < "$D/01-request.md" \
  | grep -E '"type":"(thread\.started|turn\.completed|turn\.failed|error)"'
```

- `thread.started`의 `thread_id`가 이어서 물을 때 쓰는 값이다.
- **응답 확인 조건**: 종료 코드가 0이고, `turn.completed`가 나왔고, 이번에 새로 생긴 응답 파일이 올바른 JSON이며, 물은 것마다 답이 있다. 모두 만족해야 응답을 받은 것이다. 응답 파일 이름은 호출마다 새로 정한다. 같은 이름을 다시 쓰면 실패한 호출 뒤에 이전 응답을 새 응답으로 잘못 읽을 수 있다.
- 응답의 `unverified`와 오류 출력도 읽는다. 명령이 거부되거나 실패했으면(예: `blocked by policy`) Codex가 어떤 자료를 확인하지 못했는지 살핀다. 판단에 필요한 자료를 확인하지 못했으면 검토가 끝난 것이 아니다.
- 짧은 질문도 30초 안팎이 걸리고 파일을 읽는 검토는 몇 분이 걸린다. Bash의 `timeout`을 600000으로 둔다. 더 걸리면 백그라운드로 돌리고 끝날 때까지 기다린다.

## 2. 이어서 묻기

```bash
D='docs/reports/cto/codex/example-task'
THREAD_ID='replace-with-thread-id'
set -o pipefail
codex exec resume "$THREAD_ID" --ignore-user-config \
  -c 'sandbox_mode="read-only"' -c 'approval_policy="never"' -c 'windows.sandbox="unelevated"' \
  --json --output-schema .claude/skills/codex-consult/references/response.schema.json \
  -o "$D/02-response.json" - < "$D/02-request.md" \
  | grep -E '"type":"(thread\.started|turn\.completed|turn\.failed|error)"'
```

- `resume`에는 `--sandbox`와 `-C`가 없다. 읽기 전용은 `-c`로 다시 지정하고, 처음과 같은 폴더에서 실행한다.
- `--last`는 쓰지 않는다. 다른 역할이나 다른 창의 대화를 이어갈 수 있다.
- Bash 호출마다 변수가 사라지므로 `D`와 `THREAD_ID`를 매번 지정한다.

## 3. 옵션 고르기

| 옵션 | 쓰는 때 |
|---|---|
| `--sandbox read-only` | 새 대화에서 항상. Codex가 셸로 파일을 고치지 못하게 한다. `resume`에서는 `-c 'sandbox_mode="read-only"'`로 같은 제한을 건다 |
| `--ignore-user-config` | 항상. 개인 설정의 MCP 도구를 뺀다. MCP 도구는 셸 sandbox가 막지 못할 수 있다 |
| `-c 'approval_policy="never"'` | 항상. 비대화형이라 승인 요청에 답할 사람이 없다 |
| `-c 'windows.sandbox="unelevated"'` | Windows에서 항상. 개인 설정을 빼면 이 값도 빠져 읽기 명령까지 모두 거부된다. 넣으면 읽기는 되고 쓰기는 권한 거부로 막힌다 |
| `--json` | 항상. `thread_id`와 완료 여부를 확인한다. 전체 출력은 길어서 위처럼 거른다 |
| `-o` | 항상. 마지막 응답을 파일로 남긴다 |
| `--output-schema` | 항상. 지적과 되묻는 질문을 빠짐없이 다루기 위해 쓴다. 자유로운 토론도 질문만 자유롭게 쓰고 응답은 같은 형식으로 받는다 |
| `-C` | 새 대화에서 작업 폴더를 정한다. worktree의 코드를 검토하면 그 worktree를 지정한다 |
| `-m` | 특정 모델이 필요할 때만. 빼면 CLI 기본 모델이다 |
| `-c 'model_reasoning_effort="high"'` | 구조, 보안, 동시성처럼 어려운 검토. 문장만 볼 때는 `"medium"`으로 충분하다 |
| `--ephemeral` | **이 소통에서는 쓰지 않는다.** 세션이 남지 않아 `resume`이 `no rollout found`로 실패한다 |

- 도움말은 `-c`를 '이전 방식'이라고 안내하지만, `resume`에서 읽기 전용을 지정하는 전용 옵션이 없어 쓴다.
- `--dangerously-bypass-approvals-and-sandbox`, `--sandbox danger-full-access`, `--sandbox workspace-write`는 쓰지 않는다.
- 읽기 전용이라 Codex는 빌드와 테스트를 실행하지 못할 수 있다. 실행한 명령과 결과를 근거로 보낸다.
- Windows에서 Codex가 한글 파일을 읽으면 글자가 깨질 수 있다. UTF-8로 읽으라고 요청에 적고, 한글 문장 검토는 문장 전문을 요청에 함께 붙인다.
- 읽기 전용은 읽기를 막지 않는다. `.env`를 읽지 말라고 요청에 꼭 적는다.

# 원문: 기존 문서의 변경
diff --git a/.claude/agents/cto/cto.md b/.claude/agents/cto/cto.md
index f2bd252..a159bdc 100644
--- a/.claude/agents/cto/cto.md
+++ b/.claude/agents/cto/cto.md
@@ -5 +5 @@ tools: Read, Grep, Glob, Bash, Edit, Write
-model: opus
+model: fable
@@ -6,0 +7,2 @@ color: yellow
+skills:
+  - codex-consult
@@ -23,0 +26,8 @@ color: yellow
+## Codex와 함께 검토
+`codex-consult` skill(`.claude/skills/codex-consult/SKILL.md`)을 따른다. 내용이 미리 들어와 있지 않으면 작업 전에 읽는다.
+- md 문서를 쓰거나 고치는 제안은 `proposal.json`을 확정하기 전에 Codex에게 한글 문장의 구문과 형식, 내용의 모순을 검토받는다. 승인된 제안에서 적용할 때 채우기로 한 문장이나 측정값도 대상 파일에 쓰기 전에 검토받는다.
+- 기술 판단(구조, 계약, 라이브러리)은 추천안을 정하기 전에 근거와 대안을 보내 의견을 주고받는다.
+- 지적마다 수용하거나 근거를 들어 반박하고 회신까지 받는다. 응답을 받지 않고 제안을 확정하거나 작업을 끝내지 않는다.
+- Codex의 동의는 사용자 승인이 아니다. 풀리지 않은 이견은 제안의 `alternatives`에 두 의견과 근거를 함께 적는다.
+- `decision` check의 evidence에 기록 폴더, 왕복 횟수, 남은 이견을 적는다.
+
@@ -62 +72 @@ color: yellow
-    { "id": "decision", "result": "pass", "evidence": "미결 문서 확인" },
+    { "id": "decision", "result": "pass", "evidence": "미결 문서 확인. Codex 검토 docs/reports/cto/codex/job-lease-time, 왕복 2회, 남은 이견 없음" },
@@ -81 +91 @@ color: yellow
-    { "id": "decision", "result": "pass", "evidence": "docs/reports/cto/proposals/job-lease-time/decision.json approved" },
+    { "id": "decision", "result": "pass", "evidence": "docs/reports/cto/proposals/job-lease-time/decision.json approved. 승인된 문장을 그대로 옮겨 Codex 재검토는 생략" },
diff --git a/.claude/agents/reviewer/reviewer.md b/.claude/agents/reviewer/reviewer.md
index 390c7bf..b05d5b6 100644
--- a/.claude/agents/reviewer/reviewer.md
+++ b/.claude/agents/reviewer/reviewer.md
@@ -6,0 +7,2 @@ color: red
+skills:
+  - codex-consult
@@ -18,0 +21,8 @@ color: red
+## Codex와 함께 검증
+`codex-consult` skill(`.claude/skills/codex-consult/SKILL.md`)을 따른다. 내용이 미리 들어와 있지 않으면 작업 전에 읽는다.
+- 먼저 스스로 검토한 뒤, 판정을 내리기 전에 Codex에게 빠진 테스트, 틀린 단언, 놓친 결함을 묻고 자신의 지적이 맞는지 확인받는다. md 변경이 있으면 문서와 코드의 일치도 함께 묻는다.
+- 요청에 리뷰할 브랜치와 커밋, 바뀐 파일, 기준 문서, 이미 실행한 테스트 결과를 적는다.
+- Codex의 지적은 코드, 문서, 실행 증거에서 직접 확인한 뒤 판단한다. 타당한 것만 보고서의 지적 목록에 넣는다. 받아들이지 않은 지적은 근거를 들어 Codex에게 답하고 회신을 받은 뒤, 보고서에 이유와 함께 따로 적는다.
+- 응답을 받지 않고 판정하거나 작업을 끝내지 않는다. 판정은 당신이 한다.
+- 요청과 응답은 `docs/reports/review/codex/<task>/`에 둔다. `correctness` check의 evidence에 기록 폴더, 왕복 횟수, 남은 이견을 적는다.
+
diff --git a/.claude/docs/ai-process/01-roles.md b/.claude/docs/ai-process/01-roles.md
index cc0a651..2ccd54b 100644
--- a/.claude/docs/ai-process/01-roles.md
+++ b/.claude/docs/ai-process/01-roles.md
@@ -43 +43 @@
-- 모델: CTO·PM·PL·Reviewer=opus, Design·PA=sonnet (정의 파일의 `model`에서 변경).
+- 모델: CTO=fable, PM·PL·Reviewer=opus, Design·PA=sonnet (정의 파일의 `model`에서 변경).
@@ -51,0 +52 @@
+- CTO와 Reviewer는 결론을 내기 전에 Codex와 근거를 주고받으며 함께 검토한다. 방법은 [codex-consult skill](../../skills/codex-consult/SKILL.md)을 따른다. Codex의 동의는 사용자 승인이나 리뷰 통과를 대신하지 않는다.
diff --git a/.claude/docs/ai-process/04-cto-approval.md b/.claude/docs/ai-process/04-cto-approval.md
index 23b1b97..6257dd9 100644
--- a/.claude/docs/ai-process/04-cto-approval.md
+++ b/.claude/docs/ai-process/04-cto-approval.md
@@ -15 +15 @@
-1. CTO가 `proposal.json`을 작성하고, 대상 파일은 수정하지 않은 채 작업을 마친다.
+1. CTO가 초안을 [Codex와 함께 검토](../../skills/codex-consult/SKILL.md)한 뒤 `proposal.json`을 작성하고, 대상 파일은 수정하지 않은 채 작업을 마친다.
diff --git a/.claude/docs/ai-process/README.md b/.claude/docs/ai-process/README.md
index d1b44ef..e024a4a 100644
--- a/.claude/docs/ai-process/README.md
+++ b/.claude/docs/ai-process/README.md
@@ -25,0 +26 @@
+| [codex-consult skill](../../skills/codex-consult/SKILL.md) | CTO와 Reviewer가 Codex와 함께 검토하는 방법 |
@@ -52 +53 @@
-Node.js와 git이 필요하다. Windows에서는 `git config core.longpaths true`를 실행한다([이유](02-workflow.md)). 디자인 시안 캡처는 Windows·macOS의 Edge·Chrome 기본 위치를 찾는다. 다른 위치나 OS(Linux 등)는 환경변수 `DESIGN_BROWSER`에 브라우저 실행 파일 경로를 지정한다(`.claude/hooks/steps/design.js`).
+Node.js와 git이 필요하다. CTO와 Reviewer의 검토에는 로그인된 Codex CLI(`codex login status`)도 필요하다. Windows에서는 `git config core.longpaths true`를 실행한다([이유](02-workflow.md)). 디자인 시안 캡처는 Windows·macOS의 Edge·Chrome 기본 위치를 찾는다. 다른 위치나 OS(Linux 등)는 환경변수 `DESIGN_BROWSER`에 브라우저 실행 파일 경로를 지정한다(`.claude/hooks/steps/design.js`).
