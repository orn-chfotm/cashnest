# Gemini 위임과 사용 한도 확인 재리뷰

- 대상: `develop-gemini` `cc581ac81b0641c7fdb9a68eb6afe63cb06f851b`, 범위 `be9f4af..cc581ac`
- 판정: 통과. 필수 0건, 권장 5건
- Codex 기록: `develop-merge` worktree의 `docs/reports/review/codex/gemini-delegate-r2/`, 요청·응답 2회, 남은 이견 없음

## 확인한 것

| 항목 | 결과 |
|---|---|
| 지난 권장 5건 | 모두 반영됐다. 쓰기 제한 시험은 메인 세션의 결과를 인용했다 |
| 호출 전 한도 확인 | 두 skill, 세 역할, `01-roles.md`에 적혀 있다. 이어서 물을 때도 확인한다 |
| 소진과 도중 중단 | 두 경우 모두 Claude 역할이 이어받고, 이어받은 사실과 범위를 기록한다. Codex나 Gemini가 동의했다고 적지 못하게 한다 |
| Reviewer의 이어받기 | `docs/reports/review/codex/<task>/NN-claude.md`에 Write로 적으므로 읽기 전용 제한과 맞는다 |

### 한도 확인을 써 본 결과

- Codex를 부르기 전마다 5절의 명령을 실행했다. 두 번 모두 `available`, 종료 코드 0이었고 안내대로 불렀다. Reviewer 권한에서 hook에 막히지 않았다.
- codex 조회는 처음에 7초가 걸렸다. 네 번 실행한 뒤 새로 남은 프로세스는 없었다.
- gemini 조회는 네 번 모두 `available`이었고 18.0~27.5초가 걸렸다.
- `exhausted`와 `unknown`은 실제로 겪지 못해 이어받기 절차는 실행하지 못했다. 판정은 가상 값으로만 확인했다.

## 권장 지적

1. `.claude/scripts/ai-quota.js:7` 제한이 30초인데 Gemini 조회가 평소에도 최대 27.5초 걸린다. 조금만 느려지면 `unknown`이 되어 한도를 모른 채 부르게 된다.
   - 수정점: Gemini 조회의 제한을 늘린다(예: 60~90초).
2. `.claude/scripts/ai-quota.js:28` 판정 순서에 틈이 두 가지 있다. 크레딧이 있으면 `spendControlReached`가 참이어도 `available`이다. 실제로 막히는지는 확인하지 못했다. 또 14행은 값이 없는 구간이 있으면 다른 구간이 0이어도 `unknown`이라 12행의 주석과 다르다.
   - 수정점: 소진된 구간을 먼저 검사하고 값이 없는 구간은 그다음에 본다. 크레딧과 차단 신호가 함께 있으면 우선순위를 확인하기 전까지 `unknown`으로 둔다.
3. `.claude/scripts/ai-quota.js:33` 응답 값을 검사하지 않고 계산한다. `remaining_fraction`이 null이면 0으로 계산돼 `exhausted`가 되고, `groups`가 배열이 아니거나 원소가 null이면 예외가 난다. 예외가 데이터 콜백 안에서 나므로 `unknown`이 아니라 안내에 없는 종료로 끝날 것으로 보인다. 실제 응답에서 이런 값은 보지 못했다.
   - 수정점: 숫자인지 먼저 확인하고, `onLine`에서 난 예외를 `finish(reject, e)`로 넘겨 `unknown`으로 처리한다.
4. `.claude/agents/cto/cto.md:31` 응답과 회신 없이 끝내지 말라는 문장에 이어받기 예외가 없다. `reviewer.md` 25행의 반박 회신 의무도 같다. 바로 다음 줄에 이어받기 지시가 있어 뜻은 짐작할 수 있다.
   - 수정점: 한도 소진으로 이어받을 때는 응답과 회신을 기다리지 않는다고 적는다.
5. `.claude/skills/codex-consult/SKILL.md:116` 이어받으면 한도 초기화 시각을 적으라고 하지만, 오류 문구로만 소진을 알았으면 시각을 알 수 없다. `gemini-delegate/SKILL.md` 116행도 같다.
   - 수정점: 알 수 없으면 '확인 불가'로 적게 한다.

1~3번에서 `available`이나 `unknown`으로 잘못 나와도 호출이 실패하면 오류 문구를 보고 이어받는다. 3번처럼 `exhausted`로 잘못 나오면 외부 검토를 건너뛰지만, Claude가 이어받고 그 사실을 보고한다. 그래서 모두 권장으로 둔다.

## Codex 의견의 처리

- 3번의 null 판정을 처음에 필수로 봤다. 실제 응답에서 확인되지 않았고 작업이 멈추지 않는다고 답하자 권장으로 동의했다.
- Gemini의 로그인·설치 문제 규칙도 필수로 봤다. 내가 요청에 메인 세션의 설명을 사용자 결정으로 잘못 적은 것이 원인이었다. 바로잡은 뒤 지적에서 빼는 데 동의했다.

## 참고

- Gemini의 로그인·설치 문제는 항상 `blocked`가 아니다. `gemini-delegate/SKILL.md` 111행은 Gemini 없이 완료 기준을 만족할 수 있으면 대신 끝내고 보고하게 한다. 이전 커밋의 규칙을 유지한 것이지만 메인 세션의 설명과는 조금 다르다.

## 확인하지 못한 것

- 실제로 한도가 소진된 상태의 응답과 오류 문구, macOS, `mcp` 거부 규칙
- 시간 초과 때 codex 프로세스가 남는지. 49행은 shell로 띄운 프로세스를 강제로 끝내지 않는다
- 앱 코드 변경이 없어 빌드와 앱 테스트는 실행하지 않았다. `ai-quota.js`에는 커밋된 테스트가 없다
