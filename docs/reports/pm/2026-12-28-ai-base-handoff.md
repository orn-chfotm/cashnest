# ai-base 완료와 다음 작업 인계 (2026-12-28 저녁)

다른 컴퓨터에서 이어서 작업할 때 이 문서부터 읽는다. 작성: 메인 세션. 같은 날 오전의 [이전 인계 문서](2026-12-28-session-handoff.md)를 대신한다.

## 1. 현재 위치

- **ai-base는 끝났다.** 구현·통합·리뷰(r3, 필수 0건·권장 3건)를 마쳤고, 사용자가 `develop` 병합과 push를 승인했다(2026-12-28).
- 리뷰를 통과한 커밋: `d24419e`. 그 뒤 `develop-ai-base`의 커밋은 `docs/reports/`의 문서뿐이다.
- 다음 topic은 **upload**다. 시작하기 전에 3절의 작업을 먼저 한다.
- 2차 순서: ~~ai-base~~ → **upload** → ai-report → ai-chat → social-auth([로드맵](2026-12-27-phase2-roadmap.md)).
- `main` 병합 시점은 사용자가 정한다. 아직 하지 않았다.

## 2. ai-base에서 정해진 것

이전 인계 문서와 [ai-base 기획](2026-12-27-ai-base.md)의 내용 중 아래와 다른 것은 폐기됐다. 기준은 `docs/project/`와 `cashnest-backend/docs/`의 문서다.

| 주제 | 결정 | 기준 문서 |
|---|---|---|
| 사용량 카운팅 | **결과를 완성한 요청만 센다.** 시작할 때 1회를 예약하고, 완성하지 못하면 이유와 관계없이 취소한다(잘린 응답, 컨텍스트 초과, 저장 실패 포함). 기획 L5의 'AI 실패만 취소'는 폐기 | [계약 §7](../../project/03-api-contract.md), [데이터 모델 §7](../../project/04-data-model.md), [AI 호출 규칙](../../../cashnest-backend/docs/ai/01-ai-call.md) 3·5 |
| 결과를 못 받아도 1회가 셀 수 있는 경우 | 처리 중 서버 중단, 취소 자체의 실패, 완성 뒤 연결 끊김. 감수한다 | 요구사항 §8 #10 |
| AI 연결 방식 | `cashnest.ai.provider` = `mock`(기본) / `openai`(prod) / `ollama`(로컬 LLM). 자동 전환 없음. 한도와 카운팅은 방식과 무관 | [아키텍처 §5.1](../../project/02-architecture.md) |
| 폴더 구조 | `ai/client/` 아래 `openaicompat`(공통 호출), `api`, `local`, `mock`. 기능 코드는 `AiExecutor`와 공통 interface만 쓴다 | AI 호출 규칙 12 |
| 로컬 모델 | 텍스트·이미지 모두 `qwen3.5:4b`, 시간 제한 5분, 생각하기 끔. **`qwen3:8b`는 쓰지 않는다**: 긴 입력을 오류 없이 잘라 일부만 읽은 결과가 정상으로 보인다 | 아키텍처 §9 #11·#12 |
| 데이터 보호 | Ollama 주소는 그 컴퓨터만 허용. Ollama cloud 모델 금지는 문서 규칙이며 코드가 막지 않는다 | 아키텍처 §5.1 |

확인한 범위: 전체 빌드 716건 통과(`88a8fc7`), 실제 Ollama 4건(텍스트, 이미지, 너무 긴 입력, 연결 불가). **실제 OpenAI 호출은 키가 없어 확인하지 않았다.** 상세: [PL 보고](../pl/2026-12-28-ai-base.md), [리뷰 r3](../review/2026-12-28-ai-base-r3.md).

## 3. 진행할 작업

### 3.1 upload 시작 전 (먼저 할 일)

> **2026-12-29 갱신: 아래 1~4는 `develop-ai-followup`에서 끝났고 리뷰를 통과했다**([PL 보고](../pl/2026-12-29-ai-followup.md), [리뷰](../review/2026-12-29-ai-followup.md)). `develop` 병합 여부는 git으로 확인한다. 다음은 upload 기획이다.
>
> 남은 권장 1건(리뷰 R1): 프록시 차단은 HTTP 프록시에만 확실하다. JVM 옵션 `socksProxyHost`를 주고 `socksNonProxyHosts`를 빈 값으로 두면 Ollama 요청도 SOCKS 프록시로 갈 수 있다(소스로 확인, 실행 재현 없음). AI 호출 문서 규칙 12와 `OllamaClientConfig` 주석을 'HTTP 프록시'로 좁힌다. 문서는 CTO 제안과 사용자 승인이 필요하므로 upload의 제안과 함께 처리한다.

| # | 작업 | 담당 | 내용 |
|---|---|---|---|
| 1 | Ollama 요청의 프록시 차단 | PL → PA | 리뷰 r3 P1. 특수한 JVM 프록시 옵션에서 로컬 요청이 프록시로 나갈 수 있다(기본 설정에서는 나가지 않음). 로컬 방식에만 `Proxy.NO_PROXY`를 주고, 프록시 옵션을 켠 테스트를 먼저 쓴다 |
| 2 | 설정 누락 기동 실패 테스트 | PL → PA | 리뷰 r3 P2. `openai`·`ollama` 블록이나 `temperature`가 없을 때. 1과 함께 한다 |
| 3 | '⚠ 검증 전' 표기 정리 | CTO 제안 → 사용자 승인 | 리뷰 r3 P3. `01-stack-and-structure.md`와 `ai/01-ai-call.md`의 Ollama 부분만 푼다. OpenAI 표기는 유지. 'OpenAI만 있다'는 전제로 남은 문장(루트 `CLAUDE.md` 3행, 아키텍처 20·139행 등)도 함께 묶는다 |
| 4 | JWT 변조 테스트 2건의 간헐 실패 | PL → PA | `UsersMeApiTest.tamperedSignatureReturnsUnauthorized`, `JwtTokenProviderTest.tamperedSignatureIsRejected`. 약 1/16 확률로 실패한다. 서명 마지막 문자를 바꿔도 같은 값으로 해독되는 경우가 있어서다. 보안 결함이 아니라 테스트 결함이다. 고칠 때까지 전체 빌드에서 이 2건만 실패하면 재실행한다 |

1~4는 `develop-ai-base`가 아니라 `develop`에서 새 브랜치(예: `develop-ai-followup`)를 만들어 한 번에 처리하는 것을 권한다. upload와 섞이지 않고 리뷰 범위가 작다.

### 3.2 사용자가 정할 것

| # | 질문 | 언제 |
|---|---|---|
| 1 | upload 착수 질문 U-a~U-i(영수증 저장 여부, HEIC, 후보 단위, 텍스트 형식 등) | upload 기획 때. 권장안은 [로드맵](2026-12-27-phase2-roadmap.md)의 'upload (착수 전)' 표 |
| 2 | 로컬 LLM에서 약 4,096 token을 넘는 입력을 나눠 보내는 방법 | upload 기획 때(아키텍처 §9 #12). 지금은 거절되어 503이 되고 사용량은 늘지 않는다 |
| 3 | 다시 시도해도 소용없는 실패(입력이 너무 긺, 답변 거부)의 안내 문구 | upload 화면 기획 때. 지금은 모두 "AI 응답을 받지 못했습니다. 잠시 후 다시 시도해주세요."다 |
| 4 | Ollama cloud 모델을 코드로도 막을지 | 필요할 때 |

### 3.3 upload에서 반드시 확인할 것

- **화면 쪽 시간 제한**: 로컬 LLM은 한 번에 1분 안팎, 최대 5분 걸린다. Next.js rewrites 프록시의 제한이 더 짧으면 화면은 실패인데 사용량은 1회 늘어난다. 업로드 1회에 AI를 두 번 부르는 경우까지 확인한다.
- FE `HttpStatus` 상수에 503이 없다. 429·503 안내와 남은 횟수 표시, AI 안내 문구 화면은 upload에서 만든다.
- 결과 변환과 저장은 `AiExecutor`에 넘기는 작업 안에서 끝낸다. 밖에서 실패하면 사용량이 돌아오지 않는다(AI 호출 규칙 3).
- 모의 예시(`MockAiExample`)를 기능별로 등록한다. 등록하지 않으면 503이다.
- `AiStructureTest`의 검사 범위를 다른 도메인의 기능 서비스까지 넓힌다(리뷰 r3 3.3절).
- 작은 로컬 모델이라 분류가 틀릴 수 있다(커피를 '생활'로 분류). 저장 전 사용자 확인이 꼭 필요하다.
- 새 마이그레이션 번호는 V6부터다.

### 3.4 이전부터 남은 확인

- 디자인 캡처 hook의 Windows 확인(CTO 제안 `design-capture-macos-browser`). upload는 Design 단계가 있으므로 Windows에서 진행하면 그 전에 확인한다. `context-compact-rule`, `git-core-longpaths`도 `result.json`이 없는 제안이다.
- 브라우저 확인: 전역 진행 바, access token 만료 뒤 재발급과 재시도.
- ledger 1·2차 리뷰 권장 사항.

## 4. 다른 컴퓨터에서 시작하기

1. 코드를 받는다. 처음이면 clone부터 한다. Windows면 `git config core.longpaths true`도 실행한다.
   ```
   git fetch origin
   git checkout develop
   git pull --ff-only
   ```
2. Claude Code에 이렇게 요청한다: **"docs/reports/pm/2026-12-28-ai-base-handoff.md 읽고 이어서 진행"**
3. 로컬 환경을 준비한다(기준: 아키텍처 §8).
   - Node.js, Docker가 필요하다. BE는 JDK 21로 빌드한다(Gradle toolchain, 없으면 자동 다운로드 설정).
   - `cashnest-backend/.env.example` → `.env`, `cashnest-frontend/.env.example` → `.env.local`로 복사해 값을 채운다. 이 파일들은 git에 없으므로 그 컴퓨터에서 직접 만든다. 커밋하지 않는다. `OPENAI_API_KEY`는 비워 두어도 된다.
   - `cashnest-backend`에서 `docker compose up -d postgres`(127.0.0.1:5433). DB 데이터는 컴퓨터끼리 옮겨지지 않는다. 새 DB면 BE가 기동할 때 V1~V5를 적용하고 테스트 계정을 만든다.
   - `cashnest-frontend`에서 `npx -y npm@11 ci`.
   - 8080·3000·5433이 사용 중인지 먼저 확인한다. 사용 중이면 저장소 설정은 바꾸지 않고 실행 인자로만 바꾼다. 원래 쓰던 macOS PC는 다른 프로젝트 때문에 BE 8081, FE 3001을 쓴다.
4. 로컬 LLM을 쓰려면(선택) Ollama를 설치하고 모델을 받은 뒤 BE를 실행한다.
   ```
   ollama pull qwen3.5:4b
   ./gradlew bootRun --args='--spring.profiles.active=local --cashnest.ai.provider=ollama'
   ```
   확인한 버전은 Ollama 0.40.26이다. 버전이나 모델이 다르면 너무 긴 입력이 오류로 거절되는지 먼저 확인한다(AI 호출 규칙 13).

## 5. 작업 규칙 요약

- AI 메모리는 컴퓨터끼리 옮겨지지 않는다. 아래는 메모리에만 있던 내용까지 포함한다.
- 커밋과 PR에 AI 서명을 넣지 않는다. `develop`·`main` 병합과 push는 사용자 확인 후에 한다.
- 사용자에게 선택을 물을 때는 선택지마다 설명, 장단점, 예시와 추천을 함께 준다.
- 구현은 테스트를 먼저 쓴다. `.env`의 비밀값(`JWT_SECRET` 등)은 읽거나 출력하지 않고 환경변수로만 쓴다.
- 역할 에이전트의 모델은 opus·sonnet 범위에서 쓴다.
- 리뷰를 통과한 뒤 `docs/reports/` 밖의 파일을 바꾸면 다시 리뷰받아야 병합할 수 있다. 통과 기록은 git에 없어 다른 컴퓨터로 옮겨지지 않는다.
