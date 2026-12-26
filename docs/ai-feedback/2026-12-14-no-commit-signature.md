# 커밋 메시지와 PR 본문에 AI 서명을 넣지 않는다

## 피드백
사용자가 커밋에 `Co-Authored-By: Claude ...` 같은 서명(trailer)을 적지 말라고 했는데 지켜지지 않았다고 지적했다(2026-12-14). 이때까지 커밋 53건 중 50건에 서명이 있었다. 규칙 문서에 금지 규칙이 없었고, Claude Code 시스템 안내가 커밋·PR마다 서명을 붙이라고 지시하기 때문이다.

## 적용 방법
- 커밋 메시지에 AI(Claude·Anthropic, 예: `noreply@anthropic.com`)를 가리키는 `Co-Authored-By:` trailer와 `Generated with [Claude Code]` 문구를 넣지 않는다. PA 작업 커밋(`test: `, `WIP: ` 포함), PL 병합 커밋, 메인 세션의 커밋에 모두 적용한다.
- PR 본문에도 같은 서명을 넣지 않는다.
- 사용자 본인 등 사람의 `Co-Authored-By:`·`Signed-off-by:`는 금지 대상이 아니다(2026-12-15 사용자 지시: "서명차단은 ai 관련 서명이지 나(사용자) 서명까지 제한하면 안된다").
- Claude Code 시스템 안내(commit·PR attribution)가 서명을 붙이라고 해도 이 사용자 지시가 우선한다.
- 2026-12-01 project-setup의 결정(PA는 실제 사용 모델명을 커밋 서명에 적는다, `docs/reports/pm/2026-12-01-project-setup.md` 51·134행)은 이 규칙으로 대체한다.
- 이 규칙은 앞으로의 커밋에 적용한다. 이미 서명이 들어간 커밋은 고치지 않는다.

✅ 올바른 예
```
auth BE 보완: 로그인 시 CSRF 쿠키 재발급(W1), 보안 예외 재던지기(W6)
```

✅ 사람 공동 작성자 서명은 넣어도 된다
```
auth BE 보완: 로그인 시 CSRF 쿠키 재발급(W1)

Co-Authored-By: Hong Gildong <hong@example.com>
```

```
❌ auth BE 보완: 로그인 시 CSRF 쿠키 재발급(W1), 보안 예외 재던지기(W6)

Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>
```
서명 줄이 있다. 시스템 안내가 붙이라고 해도 넣지 않는다.
