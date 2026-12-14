# 리뷰: 커밋·PR AI 서명 차단 hook (commit-signature-guard-hook)

- task: auth / design: none
- 대상 커밋: 3bc815f (develop-auth), `.claude/hooks/guard-commit-signature.js`(신설), `.claude/settings.json`(PreToolUse Bash 항목 추가)
- 근거: `docs/reports/cto/proposals/commit-signature-guard-hook/`(proposal·decision approved·result applied), `docs/ai-feedback/2026-12-14-no-commit-signature.md`
- 결론: **필수 지적 0건, 권장 4건.** 제안서와 같고, B1~B6/P1~P6 모두 기대대로 동작한다. 수정은 보호 경로(`.claude/`)라 CTO 후보로 남긴다.

## 1. 확인 방법과 재실행 사유

- `git show 3bc815f -- .claude/`로 diff를 확인하고 proposal.json의 change와 대조했다. hook 코드는 제안서의 js 블록과 같고, settings.json 변경은 +9줄이며 PreToolUse 끝(Agent 다음)에 matcher `Bash` 1항목만 추가됐다. `JSON.parse` 통과.
- 기존 증거: CTO step 기록(`docs/reports/steps/cto/2026-12-14.md`)에 B1~B6 exit 2, P1~P6 exit 0, 메인 세션 새 세션 dry-run 등록 확인이 있다.
- 재실행 사유: 이번 리뷰 범위에 기존 증거에 없는 오탐·미탐·ReDoS 사례가 들어 있어 추가 사례가 필요했다. 같은 실행에서 B/P 사례도 다시 확인했다. Reviewer는 Write를 쓸 수 없어서 입력 JSON 파일 대신 `node -e`로 hook을 `child_process.spawnSync("node", [hook], {input})`로 실행해 종료 코드를 받았다. 빌드·테스트와 git 쓰기 명령은 실행하지 않았다.

### 사례 결과 (exit 코드)

| id | 명령(요약) | 기대 | 실제 |
|---|---|---|---|
| B1 | pa, `git commit -m "...Co-Authored-By: ..."` | 2 | 2 |
| B2 | 메인, heredoc 소문자 `co-authored-by:` | 2 | 2 |
| B3 | pl, `git -C D:\...\pa1 commit` | 2 | 2 |
| B4 | pl, `git -C .claude/worktrees/pa1 merge --no-ff ... -m` | 2 | 2 |
| B5 | `git -C "D:/a b/..." commit --amend` | 2 | 2 |
| B6 | `gh pr create --body "...Generated with [Claude Code]..."` | 2 | 2 |
| P1~P6 | 제안서의 통과 사례 | 0 | 0 (6건 모두) |
| X1 | `git merge-base HEAD main && git log --grep="Co-Authored-By:"` | 0 | **2 (오탐)** |
| X2 | `grep -rn "git commit.*Co-Authored-By:" docs` | 0 | **2 (오탐)** |
| X3 | `git commit -m x --trailer "Co-authored-by=Claude"` | 2 | **0 (미탐)** |
| X4 | `git --git-dir /r/.git commit -m "...Co-Authored-By: ..."` | 2 | 2 (`.git commit`의 `\bgit`에 우연히 걸림) |
| X5 | `gh pr merge 1 --body "Co-Authored-By: ..."` | 2 | **0 (미탐)** |
| X6 | `gh pr create --body-file b.md` | (알려진 한계) | 0 |
| X7 | `MSG=...; git commit -m "$MSG"` | (알려진 한계) | 0 |
| X8 | `git commit-tree ... -m "Co-Authored-By: ..."` | 2 | 2 |
| X9 | `git -c "user.name=a b" commit ...` | 2 | 2 |
| X10 | `git -C a\ b commit ...`(이스케이프 공백) | 2 | **0 (미탐)** |
| X11 | `git tag -a v1 -m "Co-Authored-By: ..."` | 0 | 0 |
| X12 | 전각 콜론 `Co-Authored-By：` | (의도적 우회) | 0 |
| X13 | `git commit -m "docs: Co-Authored-By sign rule"`(콜론 없음) | 0 | 0 |
| X14 | `Co-Authored-By$(printf :)` | (의도적 우회) | 0 |
| X15 | `git commit --trailer "Co-authored-by: Claude"` | 2 | 2 |

### ReDoS 측정 (WRITES_MESSAGE.test, 매칭 실패 입력)

| 입력 | 시간 |
|---|---|
| `git ` + `--a ` x20 + `x` | 14ms |
| `git ` + `--a ` x24 + `x` | 232ms |
| `git ` + `-c ` x25 + `x` | 303ms |
| `git ` + `-c ` x28 + `x` | 2435ms |
| `git ` + `-a ` x30 + `x` | 0ms |
| 일반적인 `git log` 옵션 10개 | 0ms |

토큰이 하나 늘 때마다 시간이 약 2배가 된다(지수 증가).

## 2. 지적

### 권장

**R1. WRITES_MESSAGE 정규식의 지수 백트래킹** (`.claude/hooks/guard-commit-signature.js:6`)
- 문제: `--?[\w-]+`는 `--a`를 `-`+`-a`와 `--`+`a` 두 가지로 나눌 수 있다. `-c`/`-C`는 1번 분기(`-c <값>`)와 2번 분기(단독 플래그)에 모두 맞는다. 그래서 `git` 뒤에 이런 토큰이 이어지고 commit/merge가 없으면 시간이 2^n으로 늘어난다(위 표). 현실에서 옵션을 25개 넘게 쓰는 git 명령은 드물고, hook이 시간 초과되면 Claude Code는 차단하지 않고 진행한다. 그래서 필수는 아니다. 다만 그동안 명령이 멈춘다.
- 수정: 토큰을 한 가지로만 나뉘게 한다. 예: `/\bgit\s+(?:-[cC]\s+(?:"[^"]*"|'[^']*'|\S+)\s+|-(?![cC]\s)[\w-]+(?:=\S+)?\s+)*(?:commit(?:-tree)?|merge)(?![\w-])|\bgh\s+pr\s+(?:create|edit|merge)\b/i` (`-` 1개 + `[\w-]+`로 두 번째 `-`를 흡수하고, `-c`/`-C`는 1번 분기로만 보낸다). 수정 뒤 위 ReDoS 입력이 수 ms 안에 끝나는지 다시 잰다.

**R2. `merge-base` 같은 부분 일치 오탐과 검색 명령 오탐** (`.claude/hooks/guard-commit-signature.js:6`, `:20`)
- 문제: `(?:commit|merge)\b`는 `merge-base`, `merge-tree`, `commit-graph`에도 맞는다(`\b`가 `-` 앞에서 성립). 한 명령 안에 서명 검색 문자열이 같이 있으면 X1처럼 조회 명령이 차단된다. X2처럼 grep 패턴 안에 `git commit`과 `Co-Authored-By:`가 함께 있어도 차단된다. 차단만 되고 데이터 손상은 없어서 영향은 작다.
- 수정: 위 R1 정규식처럼 `(?![\w-])`로 끝을 막는다(`commit-tree`는 메시지를 쓰므로 `commit(?:-tree)?`로 계속 포함한다). 검색 명령 오탐은 남는 한계로 hook 주석과 제안서의 "알려진 오탐"에 추가한다(콜론을 빼거나 명령을 나눠 실행).

**R3. 우회·미탐 범위** (`.claude/hooks/guard-commit-signature.js:6-7`)
- 문제: (a) git은 `--trailer "<token>=<value>"`를 받는다. `Co-authored-by=...`는 SIGNATURE(`co-authored-by\s*:`)에 걸리지 않는다(X3). (b) `gh pr merge --body/--subject`는 병합 커밋 메시지를 만드는데 검사 대상이 아니다(X5). (c) `git -C a\ b commit`처럼 공백을 이스케이프한 경로는 판정하지 못한다(X10). (d) `--body-file`, `-F`, 변수 치환, 전각 콜론은 명령 문자열 검사의 한계다(X6·X7·X12·X14). (a)(b)는 Claude Code 안내를 따르다 실제로 생길 수 있는 경로다. (c)(d)는 의도적 우회에 가깝다.
- 수정: SIGNATURE를 `/co-authored-by\s*[:=]|generated with \[?claude code/i`로 넓힌다. gh 분기에 `merge`를 추가한다(R1 예시에 반영). (c)는 `\S+`를 `(?:\\.|\S)+`로 바꾸면 해결된다. (d)는 hook 주석에 한계로 적고, 필요해지면 제안서 대안 (B) commit-msg hook으로 보완한다.

**R4. stdin이 `null` 등 객체가 아닌 JSON일 때 예외 종료** (`.claude/hooks/guard-commit-signature.js:18`)
- 문제: `JSON.parse("null")`는 성공하고 `input.tool_name`에서 TypeError가 나 exit 1(차단 아님, hook 오류 출력)로 끝난다. 동작은 의도대로 통과지만 오류 메시지가 남는다. 기존 `guard-protected.js:48`도 같은 형태다.
- 수정: `if (!input || input.tool_name !== "Bash") process.exit(0);`

## 3. 관점별 확인

- 정확성(pass): 제안서 change와 파일이 일치한다. B1~B6 차단, P1~P6 통과를 이번에 다시 확인했다. 메인 세션의 새 세션 등록 확인(dry-run 차단·통과)이 CTO 기록에 있다. 위 오탐·미탐은 권장 수준이다.
- 하네스 안전성: stdin 파싱 실패와 `tool_name`이 Bash가 아닐 때는 exit 0으로 작업을 막지 않는다(의도대로). `agent_type` 예외가 없어 메인 세션과 모든 서브에이전트에 적용된다. 같은 matcher(Bash)의 `guard-protected.js`와는 독립 판정이다. 각 hook이 따로 실행되고 하나라도 exit 2이면 차단되므로 순서 의존이나 상호작용은 없다. `gate-design.js`는 matcher가 Agent라 겹치지 않는다. settings.json 문법은 정상이다. worktree도 HEAD에 hook 파일이 커밋되어 있어 같은 경로로 실행된다.
- 보안(pass): hook은 stdin을 읽고 정규식으로 판정한 뒤 stderr에 고정 문구를 쓰고 종료한다. 명령 실행(child_process), 파일 쓰기, 네트워크 전송이 없다. 입력 명령 문자열을 출력에 다시 쓰지 않아 비밀값이 노출될 경로도 없다.
- 컨벤션(pass): 기존 hook과 같은 구조(shebang, 주석, stdin 수집, exit 2 + stderr)이고 settings 등록 방식도 같다. 알려진 한계(`-F`)를 주석에 적었다.
- design-match: na(디자인 없음).

## 4. CTO 후보

R1~R4는 모두 `.claude/hooks/guard-commit-signature.js` 수정이라 보호 경로다. 하나의 -r2 제안(`commit-signature-guard-hook-r2`)으로 묶는 것을 권한다. 수정 뒤 확인할 사례: B1~B6, P1~P6, X1·X3·X5·X10(기대값은 위 표), ReDoS 입력 2종의 실행 시간.
