# 단계별 피드백

> 구현: `.claude/hooks/steps/<role>.js`(단계별 콜백), `.claude/hooks/lib/step-common.js`(공통 실행기), `.claude/hooks/gate-design.js`(채택 게이트)

역할(서브에이전트)이 시작하고 끝날 때 그 단계의 hook이 실행된다. 단계마다 필수 항목, 검증, 피드백 형식이 다르며 각 파일이 따로 관리한다.

## 1. 확인 방법

- 기록: `docs/reports/steps/<role>/YYYY-MM-DD.md` (git에 포함하지 않는다)
- 항목: 판정, 요약, 사유, 확인 항목 표, 단계별 피드백, 수정점, hook 검증 오류
- hook은 `systemMessage`로 판정 한 줄도 보낸다. 화면에 표시되지 않을 수 있으므로 기록 파일을 기준으로 한다.

| 판정 | 의미 |
|---|---|
| ▶ 시작 | 단계가 시작됨. 이 뒤에 같은 agent id의 결과가 없으면 진행 중이거나 비정상 종료 |
| ✅ 성공 | 단계 성공 |
| ❌ 실패 | 역할이 실패를 보고했거나, 보완을 요구한 뒤에도 hook 검증에 실패 |
| ⏸ 보류 | 결정·정보가 필요해 멈춤 |
| 🕓 채택 대기 | Design 시안이 준비됨. 사용자 채택 필요 |
| ❓ 판정 불가 | 보완을 요구한 뒤에도 결과 블록을 읽을 수 없음 |

## 2. 결과 블록

모든 역할은 최종 응답 끝에 붙인다.

````
```step-result
{
  "status": "success",
  "summary": "한 일 한 줄",
  "reason": "판정 근거",
  "checks": [{ "id": "build", "result": "pass", "evidence": "실행한 명령과 결과, 파일 경로 등" }],
  "fixes": []
}
```
````

- `status`: `success`, `failure`, `blocked`. `result`: `pass`, `fail`, `na`(사유를 evidence에 쓴다)
- `success`에는 `fail` 항목이 없어야 한다. `failure`·`blocked`는 `fixes`가 필요하다.
- 형식이 어긋나면 hook이 한 번 보완을 요구하고, 그래도 어긋나면 ❌ 또는 ❓로 기록한다.

## 3. 단계별 항목

| 단계 | 필수 checks | 추가 필드 | hook이 확인하는 것 | 사용자가 받는 피드백 / 행동 |
|---|---|---|---|---|
| PM | requirements, pipeline, user-confirm | report, pipeline | 요구사항 문서 존재, design·cto·pl·reviewer의 실행 여부와 사유 | 요구사항, 스텝 결정 / 기획 확인 |
| Design | artifacts, requirement-fit, feasibility | topic | 3안 이상, id·내용 중복, 외부 리소스, PNG 생성 | 시안 PNG, 비교 페이지, 장단점, 추천 / 1안 채택 또는 수정 요청 |
| CTO | decision, docs | decisions, files | 결정의 근거·대안, 수정 문서 존재 | 결정과 트레이드오프 / 실패 시 확인 |
| PL | task-split, merge, build, test, protected-diff | branch | 통합 브랜치 존재, 변경 파일(git) | 통합 결과, 검수할 브랜치 / 최종 검수 |
| PA | acceptance, build, test, scope, design-match, commit | branch, commit | 브랜치·커밋 존재, 변경 파일(git) | 구현 결과 / 실패 시 확인 |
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
- 채택(또는 폐기) 전인 시안이 **하나라도** 있으면 PL·PA 호출이 차단된다. 무관한 작업도 마찬가지다. 채택하거나 폐기하면 풀린다.

## 5. 한계

- hook은 형식, 파일·브랜치의 존재, 보고 내부의 모순을 확인한다. 빌드·테스트 통과, 채택안 일치, 시안 간의 실질적인 차이는 판정하지 못한다. evidence, Reviewer, 사용자가 확인한다.
- 게이트는 `Agent` 도구 호출만 검사한다. 이미 실행한 에이전트를 이어서 호출하는 경우는 검사하지 않는다.
- `selection.json`의 Bash 쓰기 차단은 명령 문자열 휴리스틱이다.
- hook 자체가 오류로 실패하면 작업을 막지 않는다. 이때는 기록이 남지 않을 수 있다.
