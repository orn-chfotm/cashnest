# 사용 한도 확인 수정분 리뷰

- 대상: `develop-gemini` `6d38e26872e24400f5048898329c5251d88a2741`, 범위 `cc581ac..6d38e26`
- 판정: 통과. 필수 0건, 권장 1건
- Codex 기록: `develop-merge` worktree의 `docs/reports/review/codex/gemini-delegate-r3/`. 앞 재리뷰의 대화를 이어 1회 묻고 답을 받았다. 남은 이견 없음

## 지난 권장 5건

| 지적 | 결과 |
|---|---|
| Gemini 조회 제한이 빠듯함 | 고쳐짐. 90초로 늘렸다. 이번 조회는 9.1초, codex는 4.8초였고 둘 다 `available` |
| 판정 순서 | 고쳐짐. 소진 구간과 값이 없는 구간이 함께면 `exhausted`, 크레딧과 지출 제한이 함께면 `unknown` |
| 응답 값 검사와 예외 | Gemini는 고쳐짐. null, 빈 문자열, 누락은 `unknown`, 0은 `exhausted`. 구조가 틀릴 때의 예외는 Codex가 모의 프로세스로 `reject`됨을 확인했다. Codex 쪽 값 검사는 아래에 남았다 |
| 이어받을 때의 회신 예외 | 고쳐짐. `cto.md`와 `reviewer.md`에 적혔다 |
| 초기화 시각을 모를 때 | 고쳐짐. 두 `SKILL.md`에 '확인 불가'가 적혔다 |

## 권장 지적

1. `.claude/scripts/ai-quota.js:23` Codex의 `usedPercent`는 숫자인지 확인하지 않는다. null이면 100% 남음으로 계산해 `available`이 되고, 문자열 `"100"`이면 `exhausted`가 된다. 실제 응답은 숫자였고 다른 형식이 온다는 근거는 없다.
   - 수정점: `remaining: Number.isFinite(w.usedPercent) ? 100 - w.usedPercent : NaN`으로 바꾼다.

## 확인하지 못한 것

- 실제 소진 상태의 응답과 오류 문구, 90초 시간 초과 때의 동작, macOS
- 앱 코드 변경이 없어 빌드와 앱 테스트는 실행하지 않았다
