# codex exec 호출 방법

> 확인: Windows Git Bash에서 codex-cli 0.179.0으로 새 대화와 이어서 묻기를 확인했다(2026-12-30). macOS zsh에서는 codex-cli 0.180.0으로 `windows.sandbox` 옵션을 빼고 두 명령을 확인했다(2026-12-31). 버전이 다르면 `codex exec --help`와 `codex exec resume --help`로 옵션을 확인한다.

## 1. 새 대화

요청은 Write로 파일에 쓰고 표준 입력으로 넘긴다. 긴 요청을 명령에 직접 적으면 따옴표가 깨지고 보호 hook이 본문을 명령으로 오해할 수 있다. 검토할 저장소나 worktree의 루트에서 실행한다. Bash 호출이 끝나면 현재 폴더가 되돌아갈 수 있으므로 새 대화와 이어서 묻기 모두 같은 호출 안에서 먼저 그 폴더로 이동하고, 이동에 실패하면 실행하지 않는다.

아래 명령은 Windows Git Bash 기준이다. macOS zsh에서는 `-c 'windows.sandbox="unelevated"'`만 빼고 실행한다.

```bash
cd '<저장소나 worktree의 절대 경로>' || exit 1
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
- 응답의 `unverified`와 오류 출력도 읽는다. 명령이 거부되거나 실패했으면(예: `blocked by policy`) Codex가 어떤 자료를 확인하지 못했는지 살핀다. 위 명령의 출력 필터는 개별 명령의 실패를 보여주지 않는다. 응답의 근거만으로 읽었는지 알 수 없으면 같은 대화에서 해당 파일과 줄을 다시 묻는다. 판단에 필요한 자료를 확인하지 못했으면 검토가 끝난 것이 아니다.
- 짧은 질문도 30초 안팎이 걸리고 파일을 읽는 검토는 몇 분이 걸린다. Bash의 `timeout`을 600000으로 둔다. 더 걸리면 백그라운드로 돌리고 끝날 때까지 기다린다.

## 2. 이어서 묻기

아래 명령은 Windows Git Bash 기준이다. macOS zsh에서는 `-c 'windows.sandbox="unelevated"'`만 빼고 실행한다.

```bash
cd '<처음과 같은 절대 경로>' || exit 1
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
| `-c 'windows.sandbox="unelevated"'` | Windows에서는 항상 넣는다. 개인 설정을 빼면 이 값도 빠져 읽기 명령까지 모두 거부된다. 넣으면 읽기는 되고 쓰기는 권한 거부로 막힌다. macOS에서는 뺀다. macOS에서 넣었을 때의 동작은 확인하지 않았다 |
| `--json` | 항상. `thread_id`와 완료 여부를 확인한다. 전체 출력은 길어서 위처럼 거른다 |
| `-o` | 항상. 마지막 응답을 파일로 남긴다 |
| `--output-schema` | 항상. 지적과 되묻는 질문을 빠짐없이 다루기 위해 쓴다. 자유로운 토론도 질문만 자유롭게 쓰고 응답은 같은 형식으로 받는다 |
| `-C` | 새 대화에서 작업 폴더를 정한다. worktree의 코드를 검토하면 그 worktree를 지정한다 |
| `-m` | 특정 모델이 필요할 때만. 빼면 CLI 기본 모델이다 |
| `--effort high` | 구조, 보안, 동시성처럼 어려운 검토에 쓴다. 문장만 검토할 때는 `--effort medium`으로 충분하다. codex-cli 0.180.0에서는 `-c 'model_reasoning_effort="high"'`를 쓰면 `--effort`를 쓰라는 경고가 나온다. 실행할 명령의 도움말에 `--effort`가 없으면 `-c 'model_reasoning_effort="high"'` 또는 `-c 'model_reasoning_effort="medium"'`을 쓴다 |
| `--ephemeral` | **이 소통에서는 쓰지 않는다.** 세션이 남지 않아 `resume`이 `no rollout found`로 실패한다 |

- codex-cli 0.180.0의 도움말은 `-c`보다 전용 옵션을 권한다. 추론 강도는 `--effort`로 지정한다. `resume`의 읽기 전용 설정처럼 전용 옵션이 없는 항목에는 `-c`를 계속 쓴다.
- `--dangerously-bypass-approvals-and-sandbox`, `--sandbox danger-full-access`, `--sandbox workspace-write`는 쓰지 않는다.
- 읽기 전용이라 Codex는 빌드와 테스트를 실행하지 못할 수 있다. 실행한 명령과 결과를 근거로 보낸다.
- Windows에서 Codex가 한글 파일을 읽으면 글자가 깨질 수 있다. UTF-8로 읽으라고 요청에 적고, 파일에 있는 문장은 경로와 줄을 적는다. 파일에 없거나 Codex가 제대로 읽지 못한 문장만 전문을 붙인다.
- 읽기 전용은 읽기를 막지 않는다. `.env`를 읽지 말라고 요청에 꼭 적는다.
