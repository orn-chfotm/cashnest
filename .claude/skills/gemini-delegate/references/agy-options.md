# agy 호출 방법

> 확인: Antigravity CLI(`agy`) 1.6.6, Windows Git Bash (2026-12-31). `agy`는 스스로 업데이트하므로 동작이 다르면 `agy --help`로 옵션을 확인한다. `gemini` 명령은 쓰지 않는다.

## 1. 새 대화

요청은 Write로 파일에 쓰고 표준 입력으로 넘긴다. 자료가 있는 저장소나 worktree의 루트로 이동해 실행한다.

```bash
cd '<저장소나 worktree의 절대 경로>' || exit 1
D='docs/reports/design/gemini/example-task'   # CTO는 docs/reports/cto/gemini/example-task
S='.claude/skills/gemini-delegate/references'
agy --output-format json --json-schema "$S/response.schema.json" --settings "$S/settings.json" \
  --print-timeout 9m < "$D/01-request.md" > "$D/01-response.json"
code=$?; echo "exit=$code"; exit $code
```

- `-p`를 붙이지 않는다. `-p`가 있으면 표준 입력의 요청이 전달되지 않는다.
- Bash의 `timeout`을 600000으로 둔다. 분석은 10~20초, 이미지는 1~4분이 걸렸다. 백그라운드로 넘어가면 끝날 때까지 기다린다.
- 응답 파일 이름은 호출마다 새로 정한다.

**응답 확인 조건**: 종료 코드가 0이고, `status`가 `SUCCESS`이고, `structured_output`이 있고, `denied_actions`가 없거나 거부된 것이 결과에 필요 없는 동작이며, 물은 것마다 답이 있다. 모두 만족해야 응답을 받은 것이다.
- 읽기가 거부되면 답이 비어 있어도 종료 코드는 0이고 `status`는 `SUCCESS`다. 종료 코드만 보지 말고 `denied_actions`와 오류 출력을 함께 본다.
- 거부 규칙에 막힌 동작은 `denied_actions`에 나오지 않을 수 있다. `unverified`와 답의 근거를 보고 자료를 실제로 읽었는지 확인한다. 분명하지 않으면 같은 대화에서 해당 부분을 다시 묻는다.
- 한 번에 여러 파일을 읽다가 하나가 거부되면 나머지 읽기도 취소될 수 있다. 막힌 파일을 요청에서 빼고 다시 부른다.
- 다시 부를 때 응답에 `conversation_id`가 있으면 2절처럼 이어서 묻고, 없으면 새 대화로 시작한다. 횟수는 SKILL.md 6절을 따른다.
- `agy: command not found`는 자동 업데이트 중에 잠깐 나올 수 있다. 잠시 뒤 한 번 다시 부른다.

```bash
cd '<저장소나 worktree의 절대 경로>' || exit 1
D='docs/reports/design/gemini/example-task'
node -e 'const r=JSON.parse(require("fs").readFileSync(process.argv[1],"utf8"));console.log(r.conversation_id,r.status,r.denied_actions||"");console.log(JSON.stringify(r.structured_output,null,2))' "$D/01-response.json"
```

## 2. 이어서 묻기

같은 폴더에서 같은 옵션에 `--conversation`만 더한다. Bash 호출마다 변수가 사라지고 현재 폴더가 되돌아갈 수 있으므로 매번 다시 지정한다.

```bash
cd '<처음과 같은 절대 경로>' || exit 1
D='docs/reports/design/gemini/example-task'
S='.claude/skills/gemini-delegate/references'
agy --conversation '<conversation_id>' --output-format json --json-schema "$S/response.schema.json" \
  --settings "$S/settings.json" --print-timeout 9m < "$D/02-request.md" > "$D/02-response.json"
```

- `--continue`(`-c`)는 쓰지 않는다. 다른 역할이나 다른 창의 대화를 이어갈 수 있다.
- 이미지를 고칠 때도 이 방법을 쓴다. 앞에서 만든 그림을 기준으로 바꾼다.

## 3. 이미지 가져오기

- 이미지는 `~/.gemini/antigravity-cli/brain/<conversation_id>/`에 JPG로 저장된다(정사각형 요청에서 1024×1024). 투명 배경이 필요하면 SVG로 그린다.
- 응답의 `files`에 적힌 경로를 Read로 확인한 뒤 복사한다. 복사 명령은 agy 호출과 따로 실행한다. 한 명령에 `.claude` 경로와 `cp`가 함께 있으면 보호 hook이 막는다.

```bash
cd '<시안 HTML이 있는 저장소나 worktree의 절대 경로>' || exit 1
mkdir -p 'docs/artifacts/design/example-topic/images'
cp '<files의 절대 경로>' 'docs/artifacts/design/example-topic/images/empty-state.jpg'
```

## 4. 옵션

| 옵션 | 쓰는 때 |
|---|---|
| `--settings "$S/settings.json"` | 항상. 이번 호출에만 적용된다. `write_file`(파일 쓰기), `command`(셸 명령), `mcp`, `.env`의 `read_file`을 거부한다. 이미지 생성은 막지 않는다 |
| `--output-format json` | 항상. `conversation_id`와 상태를 확인한다 |
| `--json-schema` | 항상. 답, 파일 경로, 되묻는 질문을 빠짐없이 다룬다 |
| `--print-timeout` | 항상. 끝나지 않는 호출을 막는다 |
| `--conversation` | 이어서 물을 때 |
| `--model`, `--effort` | 필요할 때만. 빼면 사용자가 정한 기본 모델이다. 목록은 `agy models` |

- `--dangerously-skip-permissions`는 쓰지 않는다. `--mode plan`은 쓰기를 막는 장치가 아니므로 `--settings`를 대신하지 않는다.
- `edit_file`(파일 편집), `run_workflow`(Python 실행), 서브에이전트의 파일 쓰기도 이 설정으로 거부된다(1.6.7에서 확인). `mcp`는 연결된 서버가 없어 확인하지 못했다. 버전이 바뀌면 달라질 수 있으므로 호출 뒤 `git status --short`로 요청·응답 파일 말고 바뀐 것이 없는지 확인하고, 있으면 멈추고 보고한다.
- 읽기는 `.env`만 막힌다. 작업 폴더 밖의 파일도 읽을 수 있으므로 요청에 읽을 자료를 정확히 적는다.
- 남은 한도는 SKILL.md 5절의 명령으로 확인한다. 로그인 상태는 `agy login --status`로 보고, 로그인이 필요하면 사용자에게 `agy login`을 요청한다.
