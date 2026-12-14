# 리뷰: harness-apply-5 (승인된 CTO 제안 5건 적용분)

- 일자: 2026-12-14
- 대상: develop-auth, `git diff c4167d2 3f5ccfa -- .claude docs/ai-process` (19b6676에 코드 변경, 3f5ccfa에 result.json·새 제안)
- 범위 밖: step-log-wording-sync. 검토 중 HEAD가 3bf7271(이 제안 적용)로 이동했다. 3bf7271은 cto.md 1문장과 03 5절 1문장만 바꾸며 검토 대상 코드(step-common.js, cto.js, guard-commit-signature.js)는 바꾸지 않았다.
- 판정: 필수 지적 0건, 권장 지적 5건. 승인 제안서와의 일치, 정확성, 보안, 컨벤션 모두 통과로 본다.

## 1. 제안서와 적용분의 일치

| 제안 | 대상 | 결과 |
|---|---|---|
| step-report-transcript-wait | step-common.js 56~102, 193 | 제안서 (a)(b)의 코드와 같다 |
| step-log-on-retry | step-common.js 9~10, 206~207, 228~242 / 03 표 24~25행, 48행, 57행 | 제안서와 같다 |
| step-log-replay-recovery | 03 56행 | 제안서의 문장과 같다 |
| commit-signature-guard-hardening | guard-commit-signature.js 전체 | 제안서의 파일 전체 코드와 같다 |
| cto-step-verifying-field | cto.js 42~84, 145~147 / cto.md 46, 51행 / 03 90행 / 04 34행 | 제안서와 같다 |

범위 밖 변경은 없다. 3f5ccfa에는 result.json 5개와 결정 대기 제안 1건만 있다.

## 2. 검증 증거

재사용한 증거(02-workflow 9절):
- CTO 사례 실행 결과(`docs/reports/steps/cto/2026-12-14.md` 108행 docs evidence): guard 40건, step-common A1~A6·B1~B5, 실제 transcript 6건, cto.js V1~V6·R1·R2가 모두 기대대로 나왔다. 단계 hook은 임시 root에서 실행해 git 검사는 확인하지 않았다(기록에 명시됨).
- 메인 세션 실측: 새 코드로 CTO ✅ 기록(23:04:25), `--trailer "Co-authored-by=X"` dry-run 차단, `git merge-base HEAD origin/develop` 통과.
- PL 실측: 03 56행 절차로 Reviewer 2건 재실행, 둘 다 ✅(`docs/reports/steps/reviewer/2026-12-14.md` 5행·34행, 23:05:38).

리뷰어가 추가로 확인한 것(사유: 실제 운영 기록과 CTO 사례에 없는 우회 형식 확인):
- transcript 형식 조회(읽기만): 서브에이전트 transcript 13개에서 "문자열 content의 user 항목"은 1행 지시, 2행 isMeta system-reminder, SendMessage 재개("The coordinator sent a message", isMeta), Stop hook 피드백("Stop hook feedback:", isMeta, a9d86b69 122행)뿐이다. 모두 실행 경계로 쓰기에 맞다. hook 결과는 `attachment` 타입이라 경계에 영향이 없다.
- 적용 뒤 실제 운영 사례: aa081ce6(CTO, 범위 밖 작업)은 Handback(14:07:02.081) 뒤 0.2초에 판정했다. ```json 펜스를 쓴 실제 형식 오류라 `⚠ 보완 요구`(cto 기록 147행)를 남겼고, SendMessage 재개 뒤 새 보고로 ✅(154행)를 남겼다. 재개 실행의 보고를 이전 보고와 구분해 읽었다.
- guard 단독 실행 23건(`jq -n ... | node .claude/hooks/guard-commit-signature.js`, 파일 쓰기 없음): 결과는 3절 표와 권장 R1 참고.
- 실제 git commit과 단계 기록 파일 쓰기는 하지 않았다. 빌드·테스트는 실행하지 않았다(cashnest-backend/·cashnest-frontend/ 변경 없음).

## 3. 정확성

step-common.js
- 대기 루프(94~99행)는 deadline(3초)이나 Handback 발견으로 끝난다. transcript를 읽을 수 없으면 `scan`이 null이 되어 바로 끝난다. 마지막 줄이 쓰이는 중이면 JSON.parse 실패로 건너뛰고 다음 poll에서 다시 읽는다. 무한 대기는 없다.
- Handback 없이 text로 끝나는 실행은 항상 약 3초가 늦어진다. 기본 timeout 60초 안이다.
- `⚠ 보완 요구`는 `!stop_hook_active`인 보완 요구마다 1건이다. 이어진 실행은 뒤에 ✅/❌/❓가 붙고, Handback으로 끝난 실행은 ⚠만 남는다. 03 24행의 설명과 맞다. 같은 판정이 두 번 기록되는 경로는 없다(재실행 절차를 기존 판정이 있는 실행에 쓰는 경우는 문서가 막고 있다).
- hook 오류 경로(234~241행)는 stderr에 쓰고 종료 코드 0이다. 기록 쓰기 실패는 내부 try로 삼킨다.

cto.js
- verifying은 approved 상태만 받고 applied와 겹치지 않으며, 대상 파일이 모두 files에 있고 docs가 pass여야 한다. result.json은 쓰지 않는다. 보호 경로 대응 검사에서 verifying 대상을 승인 파일로 본다. 제안서의 판정 요약과 같다.

guard-commit-signature.js
- 정규식 분기가 첫 글자로 서로 겹치지 않아 선형 시간이다(CTO T1~T4 33~34ms).

| 명령(서명 문자열은 실행 시 조합) | 종료 코드 | 판단 |
|---|---|---|
| `git commit -m x -m "<SIG>"` | 2 | 정상 차단 |
| `git commit -F- <<'EOF' ... <SIG> ... EOF` | 2 | heredoc 차단 |
| `git commit --trailer="co-authored-by=y"` | 2 | `=` 차단 |
| `git<TAB>commit`, `GIT COMMIT` | 2 | 공백·대소문자 |
| `git -C "my repo" commit ...`, `git -c "user.name=A B" commit ...` | 2 | 따옴표로 감싼 값 |
| `git rebase ... --exec "git commit --amend -m \"<SIG>\""` | 2 | 문자열 안 commit도 차단 |
| `gh pr create -b "... Generated with [Claude Code]"` | 2 | 차단 |
| `git merge-base HEAD origin/develop`(+ `git log --grep "<SIG>"`) | 0 | 오탐 해소 확인 |
| `git log --format=%B \| grep "<SIG>"` | 0 | 통과 |
| `cd /x/my-git commit-notes && grep "<SIG>" a` | 0 | `commit-` 제외로 통과 |
| `git -c user.name="A B" commit ... --trailer "<SIG>"` | 0 | 누락(권장 R1) |
| `git -c user.name='A B' commit ...` | 0 | 누락(권장 R1) |
| `git -c alias.ci=commit ci -m "<SIG>"` | 0 | 누락(권장 R1) |
| `git -c trailer.cab.key=<SIG 키> commit --trailer "cab: Claude"` | 0 | 누락(권장 R1) |
| `git --git-dir .git/x commit -m "<SIG>"` | 0 | 주석에 적힌 한계 |
| `gh api repos/o/r/pulls -f body="<SIG>"` | 0 | 누락(권장 R1) |
| `git commit -m "fix: merge co-authored-by: parsing"` | 2 | 알려진 오탐(주석에 기록) |

## 4. 지적

### 필수

없음.

### 권장

**R1. 서명 hook이 토큰 중간 따옴표 값과 별칭·설정 경유 명령을 놓친다** (`.claude/hooks/guard-commit-signature.js:10`, 주석 5~8행)
- `VALUE`의 세 번째 분기 `(?:\\.|[^\s\\"'])(?:\\.|[^\s\\])*`는 `user.name="A B"`처럼 토큰 중간에서 열린 따옴표 안의 공백에서 끝난다. 그래서 `git -c user.name="A B" commit ...`은 커밋 명령으로 인식되지 않는다. 이전 정규식(`\S+`)과 같은 한계라 회귀는 아니다. 다만 주석의 "확인하지 못하는 것" 목록에 없고, 에이전트가 실제로 쓸 수 있는 형식이다.
- 별칭(`-c alias.ci=commit ci`), trailer 키 설정(`-c trailer.<k>.key=Co-authored-by` 뒤 `--trailer "<k>: ..."`), `gh api .../pulls -f body=`도 통과한다.
- 수정점: 다음 제안에서 `VALUE`를 `(?:"[^"]*"|'[^']*'|(?:\\.|"[^"]*"|'[^']*'|[^\s\\"'])+)`처럼 토큰 안의 따옴표 묶음을 허용하는 형태로 바꾼다. 분기의 첫 글자가 서로 달라 선형 시간을 유지한다. 별칭·trailer 키 설정·`gh api`는 주석의 한계 목록에 추가한다.

**R2. Handback 메시지에 블록이 없으면 같은 실행의 앞선 text 블록을 보지 않는다** (`.claude/hooks/lib/step-common.js:82`)
- `scanTranscript`는 뒤에서부터 읽다가 Handback을 만나면 바로 반환한다. `text`에는 Handback 뒤 항목만 들어간다. 에이전트가 text에 블록을 쓰고 Handback에는 요약만 넣으면, 이전 코드는 transcript에서 text 블록을 찾아 판정했지만 지금은 '블록이 없다'로 보완을 요구한다. Handback 실행은 이어지지 않으므로 ⚠만 남는다.
- 제안서가 의도한 우선순위(Handback 우선)이고 오늘 기록에는 이 사례가 없다.
- 수정점: 둘 중 하나를 고른다. (a) 03 2절에 "SubagentHandback으로 보고하면 블록은 Handback 메시지 안에 있어야 하며, 앞선 text의 블록은 판정에 쓰지 않는다"를 적는다. (b) 다음 hook 제안에서 Handback에 블록이 없을 때 같은 실행 경계 안의 text 블록을 대신 쓴다.

**R3. ⚠ 기록 쓰기가 실패하면 보완 요구 자체가 사라진다** (`.claude/hooks/lib/step-common.js:207`)
- `appendLog`가 `return { decision: "block" }`보다 먼저 실행된다. 쓰기에서 예외가 나면 runStep의 catch로 가서 block을 출력하지 않는다. 에이전트는 보완 요구를 받지 못하고, ❓ hook 오류 기록도 같은 이유로 실패할 수 있다. 이전에는 기록 없이 block만 반환했다.
- 수정점: ⚠ 기록 `appendLog`를 try/catch로 감싸 실패해도 block 결정은 반환한다.

**R4. 재실행으로 남긴 판정이 기록 파일에서 일반 판정과 구분되지 않는다** (`docs/ai-process/03-step-feedback.md:56`)
- 문서는 "보고에 재실행으로 받은 판정임을 적는다"고만 한다. 실제로 reviewer 기록 5행·34행(23:05:38)은 22:30·22:34에 시작한 실행의 판정인데, 시작 기록 순서와 어긋나 있고 재실행이라는 표시가 없다. 기록만 읽는 사람은 원래 판정과 구분할 수 없다.
- 수정점: 다음 제안에서 입력 JSON에 `replay: true` 같은 필드를 두고 hook이 제목에 "(재실행)"을 붙이게 한다. 또는 03에 호출자가 기록 파일 대신 자기 보고에 남긴다는 점을 더 분명히 적는다.

**R5. "한 번 보완을 요구한다"는 이어진 실행에만 맞다** (`docs/ai-process/03-step-feedback.md:48`)
- SendMessage 재개는 새 SubagentStart·Stop을 일으키고 `stop_hook_active`가 false다(aa081ce6: ▶ 152행, 판정 154행). 그래서 재개한 보고가 또 틀리면 ❌/❓가 아니라 다시 `⚠ 보완 요구`가 기록된다. 재개 횟수는 2절의 "실패한 호출당 1회"가 제한하므로 반복되지는 않는다.
- 수정점: 48행 뒤에 "SendMessage로 재개한 보고는 새 실행으로 판정되어 다시 어긋나면 ⚠가 다시 기록된다"를 덧붙인다.

## 5. 보안

- 비밀값·사용자 데이터 경로 변경은 없다.
- 서명 hook의 우회 경로는 R1이다. 정책 강제용 휴리스틱이고, 대상 에이전트가 의도적으로 우회하는 위협 모델은 아니어서 권장으로 둔다.
- step hook은 transcript를 읽기만 하고, 쓰는 파일은 기존과 같은 `docs/reports/steps/`와 `result.json`이다.

## 6. 컨벤션

- 03 표(24~25행)와 hook 라벨(`RETRY_LABEL`, `HOOK_ERROR_LABEL`)이 같다.
- 03 90행 CTO 추가 필드, cto.md 46·51행, 04 34행, cto.js의 verifying 판정이 서로 맞다.
- 03 56행의 재실행 입력 필드는 `readReport`가 쓰는 필드(`agent_transcript_path`, `last_assistant_message`)와 `projectRoot`가 쓰는 `cwd`와 맞다.
