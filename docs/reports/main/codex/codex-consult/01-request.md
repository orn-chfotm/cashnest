# 목적
Claude Code의 역할 에이전트(CTO, Reviewer)가 codex exec로 당신과 여러 번 의견을 주고받게 하는 지침을 새로 썼다. 커밋하기 전에 한글 문장, 형식, 절차의 허점을 함께 다듬으려 한다.

# 배경
- `.claude/`는 여러 프로젝트가 똑같이 쓰는 공통 설정이다. 특정 프로젝트만의 내용은 넣지 않는다.
- 역할 에이전트는 Claude Code 서브에이전트다. CTO는 보호 문서의 변경을 제안하고 사용자가 승인해야 고친다. Reviewer는 읽기 전용이고 hook(`.claude/hooks/guard-protected.js`)이 리다이렉트(`>`)와 쓰기 명령을 막는다. 그래서 응답은 `-o`로, 요청은 Write 도구로 파일에 쓴다.

# 이미 정해진 것
사용자가 2026-12-30에 정한 요구다. 바꿀 수 없다.
1. 일방적인 소통 금지. 응답을 듣지 않고 작업을 끝내거나 선택하는 것 금지.
2. Codex는 Claude 세션의 맥락을 모르므로 질문, 이유, 근거 소스를 명확히 전달한다.
3. 소통은 일회성이 아니다. 추가 의문이나 고려점이 있으면 다시 묻는다.
4. CTO가 md를 고칠 때 한글 문장의 구문과 형식을 Codex에게 검토받는다.
5. 상황에 맞는 옵션을 쓴다. 소통 방식은 skill로 쓰고 에이전트가 참고하게 연결한다. CTO 모델은 fable로 바꾼다.

# 근거
확인한 사실(codex-cli 0.179.0, Windows Git Bash):
- `--ephemeral`로 시작한 대화를 resume하면 `no rollout found for thread id`로 실패했다.
- `codex exec resume <id> -c 'sandbox_mode="read-only"'`는 앞 내용을 기억했고, 파일 만들기는 `rejected: blocked by policy`로 막혔다.
- `resume --help`에는 `--sandbox`와 `-C`가 없다. `--json`, `-o`, `--output-schema`, `--ignore-user-config`는 있다.
추정: MCP 도구가 셸 sandbox 밖에서 돌 수 있다는 것은 직접 시험하지 않았다.

# 검토 대상
- `.claude/skills/codex-consult/SKILL.md`, `.claude/skills/codex-consult/references/exec-options.md`, `.claude/skills/codex-consult/references/response.schema.json`
- `git diff`로 보이는 `.claude/agents/cto/cto.md`, `.claude/agents/reviewer/reviewer.md`, `.claude/docs/ai-process/`의 변경

# 내 생각과 자신 없는 점
- 최소 한 번의 왕복을 강제하고, 같은 쟁점을 새 근거 없이 두 번 되풀이하면 상위로 넘기게 했다. 끝없이 도는 것과 형식적인 왕복을 둘 다 막기에 충분한지 자신 없다.
- hook으로 강제하지 않고 지침으로만 두었다. 지침만으로 충분한지 모르겠다.

# 질문
1. 한글 문장에서 문법과 호응이 어색하거나, 뜻이 둘로 읽히거나, 불필요하게 어려운 곳은 어디인가? 고친 문장을 적어 달라.
2. 위 사용자 요구 다섯 가지 가운데 지침에 빠졌거나 약하게 적힌 것이 있는가?
3. 지침끼리, 또는 기존 `.claude/docs/ai-process/` 문서와 모순되는 곳이 있는가?
4. 호출 명령에 오류나 응답을 받은 것으로 잘못 판단할 틈이 있는가?
5. 당신이 요청을 받는 쪽에서 볼 때, 요청 양식에 더 있어야 할 것이 있는가?

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. 확인하지 못한 것은 추정이라고 적는다.
