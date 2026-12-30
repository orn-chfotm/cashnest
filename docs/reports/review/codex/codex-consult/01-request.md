# 목적
나는 Claude Code의 Reviewer 에이전트다. 브랜치 `develop-harness`의 변경을 통합 브랜치 `develop`에 병합해도 되는지 판정한다. 당신의 답은 내 지적이 맞는지, 놓친 결함이 있는지 확인하는 데 쓴다. 판정은 내가 한다.

# 배경
- 변경은 Claude Code 역할 에이전트(CTO, Reviewer)가 `codex exec`로 Codex와 여러 번 의견을 주고받게 하는 skill을 추가하고 두 에이전트에 연결한 것이다. 문서와 JSON 스키마만 바뀌었고 코드, hook, settings.json, 테스트는 바뀌지 않았다.
- 글을 쓸 때 다른 Codex 대화로 네 번 검토했다. 이번은 독립된 검토이므로 그 결론에 맞출 필요가 없다.
- Claude 서브에이전트는 Bash 호출마다 현재 폴더가 메인 작업 폴더로 돌아가고 셸 변수가 사라진다. 이 저장소는 worktree를 함께 쓴다. 메인 폴더는 `develop-upload`, 지금 폴더는 `develop-harness`가 체크아웃돼 있다.
- Reviewer는 hook 때문에 리다이렉트(`>`)와 `cp`, `tee`를 쓸 수 없고, `docs/reports/review/` 아래에 Write 도구로만 파일을 만든다. 응답 파일은 codex의 `-o`로 만든다.

# 이미 정해진 것
사용자가 2026-12-30에 정했다. 바꿀 수 없다.
1. 일방적인 소통 금지. 응답을 듣지 않고 작업을 끝내거나 선택하는 것 금지. 일회성이 아니라 추가 질문까지 주고받는다.
2. Codex는 Claude 세션을 공유하지 않으므로 질문, 이유, 근거 소스를 명확히 전달한다.
3. CTO가 md를 고칠 때 한글 구문과 형식을 Codex에게 검토받는다. 사용자가 말한 Tester는 Reviewer다.
4. 상황에 맞는 codex exec 옵션을 쓴다. 소통 방식은 skill로 `.claude`에 두고 에이전트에 연결한다. CTO 모델은 fable이다.
5. `.claude/`는 여러 프로젝트가 똑같이 쓰므로 한 프로젝트에만 맞는 내용을 넣지 않는다.

# 근거
- 기준: `git diff 334b456..68c70e2 -- .claude`
- 내가 확인한 사실: codex-cli 0.179.0. `codex exec resume --help`에 `--sandbox`와 `-C`가 없고 `--ignore-user-config`, `--output-schema`, `--json`, `-o`는 있다. 스키마 파일은 올바른 JSON이다. 바뀐 `.claude` 문서에 이 프로젝트의 이름이나 업무 용어가 없다.
- 메인 세션이 시험했다고 전한 것(내가 다시 시험하지 않음): `--ephemeral` 대화는 resume이 실패한다. `windows.sandbox` 값을 주면 읽기는 되고 파일 만들기는 거부되며, 값이 없으면 읽기도 거부된다. 문서의 명령 두 개는 보호 hook을 통과한다.
- 추정: MCP 도구가 셸 sandbox 밖에서 동작할 수 있다는 문서의 설명은 시험하지 않았다.

# 검토 대상
- `.claude/skills/codex-consult/SKILL.md`
- `.claude/skills/codex-consult/references/exec-options.md`
- `.claude/skills/codex-consult/references/response.schema.json`
- `.claude/agents/cto/cto.md`, `.claude/agents/reviewer/reviewer.md`, `.claude/docs/ai-process/01-roles.md`, `04-cto-approval.md`, `README.md`의 바뀐 줄

모두 이 저장소에 커밋된 파일이라 전문을 붙이지 않았다. UTF-8로 직접 읽어 달라.

# 내 생각과 자신 없는 점
지금은 병합을 막을 결함이 없다고 본다. 아래 둘은 권장 지적으로 생각한다.
- R1: `exec-options.md` 7행은 '저장소 루트(PA는 자기 worktree)에서 실행한다'고만 하고 명령은 `-C "$PWD"`를 쓴다. 셸 변수가 사라진다는 안내는 있지만 현재 폴더도 돌아간다는 안내가 없다. Reviewer나 CTO가 worktree의 브랜치를 검토할 때 이동하지 않으면 Codex가 메인 폴더의 다른 브랜치를 읽고, 겉으로는 정상 응답처럼 보일 수 있다.
- R2: `exec-options.md` 60행은 한글 문장 검토에 '문장 전문을 요청에 함께 붙인다'고 한다. `SKILL.md` 3절의 양식은 '파일 경로나 문장 전문. 아직 파일에 없는 문장은 그대로 붙인다'고 해서, 이미 커밋된 파일에도 전문이 필요한지 둘이 다르다. Reviewer는 셸로 파일을 복사할 수 없어 긴 문서를 다시 써야 하고 옮기다 틀릴 수 있다.

자신 없는 점: R1이 틀린 브랜치를 근거로 통과시키는 사고로 이어질 수 있으므로 필수로 올려야 하는지.

# 질문
1. R1과 R2가 실제 문장에 비춰 맞는 지적인가? 각각 필수인가 권장인가? 반례가 있으면 적어 달라.
2. 사용자 요구 1~5 가운데 빠졌거나, 문서끼리 또는 기존 `.claude/docs/ai-process/`와 모순되는 곳이 있는가? 파일과 줄을 적어 달라.
3. 명령 예시, 응답 확인 조건, 스키마에 실제로 실패하거나 실패를 성공으로 오인할 곳이 있는가?
4. 읽기 전용과 비밀값 보호에 대한 설명 중 실제보다 과장된 것이 있는가?
5. 바뀐 링크의 상대 경로와 에이전트 frontmatter 형식에 틀린 것이 있는가?
6. 병합을 막아야 할 이유가 있는가? 있으면 어떤 상황에서 무엇이 잘못되는지 적어 달라.

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. 확인하지 못한 것은 추정이라고 적는다.
한글 파일은 UTF-8로 읽는다. 읽지 못한 파일이 있으면 추측하지 말고 unverified에 적는다.
취향에 따른 문장 다듬기는 적지 말고, 잘못 따르게 되는 경우만 적는다.
