# upload 중단과 다음 작업 인계 (2026-12-31 오후)

다른 컴퓨터에서 이어서 작업할 때 이 문서부터 읽는다. 작성: 메인 세션. [이전 인계 문서](2026-12-28-ai-base-handoff.md)를 대신한다. 다만 upload와 상관없이 남은 확인(그 문서 3.4절)은 그대로 유효하다.

## 1. 현재 위치

- 2차 순서: ~~ai-base~~ → **upload(서버 구현 끝, 리뷰 전)** → ai-report → ai-chat → social-auth([로드맵](2026-12-27-phase2-roadmap.md)).
- 사용자 요청으로 2026-12-31 15:28에 멈췄다. 하다 만 코드는 없다. 멈춘 것은 실제 모델 측정뿐이다(18회 중 11회 완료).

| 브랜치 | 상태 |
|---|---|
| `develop` | `964fd25`. Codex·Gemini 협업과 사용 한도 규칙까지 들어 있다. upload는 없다 |
| `develop-upload` | upload 서버 전체와 위 `develop`의 규칙. 마지막 코드 커밋 `2cdbb0f`, 그 뒤는 `.claude/`와 문서뿐이다. **리뷰를 통과하지 않아 `develop`에 병합할 수 없다** |

확인한 것: `2cdbb0f` 전체 테스트 118개 클래스 1,641건 통과. 측정 11회 모두 처리됐고, 전에 있던 '출금이 수입으로 바뀜'과 '같은 거래를 놓침'은 나오지 않았다([PL 보고 5.10절](../pl/2026-12-29-upload.md)).

## 2. 이어서 할 일 (순서대로)

| # | 작업 | 담당 | 내용 |
|---|---|---|---|
| 1 | 실제 모델 측정 마무리 | PL | 멈춘 측정이라 18회를 처음부터 다시 한다. [도구와 가상 파일](../pl/upload-measure/README.md). Ollama가 없으면 건너뛰고 그 사실을 리뷰 지시서에 적는다 |
| 2 | PL 최종 확인 | PL | PA16·PA17 통합 diff와 문서(80127c9)의 대조. PL이 보고하기 전에 멈춰서 이 확인의 기록이 없다. 5.10절과 7절도 갱신한다 |
| 3 | 측정 결과로 '검증 전' 표기 정리 | CTO 제안 → 사용자 승인 | 제목 목록과 새 규칙의 실제 모델 결과 두 곳. 제목 목록은 실제 은행·카드사 파일로 확인하지 못했으므로 그대로 둔다 |
| 4 | upload 서버 전체 재리뷰 | Reviewer | 첫 줄 `review: develop-upload <커밋>`. 1차 리뷰는 필수 4건이었고([보고](../review/2026-12-30-upload.md)) 모두 고쳤다. 그 뒤 PA12~PA17이 들어갔다. 볼 곳은 PL 보고 9절 |
| 5 | FE 문서 한 곳 수정 | CTO 제안 → 사용자 승인 | `cashnest-frontend/docs/data/04-file-upload.md`의 '확인 못함'에도 이유를 보인다는 문장이 서버와 다르다. 서버는 `UNCHECKED`의 이유를 null로 보낸다. 6번 전에 한다 |
| 6 | 화면 구현(2차) | PL → PA | 3절 |
| 7 | 전체 리뷰 → 사용자 확인 → `develop` 병합·push | | [기획서](2026-12-29-upload.md)의 상태 표시도 갱신한다 |

## 3. 화면(2차)에서 지킬 결정

지시서에 `design: upload-r3`을 적는다. 기준은 [계약](../../project/03-api-contract.md)과 [FE 업로드 규칙](../../../cashnest-frontend/docs/data/04-file-upload.md)이며, 아래와 다르면 문서를 확인하고 사용자에게 묻는다.

- 시안: 후보 확인 화면은 `docs/artifacts/design/upload-r3/A.html`, 업로드 목록·올리기·오류 안내·캘린더 진입은 `docs/artifacts/design/upload/A.html`.
- 비슷한 거래는 나란히 보이고 나머지는 '외 n건'. 상대가 같은 파일이면 '이 파일의 n행'. 비교표에 '유형' 행을 늘 보인다. 값을 고쳐도 중복 표시는 남는다.
- 읽지 못한 값은 칸을 비우고 이유만 보인다.
- 유형이 빈 행은 '유형 없음'으로 표시한다. 카테고리를 고르면 유형도 정해진다. 선택 팝업은 지출·수입 제목으로 나눈다.
- 유형이 섞인 여러 행을 지정하면 '유형 없음 n건'은 따로 지정한다. 일괄 지정 직후 한 번 '되돌리기'를 준다.
- 저장에서 빠지는 건수는 직접 뺀 것 → 오류 → 유형 없음 → 카테고리 없음 순으로 센다. 저장 전 확인 창이 있다.
- 중복 확인을 마치지 못하면 "AI로 중복 확인을 마치지 못했습니다"로 안내한다. 서버가 직접 표시한 중복은 그대로 보인다.
- 할 일: FE `HttpStatus`에 503과 413이 없다. 최대 1,000행 표에 가상 스크롤 라이브러리가 필요하면 사용자 승인을 받는다. Next.js 프록시로 10MB·5MB 파일 전송을 확인한다.

## 4. upload에서 정해진 것

값과 규칙의 기준은 `docs/project/`와 `cashnest-backend/docs/upload/01-upload-processing.md`다. 사용자 결정의 목록은 PL 보고 8절이다. 그 뒤 2026-12-31에 정한 것은 아래와 같다(제안 `upload-header-rule-doc`, 네 가지 모두 '가').

1. 금액 열이 하나인 파일(카드 내역)은 AI에 열을 계속 묻는다.
2. 서버가 중복 의심으로 표시한 행의 나머지 비슷한 거래는 AI에 묻지 않는다.
3. AI를 부르지 않고 끝난 다른 양식 파일도 사용량 1회로 센다.
4. 카드번호·승인번호·시간 열은 항상 제외한다. 카드번호 열로만 카드를 구별하는 파일은 결제수단이 빌 수 있다.

확인하지 못한 것: 실제 OpenAI(키 없음), 실제 은행·카드사 파일, 운영 환경의 정상 종료, 20MB를 넘는 요청.

## 5. 새로 생긴 작업 규칙 (2026-12-30~31)

- CTO와 Reviewer는 결론을 내기 전에 Codex와 근거를 주고받는다([codex-consult](../../../.claude/skills/codex-consult/SKILL.md)).
- CTO와 Design은 이미지·자료 분석, 검증, 이미지 생성을 Gemini에게 맡긴다. `gemini`가 아니라 `agy`로 부른다([gemini-delegate](../../../.claude/skills/gemini-delegate/SKILL.md)).
- 부르기 전에 `node .claude/scripts/ai-quota.js codex|gemini`로 남은 한도를 확인한다. 한도를 다 썼거나 도중에 끊기면 Claude 역할이 이어받는다.
- 한도가 실제로 바닥난 상황, macOS, CTO·Design이 Gemini로 실제 작업을 끝낸 사례는 아직 확인하지 못했다. 다른 컴퓨터가 macOS면 첫 호출에서 확인한다.
- 남은 권장 1건: `ai-quota.js`가 Codex의 `usedPercent`가 숫자인지 확인하지 않는다([리뷰 r3](../review/2026-12-31-gemini-delegate-r3.md)). 실제로 본 적 없는 응답이라 고치지 않았다.

## 6. 다른 컴퓨터에서 시작하기

1. 코드를 받는다. 처음이면 clone부터 한다. Windows면 `git config core.longpaths true`도 실행한다.
   ```
   git fetch origin
   git checkout develop && git pull --ff-only
   git checkout develop-upload && git pull --ff-only
   ```
2. Claude Code에 이렇게 요청한다: **"docs/reports/pm/2026-12-31-upload-handoff.md 읽고 이어서 진행"**
3. 로컬 환경은 [이전 인계 문서 4절](2026-12-28-ai-base-handoff.md)의 3~4항대로 준비한다. `.env` 파일은 git에 없으므로 그 컴퓨터에서 직접 만든다.
4. **DB 주의**: `develop-upload`의 BE를 실행하면 V6(업로드 테이블)이 적용된다. V6는 아직 리뷰 전이라 고쳐질 수 있다. 고쳐지면 그 DB는 다시 만들어야 하므로 개발용 DB 대신 임시 DB를 쓰는 것을 권한다. 원래 컴퓨터의 `cashnest-postgres`에는 V6를 적용하지 않았다.
5. Codex와 Gemini를 쓰려면 `codex login`, `agy login`을 사용자가 직접 한다. 로그인이나 설치가 안 되면 Codex가 필요한 검토는 멈추고 보고한다. 한도 소진과 달리 자동으로 이어받지 않는다.

옮겨지지 않는 것:
- 리뷰 통과 기록(`docs/reports/steps/`), AI 메모리, 이전 에이전트의 대화. 역할 에이전트는 새로 부르고 이 문서와 PL 보고를 읽게 한다.
- 원래 컴퓨터의 `worktrees/develop-merge`와 병합이 끝난 로컬 브랜치. 필요 없다.

## 7. 작업 규칙 요약

메모리에만 있던 내용까지 포함한다.

- 커밋(병합 커밋 포함)과 PR에 AI 서명을 넣지 않는다. `develop`·`main` 병합과 push는 사용자 확인 후에 한다.
- 사용자에게 선택을 물을 때는 선택지마다 설명, 장단점, 예시와 추천을 함께 준다. 제안 id만으로 말하지 않는다.
- 구현은 테스트를 먼저 쓴다. `.env`의 비밀값(`JWT_SECRET` 등)은 읽거나 출력하지 않고 환경 변수로만 쓴다. Codex와 Gemini 요청에도 넣지 않는다.
- 역할 모델: CTO는 fable, PM·PL·Reviewer는 opus, Design·PA는 sonnet.
- 다른 프로젝트의 프로세스와 컨테이너는 건드리지 않는다. 포트는 저장소 설정이 아니라 실행 인자로만 바꾼다.
- 리뷰를 통과한 뒤 `docs/reports/` 밖의 파일을 바꾸면 다시 리뷰받아야 한다.
