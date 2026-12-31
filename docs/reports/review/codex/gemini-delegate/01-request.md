# 목적
나는 Claude Code의 Reviewer 에이전트다. 브랜치 `develop-gemini`를 통합 브랜치 `develop`에 병합해도 되는지 판정한다. 당신의 답은 내 지적의 심각도가 맞는지, 놓친 결함이 있는지 확인하는 데 쓴다. 판정은 내가 한다.

# 배경
- 변경은 CTO와 Design 에이전트가 Antigravity CLI(`agy`)로 Gemini에게 이미지·자료 분석, 검증, 이미지 생성을 맡기게 하는 skill이다. 문서, JSON 스키마, agy 권한 설정만 바뀌었다. hook과 코드는 바뀌지 않았다.
- Design은 이번에 처음 `Bash` 도구를 받는다. 전에는 Read, Grep, Glob, Write, Edit만 있었다.
- Claude 서브에이전트는 Bash 호출이 끝나면 현재 폴더가 되돌아가고 셸 변수가 사라진다. Design의 시안과 PNG는 단계 hook이 메인 작업 폴더 기준으로 찾는다(`.claude/hooks/steps/design.js`의 `topicDir`, `ctx.root`).

# 이미 정해진 것
사용자가 2026-12-30~31에 정했다.
1. Codex 협업과 같은 방식으로 별도 md를 만들고 CTO와 Design에 연결한다.
2. 이미지·자료 분석, 검증, Nano Banana 이미지 생성은 Gemini가 하고, 근거와 방향은 Claude가 분석해 전달한다.
3. 호출은 `gemini`가 아니라 `agy`로 한다.
4. 일방적 소통 금지, 응답을 듣지 않고 끝내기 금지.
5. `.claude`는 여러 프로젝트가 함께 쓰므로 이 프로젝트만의 내용을 넣지 않는다.

# 근거
- 기준: `git diff dd593c1..be9f4af`
- 내가 확인한 사실(agy 1.6.6, Windows)
  - `agy --help`에 문서의 옵션과 `login`, `usage`, `models`가 모두 있다.
  - 문서의 `--settings`로 agy를 불러 셸 명령을 시도하게 했다. 셸 명령은 `Matches user-configured deny rule`로 거부됐다. 그런데 출력 JSON은 `status: SUCCESS`, 종료 코드 0이고 `denied_actions` 키가 아예 없었다. 오류 출력도 없었다. 거부 사실은 모델이 답에 적어서 알았다.
  - 작성 때의 기록 `docs/reports/main/gemini/gemini-delegate/01-response.json`도 `write_file`이 거부 규칙으로 막혔는데 `denied_actions` 키가 없다.
  - 그 세션에 선언된 도구를 모델이 나열했다: `read_file`, `edit_file`, `write_file`, `run_command`, `search_web`, `invoke_subagent`, `define_subagent`, `run_workflow`(Python 스크립트 실행), `schedule` 등.
- 메인 세션이 확인했다고 전한 것: 표준 입력 호출, 대화 이어가기, PNG·PDF 분석, JPG 생성, `write_file`과 `.env` 읽기 거부, 작업 폴더 밖 읽기는 막히지 않음, 예시 명령 4개가 보호 hook을 통과.
- 확인하지 못한 것: `settings.json`의 거부 규칙이 `edit_file`, `run_workflow`, 서브에이전트에도 적용되는지. 시험하려 했으나 실행 환경의 권한 정책이 막아 하지 않았다.

# 검토 대상
- `.claude/skills/gemini-delegate/` 4개 파일
- `.claude/agents/cto/cto.md`, `.claude/agents/design/design.md`, `.claude/docs/ai-process/01-roles.md`, `.claude/docs/ai-process/README.md`의 바뀐 줄
- `.claude/skills/codex-consult/references/exec-options.md`의 바뀐 줄(지난 리뷰의 권장 3건 반영)

모두 커밋된 파일이다. UTF-8로 읽어 달라.

# 내 생각과 자신 없는 점
- G1: `agy-options.md` 22~23행은 `denied_actions`로 거부를 알아낸다고 하지만, 거부 규칙에 막힌 동작은 거기에 나타나지 않았다. 확인 조건을 만족해도 읽지 못한 자료가 있을 수 있다. 권장으로 본다.
- G2: `agy-options.md` 57행은 '파일 쓰기, 셸 명령, MCP 도구, .env 읽기를 막는다'고 하는데, 거부 규칙에 `edit_file`, `run_workflow`, 서브에이전트가 따로 없다. 이 도구들이 `write_file`과 `command` 권한을 함께 쓰는지 모른다. 확인하기 전에는 단정이 과하다. 필수인지 권장인지 자신 없다.
- G3: `agy-options.md` 48~51행의 복사 예시와 35~38행의 이어 묻기 예시에 `cd`가 없다. 같은 변경에서 `exec-options.md`에는 `cd`를 넣었다. worktree에서 복사하면 Design hook이 찾는 메인 폴더에 그림이 없어 시안에 깨진 그림이 나올 수 있다. 권장으로 본다.
- G4: Design의 Bash 제한은 지시문뿐이다. 보호 경로와 `develop`·`main` 커밋은 hook이 막지만, 작업 브랜치의 `git commit`과 `push`, 코드 폴더 쓰기는 막지 않는다. 코드 폴더 쓰기는 전에도 Write로 가능했다. `01-roles.md`에 이 한계를 적는 것을 권장으로 본다.
- G5: `SKILL.md` 25행은 Design이 시안 PNG를 분석한다고 하지만, PNG는 Design이 끝난 뒤 hook이 만들고 `design.md`는 직접 만들지 말라고 한다. 첫 실행에서는 자기 시안의 PNG가 없다. 권장으로 본다.

# 질문
1. G1~G5가 실제 문장과 hook 코드에 비춰 맞는가? 각각 필수인가 권장인가? 특히 G2를 필수로 올릴 근거가 있는가?
2. 사용자 요구 1~5 가운데 빠졌거나 문서끼리 모순되는 곳이 있는가?
3. 예시를 그대로 따라 했을 때 막히거나 실패를 성공으로 오인할 다른 단계가 있는가?
4. `settings.json`의 정규식과 규칙에 다른 빈틈이 있는가?
5. 지난 리뷰의 권장 3건이 `exec-options.md`에 제대로 반영됐는가?
6. 병합을 막아야 할 이유가 있는가?

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. agy를 실행하지 않는다. 확인하지 못한 것은 추정이라고 적는다.
한글 파일은 UTF-8로 읽는다. 읽지 못한 파일이 있으면 추측하지 말고 unverified에 적는다. 취향에 따른 문장 다듬기는 적지 않는다.
