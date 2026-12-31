# 목적
나는 Claude Code의 Reviewer 에이전트다. 브랜치 `develop-gemini`(커밋 `cc581ac`)를 통합 브랜치 `develop`에 병합해도 되는지 판정한다. 당신의 답은 내 지적의 심각도가 맞는지, 놓친 결함이 있는지 확인하는 데 쓴다. 판정은 내가 한다.

# 배경
- 앞선 커밋 `be9f4af`는 이미 리뷰했다(필수 0건, 권장 5건). 이번에는 그 5건의 수정과 새 요구를 본다.
- 새로 생긴 `.claude/scripts/ai-quota.js`는 Codex나 agy(Gemini)를 부르기 전에 남은 한도를 읽는 스크립트다.
- 이 스크립트가 틀려 `available`이나 `unknown`이 나오면 호출을 시도하고, 실패하면 오류 문구가 한도 초과를 알리는지 보고 이어받는다. 틀려서 `exhausted`가 나오면 부를 수 있는데도 부르지 않는다.

# 이미 정해진 것
사용자가 2026-12-31에 정했다.
1. Codex나 agy의 토큰을 모두 쓰면 위임한 역할을 Claude가 받아 진행한다.
2. 다른 AI를 부르기 전에 남은 토큰을 확인한다.
3. 부른 AI가 도중에 토큰 초과로 멈춘 경우도 1번과 같다.
4. 로그인·설치 문제는 이 요구의 범위가 아니며 기존대로 `blocked`로 보고한다.

# 근거
- 기준: `git diff be9f4af..cc581ac -- .claude`
- 내가 실행해 확인한 사실(Windows, codex-cli 0.179.0)
  - `node .claude/scripts/ai-quota.js codex`: `available`, 종료 코드 0, 첫 실행 7초. 네 번 실행한 뒤 새로 남은 codex 프로세스는 없었다.
  - `node .claude/scripts/ai-quota.js gemini`: 네 번 모두 `available`. 걸린 시간은 27.5초, 23.4초, 18.0초, 20.1초였다. `agy usage --json`을 직접 실행해도 23.0초였다. 스크립트의 제한은 30초다(7행).
  - codex의 실제 응답: `ordinaryUsageAllowed: true`, `rateLimits.primary`/`secondary`에 `usedPercent`, `windowDurationMins`, `resetsAt`, `credits: {hasCredits:false, unlimited:false, balance:null}`, `individualLimit: null`, `spendControlReached: false`, `rateLimitReachedType: null`.
  - agy의 실제 응답: `command.data.groups[]`가 한 개(`Gemini Models`)이고 `buckets[]`에 `remaining_fraction`, `reset_time`, `window: "weekly"`가 있다.
  - 판정 함수에 가상 값을 넣은 결과: 5시간 구간 100% 사용이면 `exhausted`. 같은 상태에서 `hasCredits: true`면 `spendControlReached: true`나 `balance: "0"`이어도 `available`. 한 구간이 100% 사용이고 다른 구간의 값이 없으면 `unknown`. Gemini의 `remaining_fraction`이 0이면 `exhausted`, 필드가 없으면 `unknown`.
- 메인 세션이 전한 것: 사용자 허락을 받아 agy의 `edit_file`, `run_workflow`, 서브에이전트 쓰기가 거부됨을 확인했다.
- 확인하지 못한 것: 실제로 한도가 소진된 상태의 응답과 오류 문구, macOS, 시간 초과 때 `codex app-server` 프로세스가 남는지.

# 검토 대상
- `.claude/scripts/ai-quota.js`
- `.claude/skills/codex-consult/SKILL.md` 5~7절, `.claude/skills/gemini-delegate/SKILL.md` 5~7절
- `.claude/skills/gemini-delegate/references/agy-options.md`
- `.claude/agents/cto/cto.md`, `.claude/agents/design/design.md`, `.claude/agents/reviewer/reviewer.md`, `.claude/docs/ai-process/01-roles.md`, `README.md`의 바뀐 줄

모두 커밋된 파일이다. UTF-8로 읽어 달라.

# 내 생각과 자신 없는 점
- H1: Gemini 조회가 평소에도 18~27초 걸리는데 제한이 30초다. 조금만 느려지면 `unknown`이 되고, 다시 확인해도 같으면 한도를 모른 채 부른다. 권장으로 본다. 요구 2번을 자주 못 지킬 수 있어 필수인지 자신 없다.
- H2: 28행은 크레딧이 있으면 다른 값을 보지 않고 `available`로 끝낸다. `spendControlReached`가 참이면 크레딧이 있어도 막힐 수 있다고 추정한다. 도중에 멈춘 뒤 다시 확인해도 `available`이 나와 오류 문구에만 기대게 된다. 권장으로 본다.
- H3: 14행은 값이 없는 구간이 하나라도 있으면 다른 구간이 0이어도 `unknown`이다. 주석(12행)의 '한 구간이라도 남은 양이 없으면 소진'과 다르다. 권장으로 본다.
- H4: `cto.md` 31행의 '응답을 받지 않고 제안을 확정하거나 작업을 끝내지 않는다'에 이어받기 예외가 없다. `reviewer.md`는 '그 밖에는'으로 풀었다. 권장으로 본다.
- H5: 시간 초과 때 shell로 띄운 codex는 `kill`하지 않고 표준 입력만 닫는다(49행). 멈춘 프로세스는 남을 수 있다고 추정한다. 재현하지 못했다.
- Reviewer의 이어받기는 `docs/reports/review/codex/<task>/NN-claude.md`에 Write로 적으면 되므로 읽기 전용 제한과 맞는다고 본다.

# 질문
1. H1~H5가 맞는가? 각각 필수인가 권장인가? 지적하지 않아도 될 것이 있는가?
2. `ai-quota.js`에 다른 오류가 있는가? 특히 남은 한도가 있는데 `exhausted`로 판정하는 경우와 예외로 끝나는 경우를 봐 달라.
3. 이어받기 규칙이 기존 규칙이나 사용자 요구 1~4와 모순되거나, 그대로 따랐을 때 막히는 곳이 있는가?
4. 지난 권장 5건이 실제로 고쳐졌는가? (`denied_actions`의 한계, 쓰기 제한 설명, 예시의 `cd`·변수·종료 코드, Design Bash의 한계, 시안 PNG의 시점)
5. 병합을 막아야 할 이유가 있는가?

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. agy를 실행하지 않는다. 확인하지 못한 것은 추정이라고 적는다.
한글 파일은 UTF-8로 읽는다. 읽지 못한 파일이 있으면 추측하지 말고 unverified에 적는다. 취향에 따른 문장 다듬기는 적지 않는다.
