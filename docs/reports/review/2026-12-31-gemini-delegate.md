# Gemini(agy) 위임 skill 리뷰

- 대상: `develop-gemini` `be9f4af1e65d2cf104daef60b5d559979b49f594`, 기준 `dd593c1`(`develop`)
- 판정: 통과. 필수 0건, 권장 5건
- Codex 기록: `develop-merge` worktree의 `docs/reports/review/codex/gemini-delegate/`, 요청·응답 2회, 남은 이견 없음

## 확인한 것

| 항목 | 결과 |
|---|---|
| 사용자 요구 | 별도 skill, CTO·Design 연결, 방향은 Claude가 정하고 Gemini가 수행, `agy` 호출, 응답 확인과 되묻기가 모두 적혀 있다 |
| 공통 설정 | 이 프로젝트의 이름이나 업무 규칙을 넣은 곳을 찾지 못했다 |
| 명령 | `agy --help`(1.6.6)에 문서의 옵션과 `login`, `usage`, `models`가 있다. 문서의 옵션으로 직접 한 번 호출해 올바른 JSON을 받았다 |
| 권한 설정 | 셸 명령이 거부 규칙으로 막히는 것을 직접 확인했다. `write_file` 거부는 작성 때의 기록에서 확인했다 |
| 지난 리뷰의 권장 3건 | `exec-options.md`에 모두 반영됐다 |

## 권장 지적

1. `.claude/skills/gemini-delegate/references/agy-options.md:22` 거부된 동작을 `denied_actions`로 알아낸다고 하지만, 거부 규칙에 막힌 동작은 거기에 나타나지 않았다. 직접 호출에서 셸 명령이, 작성 때의 `01-response.json`에서 `write_file`이 거부됐는데 둘 다 `denied_actions` 키가 없고 `status`는 `SUCCESS`였다. 거부 사실은 모델이 답에 적어서 알 수 있었다.
   - 수정점: `denied_actions`와 오류 출력에 나타나지 않을 수 있다고 적고, `unverified`와 답의 근거로 자료를 실제로 읽었는지 확인하게 한다. 불분명하면 같은 대화에서 다시 묻는다.
2. `.claude/skills/gemini-delegate/references/agy-options.md:57` 파일 쓰기와 셸 명령을 막는다고 단정하지만, `settings.json`에는 `write_file`, `command`, `mcp`, `.env`의 `read_file` 규칙만 있다. agy에는 `edit_file`, `run_workflow`(Python 실행), 서브에이전트도 있으며 같은 규칙이 적용되는지 확인되지 않았다. `.env` 정규식의 대소문자와 상대 파일명 처리도 확인되지 않았다.
   - 수정점: 메인 세션이 무해한 파일로 시험하고, 막히지 않는 도구가 있으면 거부 규칙을 추가한다. 시험 전에는 확인하지 못했다고 적는다. 우회가 실제로 되면 필수로 다시 판단할 사항이다.
3. `.claude/skills/gemini-delegate/references/agy-options.md:35` 이어 묻기 예시에 `cd`, `D`, `S`가 없고, 응답 확인(27행)과 그림 복사(48행) 예시에도 `cd`가 없다. Design hook은 메인 작업 폴더에서 시안을 찾으므로 그림이 worktree에 복사되면 시안에서 빠질 수 있다. 15행의 `echo`는 agy가 실패해도 Bash의 종료 코드를 0으로 만든다.
   - 수정점: 예시마다 `cd`와 필요한 변수를 넣고, 그림은 시안 HTML이 있는 폴더 기준으로 복사하게 한다. 종료 코드는 출력한 뒤 그대로 반환한다.
4. `.claude/docs/ai-process/01-roles.md:44` Design이 Bash를 받았지만 용도 제한은 지시문뿐이라는 한계가 없다. hook은 보호 경로와 `develop`·`main`의 커밋·병합을 막지만, 작업 브랜치의 `git commit`, `push`, 코드 폴더 쓰기는 막지 않는다. 코드 폴더 쓰기는 전에도 Write로 가능했다.
   - 수정점: Design의 Bash 용도는 지시문으로만 제한되며 hook이 막지 않는 동작이 있다고 적는다. 강제가 필요하면 hook에 Design용 규칙을 따로 제안한다.
5. `.claude/skills/gemini-delegate/SKILL.md:25` 시안 PNG의 분석을 맡긴다고 하지만, PNG는 Design이 끝난 뒤 hook이 만들고 `design.md`는 직접 만들지 못하게 한다. 첫 실행에서는 자기 시안의 PNG가 없다.
   - 수정점: 참고 이미지와 이전 라운드에서 hook이 만든 PNG가 있을 때 맡긴다고 적는다.

## Codex 의견의 처리

- Codex는 처음에 3번을 필수로 봤다. 변수 누락은 바로 드러나는 실패이고, 그림이 조용히 빠지려면 HTML과 그림이 서로 다른 폴더에 있고 파일 확인도 빠져야 한다고 답했다. Codex가 권장으로 낮추는 데 동의했다.
- Codex가 새로 낸 종료 코드 지적은 3번에, 정규식 지적은 2번에 합쳤다.

## 확인하지 못한 것

- `edit_file`, `run_workflow`, 서브에이전트의 제한: 예시 파일로 시험하려 했으나 Claude Code의 자동 모드가 실행을 막았다. 다시 시도하거나 우회하지 않았다.
- hook이 막지 않는 Design 명령은 실행하지 않고 `guard-protected.js`와 `guard-unreviewed.js`의 코드로 판단했다.
- `.env` 읽기 거부, 이미지 생성, PDF 분석, 그림이 들어간 캡처는 메인 세션의 결과를 인용했다. 실제 CTO·Design이 끝까지 일한 사례와 macOS 동작은 확인되지 않았다.
- 코드 변경이 없어 빌드와 테스트는 실행하지 않았다.
