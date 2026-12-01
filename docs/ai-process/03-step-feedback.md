# 단계별 피드백

> 구현: `.claude/hooks/steps/<role>.js`(단계별 콜백), `.claude/hooks/lib/step-common.js`(공통 실행기), `.claude/hooks/gate-design.js`(채택 게이트)

역할(서브에이전트)이 시작하고 끝날 때 그 단계의 hook이 실행된다. 단계마다 필수 항목, 검증, 피드백 형식이 다르며 각 파일이 따로 관리한다.

## 1. 확인 방법

- 기록: `docs/reports/steps/<role>/YYYY-MM-DD.md` (git에 포함하지 않는다)
- 항목: 판정, 요약, 사유, 확인 항목 표, 단계별 피드백, 수정점, hook 검증 오류
- hook은 `systemMessage`로 판정 한 줄도 보낸다. 화면에 표시되지 않을 수 있으므로 기록 파일을 기준으로 한다.
- 판정은 **이번 호출 이후**에 남은 같은 `task`의 기록으로 확인한다. 병렬 PA는 branch까지 맞춰 본다. 이전 실행의 기록은 쓰지 않는다. "▶ 시작" 항목에는 `task`가 없으므로 agent id로 결과 항목과 연결한다.
- 해당 기록이 없으면 성공이 아니다. hook 오류인지 구현 실패인지 몰라도 같다. 후속 작업과 병합을 보류하고, 결과물과 worktree를 보존한 뒤 원인을 해결하고 다시 검증한다.

| 판정 | 의미 |
|---|---|
| ▶ 시작 | 단계가 시작됨. 이 뒤에 같은 agent id의 결과가 없으면 진행 중이거나 비정상 종료 |
| ✅ 성공 | 단계 성공 |
| ❌ 실패 | 역할이 실패를 보고했거나, 보완을 요구한 뒤에도 hook 검증에 실패 |
| ⏸ 보류 | 결정·정보가 필요해 멈춤 |
| 🕓 채택 대기 | Design 시안이 준비됨. 사용자 채택 필요 |
| 🕓 승인 대기 | CTO의 제안 중 현재 작업이 의존하는 것이 있음. [사용자 결정](04-cto-approval.md) 필요 |
| ❓ 판정 불가 | 보완을 요구한 뒤에도 결과 블록을 읽을 수 없음 |

## 2. 결과 블록

모든 역할은 최종 응답 끝에 붙인다.

````
```step-result
{
  "status": "success",
  "task": "category",
  "summary": "한 일 한 줄",
  "reason": "판정 근거",
  "checks": [{ "id": "build", "result": "pass", "evidence": "실행한 명령과 결과, 파일 경로 등" }],
  "fixes": []
}
```
````

- `status`: `success`, `failure`, `blocked`. `result`: `pass`, `fail`, `na`(사유를 evidence에 쓴다)
- `task`: `develop-<topic>`의 `<topic>`(영문 kebab-case). 호출자가 지시서에 적는다. 지시서에 없으면 역할이 작업 주제로 정한다.
- `success`에는 `fail` 항목이 없어야 하고, 아래 표의 항목이 모두 `pass`여야 한다. `failure`·`blocked`는 `fixes`가 필요하다.
- 필수 검증을 아직 하지 않은 중간 보고는 `success`가 아니라 `blocked`다.
- 형식이 어긋나면 hook이 한 번 보완을 요구하고, 그래도 어긋나면 ❌ 또는 ❓로 기록한다.

### success에 `pass`가 필요한 항목

| 단계 | 항목 |
|---|---|
| PM | requirements, pipeline, user-confirm |
| Design | artifacts, requirement-fit |
| CTO | 없음 (decision·docs·proposals는 해당 없으면 `na`) |
| PL | task-split, merge, build, test, protected-diff |
| PA | acceptance, build, test, scope, commit |
| Reviewer | correctness, security, convention |

- `test` 예외(PL·PA): git 변경 파일에 `cashnest-backend/`가 없으면 `na`를 허용한다. 변경 파일 목록을 구할 수 없으면 허용하지 않는다.
- FE는 테스트 도구를 정하기 전까지 `test`를 `na`로 하고 evidence에 "FE 테스트 도구 미정"을 쓴다. `build`는 `pass`여야 한다.

### 검증의 구분

✅ 성공 기록이 구현 성공을 증명하지는 않는다.

| 구분 | 확인 주체 | 확인 방법 |
|---|---|---|
| 보고 형식 | hook | 결과 블록, 필수 항목, 파일·브랜치·커밋 존재 |
| 실행 검증 | 실행한 역할 | evidence에 실행한 명령, 종료 코드, 결과(또는 결과 파일 경로)를 쓴다 |
| 수용 기준 충족 | Reviewer, 사용자 | evidence와 결과물을 대조한다 |

단계 기록은 git에 포함하지 않는다. PL은 `docs/reports/pl/` 최종 보고에 검증한 커밋, 실행 명령, 종료 코드, 결과를 남긴다.

## 3. 단계별 항목

| 단계 | 필수 checks | 추가 필드 | hook이 확인하는 것 | 사용자가 받는 피드백 / 행동 |
|---|---|---|---|---|
| PM | requirements, pipeline, user-confirm | report, pipeline | 요구사항 문서 존재, design·cto·pl·reviewer의 실행 여부와 사유 | 요구사항, 스텝 결정 / 기획 확인 |
| Design | artifacts, requirement-fit, feasibility | topic | 3안 이상, id·내용 중복, 외부 리소스, PNG 생성 | 시안 PNG, 비교 페이지, 장단점, 추천 / 1안 채택 또는 수정 요청 |
| CTO | decision, docs, proposals | decisions, files, proposals, applied | 판단의 근거·대안, 수정 문서 존재, 제안서 형식, 보호 문서 수정과 승인의 대응 | 판단·추천, 승인 요청, 처리한 제안 / 제안별 승인·반려·수정 요청 |
| PL | task-split, merge, build, test, protected-diff | branch | 통합 브랜치 존재와 이름, HEAD 커밋·변경 파일(git) | 통합 결과, 검수할 브랜치 / 최종 검수 |
| PA | acceptance, build, test, scope, design-match, commit | branch, commit | `commit`이 `develop-<task>-PA<N>`의 최신 커밋이며 통합 브랜치에 없는 새 커밋, 변경 파일(git) | 구현 결과 / 실패 시 확인 |
| Reviewer | correctness, security, convention, design-match | report, findings | 보고서 존재, 지적 형식, 필수 지적과 성공의 모순 | 필수/권장 지적과 수정점 / 실패 시 확인 |

세부 필드 형식은 `.claude/agents/<role>/<role>.md`를 따른다.

## 4. 디자인 시안 채택

1. Design이 `docs/artifacts/design/<topic>/`에 3안 이상의 HTML과 `variants.json`을 만든다.
2. Design hook이 Edge(없으면 Chrome) headless로 안별 PNG를 캡처하고 `compare.html`을 만든다.
3. 사용자가 PNG나 `compare.html`을 보고 채팅으로 채택안을 알려준다.
4. **메인 세션**이 같은 폴더에 `selection.json`을 기록한다. 사용자의 답 없이 만들지 않는다.
   ```json
   { "selected": "B", "note": "사용자의 추가 요청" }
   ```
5. 이후 구현은 채택안의 HTML·PNG와 `note`를 기준으로 한다. PA와 Reviewer는 `design-match`로 보고한다.

- 수정을 요청하면 이전 라운드를 `{ "selected": null, "note": "폐기 사유" }`로 닫고, 새 폴더 `<topic>-r2`에 다시 만든다.

### PL·PA 호출 게이트

PL·PA를 호출하는 지시서에는 그 작업이 의존하는 시안을 한 줄로 적는다. 줄 전체를 아래 형식으로 쓴다.

```
design: <topic>[, <topic>]   # 의존하는 채택 시안
design: none                 # 의존하는 시안 없음
```

| 지시서 | hook의 처리 |
|---|---|
| `design: <topic>` | 적은 시안만 검사한다. 시안이 없거나, 채택 대기이거나, 폐기됐거나, 채택 정보가 잘못되면 차단 |
| `design: none` | 통과. topic과 함께 쓰면 차단 |
| 표기 없음 | 전체 검사. 채택(또는 폐기) 전인 시안이 하나라도 있으면 차단 |

수정 라운드를 거쳤으면 채택한 라운드의 폴더명(`<topic>-r2`)을 적는다.

## 5. 한계

- `design: none`이나 topic을 잘못 고른 경우는 게이트가 잡지 못한다.
- hook은 형식, 파일·브랜치·커밋의 존재, 보고 내부의 모순을 확인한다. 빌드·테스트 통과, 채택안 일치, 시안 간의 실질적인 차이는 판정하지 못한다. evidence, Reviewer, 사용자가 확인한다.
- 게이트는 `Agent` 도구 호출만 검사한다. 이미 실행한 에이전트를 이어서 호출하는 경우는 검사하지 않는다.
- `selection.json`의 Bash 쓰기 차단은 명령 문자열 휴리스틱이다.
- hook 자체가 오류로 실패하면 작업을 막지 않는다. 이때는 기록이 남지 않을 수 있다.
