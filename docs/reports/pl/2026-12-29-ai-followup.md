# ai-followup PL 통합 보고

- task: `ai-followup`, design: none, 통합 브랜치 `develop-ai-followup`(시작 HEAD 7b54d12)
- 근거: [인계 문서](../pm/2026-12-28-ai-base-handoff.md) 3.1의 1·2·4번, [ai-base 리뷰 r3](../review/2026-12-28-ai-base-r3.md) P1·P2. 기존 기획을 재사용해 PM은 부르지 않았다.
- 검증한 코드 커밋: `042e713`. 이 보고서 커밋은 `docs/reports/`만 더한다.
- 결과: 전체 빌드 종료 0, 723건 통과(ai-base의 716건 + 새 테스트 7건).

## 1. 바뀐 것

| 작업 | 내용 |
|---|---|
| 프록시 차단 | `OpenAiCompatibleSettings`에 `java.net.Proxy proxy`를 더해 options로 넘긴다. Ollama는 `Proxy.NO_PROXY`, OpenAI는 null(이전처럼 JVM 설정을 따름) |
| 설정 누락 테스트 | `openai`·`ollama` 블록 전체와 각 `temperature`가 없을 때의 기동 실패 4건, 필요한 값만 있으면 기동하는 대조군 1건 |
| JWT 변조 테스트 | 서명의 마지막 문자 대신 첫 문자를 바꾼다. 단언과 운영 코드는 그대로다 |

JWT 테스트가 어떤 토큰에서도 성립하는 이유: base64url 문자 하나는 6비트다. 서명 첫 문자의 6비트는 모두 첫 바이트의 앞부분이 되므로, 다른 문자로 바꾸면 첫 바이트가 반드시 달라진다. 마지막 문자에는 해독할 때 버려지는 비트가 있어 바꿔도 같은 바이트가 될 수 있었다.

## 2. 작업 분리

- PA 하나(`develop-ai-followup-PA1`)에 모두 맡겼다. 범위가 작고 테스트 파일이 가깝다.
- `test-first: test` → PL 확인 → `implement`로 진행했다. 외부 전송 차단은 보안 성격이고, 테스트가 JVM 전역 프록시 설정을 바꾸기 때문이다.

PL 사전 검토(2c2a646, 보완 없음):

| 항목 | 확인 |
|---|---|
| ① 실행 결과와 실패 원인 | 151건 중 1건만 실패. 요청이 가짜 프록시로 갔다는 단언 실패다. 결과 XML에서 직접 확인 |
| ② 테스트 커밋 구성 | 테스트와 최소 골격(record 필드, 생성자 인자 null)뿐 |
| ③ 수용 기준 대응 | 3절의 표 |
| ④ 필수 대상 | 테스트 문서 규칙 2(JDK 가짜 서버, 127.0.0.1의 빈 포트)를 지킴 |
| ⑤ 응답 형식 | API 계약 변경 없음 |
| ⑥ 기대값의 타당성 | 프록시 환경이 실제로 만들어졌는지 OpenAI 대조군이 확인. 시스템 프로퍼티는 `finally`에서 되돌리고, 없던 값은 지운다. 테스트는 병렬로 돌지 않는다 |

## 3. red·green 증거

| 수용 기준 | 테스트 | 수정 전 | 수정 후(042e713) |
|---|---|---|---|
| Ollama 요청이 프록시로 가지 않음 | `OpenAiCompatibleClientTest.ollamaRequestIgnoresTheJvmProxy` | 실패: `[가짜 프록시가 받은 요청] Expecting empty but was: ["http://127.0.0.1:55030/v1/chat/completions"]` | 통과 |
| OpenAI의 기존 동작 유지 | `OpenAiCompatibleClientTest.openAiRequestFollowsTheJvmProxy` | 통과(정상) | 통과 |
| 설정 누락 시 기동 실패 | `AiClientConfigTest.missingSettingFailsStartup` 4건 | 통과(검사가 이미 있음). 검사를 잠시 빼면 4건 모두 `to have failed but context started successfully`로 실패. 원복함 | 통과 |
| JWT 변조 거부 | `JwtTokenProviderTest.tamperedSignatureIsRejected` | 이전 방식 200회 중 6회 실패 | 새 방식 200/200 |
| JWT 변조 401 | `UsersMeApiTest.tamperedSignatureReturnsUnauthorized` | 이전 방식 200회 중 17회 실패 | 새 방식 200/200 |

- 검사 제거와 반복 실행은 PA가 2c2a646을 만들며 한 것이다. PL은 다시 실행하지 않았다. 반복 코드는 커밋하지 않았다.
- 2c2a646 이후 `src/test` diff는 없다.

## 4. 통합 검증 (PL, 메인 작업 폴더, 042e713)

| 명령 | 종료 코드 | 결과 |
|---|---|---|
| `git diff --name-only develop-ai-followup develop-ai-followup-PA1`(병합 전) | 0 | `cashnest-backend/src`의 8개 파일. 보호 경로·FE·의존성·설정 파일 변경 없음 |
| `./gradlew build`(`cashnest-backend`, 10:02~10:16) | 0 | 723건, 실패·오류·생략 0. 결과 XML을 직접 집계 |

API 동작이 바뀌지 않아 로컬 실행 확인은 하지 않았다.

## 5. 확인하지 못한 것

- 실제 Ollama는 이번에 부르지 않았다. 가짜 서버로만 확인했다.
- `-Djava.net.useSystemProxies=true`로 OS 프록시를 쓰는 상황은 실행하지 않았다. `NO_PROXY`를 직접 지정하므로 같은 방식으로 막힐 것으로 본다.
- 실제 OpenAI 호출은 여전히 확인하지 않았다(키 없음).

## 6. 리뷰에서 집중할 부분

- Ollama만 `NO_PROXY`이고 OpenAI는 이전 동작 그대로인지
- 프록시 테스트가 시스템 프로퍼티를 실패할 때도 되돌리는지
- JWT 변조 테스트의 단언이 약해지지 않았는지

## 7. 진행 기록 (2026-12-29, Asia/Seoul)

| 구간 | 시각 | hook 판정 | 결과 |
|---|---|---|---|
| PA1 테스트 | 09:24~09:37 | ⏸ 보류(정상 red) | 2c2a646 |
| PA1 구현 | 09:38~10:01 | ✅ 성공 | d87beee, PA 전체 빌드 723건 통과 |
| 통합 빌드(PL) | 10:02~10:16 | - | 042e713, 723건 통과 |

- 횟수: 구현 수정 0회, 테스트 보완 0회, 보고 복구 0회. PA 재호출 1회는 단계 전환 때문이다.
- PL이 PA를 기다리며 턴을 끝내 PL 단계에 `⚠ 보완 요구`가 한 번 기록됐다. 같은 실행이 이어졌다.
- 정리: PA worktree 2개, `develop-ai-followup-PA1`, `worktree-agent-*` 브랜치 2개를 지웠다. 남은 worktree 없음.
- `docs/reports/cto/proposals/ai-base-doc-sync/`는 CTO가 작성 중인 제안이라 커밋하지 않았다.
