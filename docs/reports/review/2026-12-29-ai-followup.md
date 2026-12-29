# ai-followup 리뷰: Ollama 프록시 차단, 테스트 보완, 문서 정리

- task: `ai-followup`, design 없음
- 대상: `develop-ai-followup` adec675f3b20c33de9e999fa7f203d17c14b0951 (기준 develop 7b54d12)
- 시작·종료 시 브랜치 커밋이 같고 `git status --porcelain`에 변경이 없음을 확인했다.
- 결과: **필수 0건, 권장 1건. 통과.**

## 1. 권장 (병합을 막지 않음)

| # | 위치 | 내용 | 수정점 | 담당 |
|---|---|---|---|---|
| R1 | `cashnest-backend/docs/ai/01-ai-call.md:23`, 같은 내용의 주석 `OllamaClientConfig.java:36` | "JVM 프록시 설정이 있어도 요청이 이 컴퓨터 밖으로 나가지 않게 한다"는 SOCKS의 특수한 설정에서는 맞지 않는다(2절) | 문장을 "HTTP 프록시 설정"으로 좁히고 남는 조건을 적는다. 코드로도 막으려면 `ollama`일 때 `socksProxyHost`가 있고 `socksNonProxyHosts`가 빈 값이면 기동을 멈추는 방법이 있다 | 문서는 CTO 제안, 코드는 PA |

권장으로 둔 이유: 사용자가 JVM 옵션 두 개를 직접 줘야 생긴다. 기본값은 `localhost`, `127.*`, `[::1]`을 제외한다. 저장소의 실행 방법에는 이 옵션이 없다. 이번 변경으로 새로 생긴 문제도 아니다.

## 2. SOCKS에서 남는 경로

1. OkHttp 4.12.0 `RealConnection.kt:287`은 프록시가 `DIRECT`이면 `socketFactory.createSocket()`으로 소켓을 만든다. `Socket(Proxy.NO_PROXY)`가 아니다.
2. 인자 없는 `Socket`은 `SocksSocketImpl`을 쓴다. 연결할 때 `ProxySelector.getDefault()`에 `socket://주소`를 다시 묻는다.
3. `DefaultProxySelector`는 `socksProxyHost`가 있고 `socksNonProxyHosts`가 **빈 값**이면 로컬 주소도 SOCKS 프록시로 보낸다.

- 확인 방법: OkHttp 소스와 JDK 17 소스를 읽었다. JDK 25에도 같은 구조가 있다. 프로젝트가 쓰는 JDK 21의 소스는 이 PC에서 찾지 못했다.
- **실행으로 재현하지 못했다.** 재현 명령(jshell)을 읽기 전용 hook이 막아 우회하지 않았다.
- PL 보고 5절은 `-Djava.net.useSystemProxies=true`도 "같은 방식으로 막힐 것"으로 봤다. OS에 SOCKS 프록시가 있으면 2번 경로로 OS 설정을 다시 묻기 때문에 그렇게 단정할 수 없다. 확인하지 않은 항목으로 남긴다.
- Spring AI의 HTTP client builder에는 일반 `socketFactory`를 넣는 메서드가 없어 `Proxy`처럼 값 하나로 막기는 어렵다.

## 3. 집중 항목 결과

### 3.1 프록시 차단과 기존 동작
- 전달 경로를 소스로 확인했다: options `proxy` → `OpenAiChatModel.Builder.build()` → `OpenAiSetup` → `SpringAiOpenAiHttpClient.Builder.build()`의 `OkHttpClient.Builder.proxy(...)`. 동기·비동기 client 모두 같다.
- `NO_PROXY`면 OkHttp는 `ProxySelector`를 묻지 않으므로 HTTP 프록시로 가지 않는다(http·https 모두).
- OpenAI는 null을 넘긴다. builder 기본값도 null이라 이전과 같다. 대조군 테스트도 통과했다.
- `sendOnce`는 그대로 등록된다. 프록시 값은 interceptor와 별개이고 재전송 테스트가 두 방식 모두 통과했다.

### 3.2 프록시 테스트
- 수정 전 코드에서 실패할 수 있다. 2c2a646의 골격은 Ollama에도 null을 넘기고 options에 연결하지 않았으므로 OpenAI 대조군과 같은 경로를 탄다. PL 보고의 실패 메시지와 맞는다.
- `http.nonProxyHosts`를 빈 값으로 두어야 127.0.0.1도 프록시로 간다. JDK 소스와 맞고 대조군이 실제로 확인한다.
- 시스템 프로퍼티는 `finally`에서 되돌리고 없던 값은 지운다. 이전 값을 `try` 전에 저장하므로 설정 도중 실패해도 복원된다. 가짜 프록시도 `finally`에서 닫는다.
- 병렬 테스트 설정이 없고, 바꾸는 값은 HTTP 프록시용이라 DB 연결에는 영향이 없다.

### 3.3 설정 누락 테스트
- `application.yml`을 읽지 않아 기본값이 채워지지 않는다. 대조군이 전체 값으로 기동하고, 누락 4건은 빠진 항목의 고유한 메시지를 단언한다. 다른 이유의 실패로는 통과하지 못한다.

### 3.4 JWT 변조 테스트
- 단언은 그대로다(`isEmpty`, 401). 바꾸기 전 토큰이 유효한지도 먼저 확인한다.
- 서명 첫 문자의 6비트는 첫 바이트의 상위 6비트다. 다른 문자로 바꾸면 서명 바이트가 반드시 달라지므로 항상 성립한다.

### 3.5 문서
- 승인된 제안의 10곳과 2곳이 그대로 반영됐고 그 밖의 변경은 없다. 두 제안 모두 `approved` 기록이 있다.
- Ollama 확인 내용은 ai-base PL 보고 9.1과 맞는다. 실제 OpenAI 호출의 `⚠ 검증 전`은 유지됐고, 라이브러리 기본 동작은 실행하지 않았다고 적혀 있다.
- 맞지 않는 것은 R1의 문장뿐이다.

### 3.6 커밋과 비밀값
- 커밋 6개에 AI 서명이 없다. diff에 비밀값이 없다. 테스트 키는 기존의 가짜 값이다. `.env`는 읽지 않았다.

## 4. 검증 증거

- 빌드와 테스트는 다시 실행하지 않았다. 042e713 이후 변경은 문서와 보고서뿐이라 PL의 증거를 재사용했다.
- 결과 XML을 직접 집계했다: 723건, 실패·오류·생략 0. `OpenAiCompatibleClientTest` 71, `AiClientConfigTest` 48, `JwtTokenProviderTest` 13, `UsersMeApiTest` 10. 실행 시각은 042e713 커밋 뒤다.
- 수정 전 실패(red)와 JWT 200회 반복은 PL 보고를 근거로 했고 직접 실행하지 않았다.
