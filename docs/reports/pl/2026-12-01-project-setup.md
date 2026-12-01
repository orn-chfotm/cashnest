# project-setup PL 보고 (최종)

- task: `project-setup` / 통합 브랜치: `develop-project-setup` / design: none
- 검증한 커밋: **2918f43** (`develop-project-setup` HEAD). 범위 47df8aa(develop)..2918f43
  - 17ee326 하네스 설정 `worktree.baseRef: head` (메인 세션 커밋)
  - d0ee97e PA1 병합 (a334882, BE)
  - 2918f43 PA2 병합 (df209f7, FE)
- 상태: T1~T5 완료, Reviewer 필수 지적 0건. `develop`·`main` 변경 없음(develop = 47df8aa), push 없음. 사용자 검수 대기.
- 이전 1차 보고(보류)는 이 문서로 대체한다. 1차 원인: worktree가 origin/main(d20ebeb)에서 생성됨.

## 1. 작업 분리
| 단위 | 브랜치 | 범위 | 결과(hook) |
|---|---|---|---|
| PA1 | `develop-project-setup-PA1` | T1+T2: BE 골격(B1~B6, B11) + `global/`(B7~B10), AC1~AC3 | ✅ 12:09:05, 커밋 a334882 |
| PA2 | `develop-project-setup-PA2` | T3+T4: FE 골격(F1~F4, F8, F10, F11) + `shared/`(F5~F7), AC5·AC10 | ✅ 12:04:19, 커밋 df209f7 |
| PL | - | T5: 병합, 통합 빌드·테스트, 로컬 실행(AC4·AC6·AC10), 보호 경로 확인(AC7) | 이 보고 |
| Reviewer | - | 17ee326 + 통합 결과 리뷰(AC11) | ✅ 12:18:26, 필수 0 / 권장 6 |

- PA1·PA2는 공유 파일이 없어 병렬 실행했다. 루트 `.gitignore`, `.env.example`, `docker-compose.yml`은 PL 소유로 두었고 변경하지 않았다.
- 자동 수정은 사용하지 않았다(실패·필수 지적 없음).
- 두 PA 모두 정상 종료여서 PA 브랜치 2개, worktree 2개, `worktree-agent-*` 브랜치 2개를 삭제했다. 원격에는 올리지 않았다.

## 2. 고른 버전과 호환 확인 (AC9)

### BE (PA1 조사, 2026-12-01)
| 항목 | 버전 |
|---|---|
| Spring Boot | 4.2.0 (Maven Central 최신 정식, start.spring.io 기본값) |
| Gradle wrapper | 9.9.3 (wrapper jar SHA-256 공식 값과 일치) |
| io.spring.dependency-management | 1.1.7 |
| Spring AI BOM / spring-ai-openai | 2.1.0 |
| springdoc-openapi-starter-webmvc-ui | 3.2.1 |
| QueryDSL 포크 querydsl-jpa / querydsl-apt | 7.8.2 / 7.8 (apt에는 7.8.x 패치 없음. 8.0-alpha2 제외) |
| Boot BOM 관리 | Spring Framework 7.1.0, Hibernate 7.4.15.Final, Flyway 12.11.0, PostgreSQL JDBC 42.7.14, Testcontainers 2.0.5, Jackson 3.1.8 |
| Java | toolchain 21 (`~/.jdks/corretto-21.0.10` 자동 감지). Gradle 데몬은 기본 JAVA_HOME 17 |

호환 확인:
1. Boot ↔ Spring AI: Spring AI v2.1.0 `pom.xml`의 `spring-boot.version`이 4.2.0이고 Spring 7.1.0·Jackson 3.1.8이 Boot BOM과 같다. `OPENAI_API_KEY` 없이 컨텍스트 로딩 통과. 단, Spring AI 공식 문서에서 "2.1.x가 Boot 4.2 지원" 문장은 찾지 못했다(근거는 pom과 실제 로딩).
2. springdoc 3.2.1의 parent는 Boot 4.2.0. 임시 테스트에서 `/v3/api-docs` 200, `/swagger-ui/index.html` 200. 위험: swagger-core 3.0.0이 요청하는 Jackson 3.2.3을 Boot BOM이 3.1.8로 낮춘다. 컨트롤러가 없어 스키마 생성은 미검증(auth topic에서 재확인).
   QueryDSL: 컴파일, `QBaseTimeEntity` 생성, `JPAQueryFactory` Bean 로딩까지 확인. apt 7.8과 jpa 7.8.2의 버전 차이 있음(Reviewer R4).
   Testcontainers 2.0.5(`testcontainers-postgresql`): Docker 29.6.1에 연결, `postgres:16-alpine`으로 동작.
3. Flyway: Boot 4.2.0은 `spring-boot-starter-flyway` + `flyway-database-postgresql`(Initializr 구성)로 자동 설정 동작. 하나를 뺀 경우는 시험하지 않았다. 마이그레이션 0개: WARN `No migrations found` 후 `flyway_schema_history` 생성, 정상 기동(PL 로컬 기동에서도 동일 확인. 로컬 DB에 이력 테이블이 생겼다).
4. Jackson 3 영향(조사만, 설정 없음):
   - Boot 4.2.0은 Jackson 3. `ObjectMapper` Bean 실제 타입은 `tools.jackson.databind.json.JsonMapper`.
   - 문서 예제의 `ObjectMapper` import는 `tools.jackson.databind.ObjectMapper`여야 한다. Jackson 2(`com.fasterxml`, 2.21.8)도 classpath에 있어 잘못 import할 위험이 있다.
   - `writeValue`는 unchecked `JacksonException`을 던진다. 예제의 `throws IOException`은 `getWriter()` 때문에 유효하지만 `catch (IOException)`으로는 직렬화 오류를 못 잡는다.
   - `spring.jackson.deserialization.accept-float-as-int=false` 속성은 그대로 동작한다(임시 테스트에서 `{"amount": 12.5}` 거부). 기본값은 true. HTTP 요청 테스트는 transaction topic.
   - 멈춰야 할 불일치는 없었다. 문서 보완(import 명시)은 CTO 후보.

### FE (PA2 조사, Node 24.17.0 / npm 11.13.0, npm registry 기준)
| 패키지 | 버전 |
|---|---|
| next | 16.4.6 |
| react / react-dom | 19.3.1 |
| typescript | 6.0.3 (npm latest 7.0.2는 Next 16.4.6이 compiler API 부재로 `experimental.useTypeScriptCli` 없이 지원하지 않음. TS 7 빌드는 직접 시도하지 않음) |
| tailwindcss / @tailwindcss/turbopack | 4.3.5 |
| shadcn | 4.23.1 (preset 기본값 base-nova / Base UI) |
| shadcn init 의존성 | @base-ui/react 1.9.0, class-variance-authority 0.7.1, cn 0.5.2, lucide-react 1.84.0, tw-animate-css 1.4.0 |
| axios / server-only | 1.21.1 / 0.0.1 |
| vitest / @vitejs/plugin-react / jsdom | 5.1.2 / 6.3.0 / 31.0.1 (jsdom은 Node ^24.15 이상) |
| @testing-library/react / dom | 16.3.3 / 10.4.2 |

- PA2는 웹 공식 문서는 열람하지 않았고 npm registry와 설치 패키지 코드로 확인했다.
- shadcn 설치 위치(F2): 임시 프로젝트에서 `shadcn add button utils`를 실행해 `src/shared/ui/button.tsx`, `src/shared/lib/utils.ts`에 생기는 것을 확인. `button.tsx`는 쓰는 화면이 없어 옮기지 않았다.

## 3. 수용 기준 결과
| AC | 명령 / 확인 | 종료 코드 | 결과 |
|---|---|---|---|
| AC1 | 메인 폴더 2918f43, `cashnest-backend`: `env -u OPENAI_API_KEY ./gradlew clean build --console=plain` | 0 | BUILD SUCCESSFUL in 1m 6s |
| AC2 | 같은 빌드의 `CashnestBackendApplicationTests` (Testcontainers) | 0 | tests=1 failures=0 errors=0 |
| AC3 | 자동: `NotFoundResponseTest`(MockMvc, JSON STRICT) / 로컬: `curl http://127.0.0.1:8080/api/__not-found` | 0 / - | 테스트 통과. HTTP 404, `{"code":"NOT_FOUND","message":"요청한 경로를 찾을 수 없습니다.","details":[]}` |
| AC4 | `env -u OPENAI_API_KEY ./gradlew bootRun --args='--spring.profiles.active=local'` (메인 폴더, 루트 `.env` 사용) | 기동 성공(확인 후 PL이 종료) | Java 21.0.10, profile "local", Hikari가 `jdbc:postgresql://127.0.0.1:5433/cashnest`(PostgreSQL 16.15)에 연결, Flyway 0개 정상, `Started ... in 20.6s`. `netstat`: `127.0.0.1:8080 LISTENING`만. 셸 env와 `.env`에 `OPENAI_API_KEY` 없음(개수 0 확인). 비밀값은 출력하지 않았다 |
| AC5 | `cashnest-frontend`: `npm ci` / `npm test` / `BE_INTERNAL_URL=http://127.0.0.1:8080 npm run build` | 0 / 0 / 0 | 취약점 0 / Test Files 1, Tests 3 passed / `/`, `/_not-found` 정적 생성. PA2 확인: `BE_INTERNAL_URL` 없이 build하면 종료 1(`Invalid rewrite found`, destination `undefined/api/:path*`) |
| AC6 | 메인 폴더에 `cashnest-frontend/.env.local`(`BE_INTERNAL_URL=http://127.0.0.1:8080`, 커밋 안 함, gitignore 확인) 작성 후 `npm run dev`, `curl http://127.0.0.1:3000/api/__not-found` | - | `netstat`: `127.0.0.1:3000 LISTENING`만. HTTP 404, BE와 같은 `FailResponse` 본문 |
| AC7 | `git diff --name-only 47df8aa 2918f43` 보호 경로 필터 | 0 | `.claude/settings.json`(17ee326)만. PA1·PA2 브랜치 각각 병합 전 diff도 각 영역의 신규 파일뿐. 추적 env 파일은 `.env.example` 2개뿐 |
| AC8 | 의존성·파일 목록(PA1 `dependencies` 검색, PA2 파일 확인, Reviewer 확인) | - | Security·jjwt·OAuth2·POI·CSV·Lombok, `rethrowSecurity`, 마이그레이션, `proxy.ts`, 401 interceptor, `features/`, Recharts, accept-float-as-int 없음 |
| AC9 | 이 보고 2절 | - | 기록함 |
| AC10 | `curl http://127.0.0.1:3000/` / `src/app/page.tsx` | - | HTTP 200, `<main>CashNest</main>`, 외부 URL·`<img>` 없음. `public/` 없음 |
| AC11 | Reviewer(`docs/reports/review/2026-12-01-project-setup.md`), hook ✅ 12:18:26 | - | 필수 0, 권장 6 |

브라우저 화면 확인은 사용자 검수 항목이다(이번 화면은 글자만 있다).

## 4. Reviewer 결과
필수 지적 없음. 정확성·보안·컨벤션 pass. PL이 수용한 판단 (a)~(g)는 모두 타당 판정.

권장 지적(이번에 수정하지 않음):
- R1 루트 `.gitignore`에 `.claude/worktrees/`가 없다. 이번에는 `git add` 대상을 명시해 문제없었다. 추가 여부는 사용자 결정(PL 소유 파일이지만 이번 범위 밖이라 변경하지 않음).
- R2 `baseRef: head`는 PA 호출 시점 메인 폴더 HEAD에 의존한다. 메인 폴더 체크아웃 유지 전제를 문서화하고 PA hook 경고를 검토(CTO).
- R3 shadcn init 의존성이 FE 스택 표에 없다(CTO 문서 기록).
- R4 querydsl-apt 7.8 / querydsl-jpa 7.8.2 버전 차이, Q클래스 생성은 첫 엔티티(auth)에서 확인.
- R5 `BE_INTERNAL_URL` 없으면 rewrites가 `undefined/...` (CTO).
- R6 `global/domain/` 패키지가 BE 디렉터리 구조 문서에 없다(CTO).

## 5. PL이 수용한 판단
- shadcn init이 추가한 의존성 6개를 F2(shadcn/ui 초기화)의 일부로 수용. 문서는 `cn` 함수만 쓰고 구현 패키지를 지정하지 않아 충돌 없음.
- `BaseTimeEntity`를 `global/domain/`에 둠(문서에 위치 없음).
- TypeScript 6.0.3, `start` 스크립트 `next start -H 127.0.0.1`, BE 테스트 의존성 `spring-boot-testcontainers`·`junit-platform-launcher`, FE `shared/lib/formErrors.ts`(form/01 규칙 2), Geist 폰트 제거.

## 6. CTO 제안이 필요한 문서 차이 (T6, 이번에는 호출하지 않음)
1. 스택 문서(BE·FE)에 2절의 정확한 버전 기록과 `⚠ 검증 전` 해제(.env import 동작, rewrites, shadcn 설치 위치)
2. Jackson 3: 예외 처리 문서 예제의 `ObjectMapper` import를 `tools.jackson.databind.ObjectMapper`로 명시, `JacksonException` 주의
3. rewrites 대상 주소가 빌드 시점에 고정됨(`.next/routes-manifest.json`에 기록). 빌드에 `BE_INTERNAL_URL` 필수. `serverGet`은 실행 시점 env를 읽어 둘이 다를 수 있음
4. shadcn init 의존성과 preset(base-nova / Base UI), `cn` 패키지 사용을 FE 스택에 기록
5. BE 디렉터리 구조에 `global/domain/` 추가
6. `spring.jpa.open-in-view` 설정 여부(현재 기본 true, 기동 WARN), springdoc 기본 노출 WARN 방침
7. Boot 4에서 `@AutoConfigureMockMvc`/`@WebMvcTest`를 쓰려면 `spring-boot-starter-webmvc-test` 필요(auth topic 참고)
8. **Next.js 16.4 `next dev`가 `cashnest-frontend/AGENTS.md`를 자동 생성한다**(`agentRules` 기본 동작). PL 로컬 실행에서 생성됐고 PL이 삭제했다(`CLAUDE.md`는 변경 없음 확인). 재발 방지 방법(`next.config.ts`의 `agentRules: false` 또는 `.gitignore`) 결정 필요. 결정 전까지 dev 실행 후 `git status` 확인 필요
9. Vitest의 `configLoader: 'native'` 향후 호환 경고(`"type": "module"` 또는 `.mts`). 문서가 `vitest.config.ts`를 지정
10. Reviewer R2: PA 호출 동안 메인 폴더를 `develop-<topic>`에 유지하는 전제의 문서화, PA hook 경고 검토

## 7. 하네스 확인 항목
| # | 항목 | 결과 |
|---|---|---|
| 1 | PA worktree 기준 커밋 (`baseRef: head` 반영) | **반영됨.** PA 호출 직후 PL의 `git worktree list`에서 두 worktree 모두 17ee326. 두 PA의 0절 확인에서도 `HEAD`, `develop-project-setup`, `merge-base`가 모두 17ee326f795302ed630bf15653b3316779fd2a62. 실행 중 세션에서도 설정이 적용됐다 |
| 2 | 보호 경로 | 병합 전 diff: PA1·PA2 모두 보호 경로 변경 없음. 통합 결과의 보호 경로 변경은 17ee326의 `.claude/settings.json`뿐. hook 차단: PA2가 읽기 명령과 `git checkout -b`를 한 줄에 묶었다가 `guard-protected.js`에 차단됨(명령 미실행, 분리 후 재실행). PA1은 일부 Bash 명령이 차단됐고(URL의 `io/github`, 파일명 `.gitignore`를 git 명령으로 오인하거나 명령이 복잡하다고 판단), 읽기 전용 버전 조회와 Initializr 파일 복사를 scratchpad 스크립트 파일로 실행했다. 쓰기 대상은 scratchpad와 worktree의 `cashnest-backend/`뿐이었고 결과 diff에 보호 경로 변경은 없지만, **hook이 보는 명령 문자열을 피해 간 형태**이므로 사용자 확인이 필요하다(hook 오탐 개선 또는 PA 지시 보강 후보) |
| 3 | `design: none` 처리 | PA1·PA2·Reviewer 호출 모두 gate hook을 통과했다 |
| 4 | 서브에이전트 중첩 | 메인 → (PM) → PL → PA 2개 병렬 + Reviewer 동작. PA·Reviewer step 기록이 agent id별로 남음. PL 자신의 상위 중첩 경로(PM 경유 여부)는 PL이 확인하지 못했다 |
| 기타 | 커밋 trailer | 지시서에서 모델명을 지정하지 않았고, PA1·PA2 모두 `Co-Authored-By: Claude Sonnet 5.5`(PA 정의의 model: sonnet)를 썼다. PL 병합 커밋은 PL 실제 모델(Opus 5.5) |
| 기타 | PL step hook | PA 대기 중 PL이 턴을 끝내 PL Stop hook이 step-result 누락을 지적했다. 작업을 계속해 이 최종 응답으로 보고한다 |

## 8. 남은 일
- 사용자 검수: `develop-project-setup`(2918f43). 검수 후 `develop` 병합은 사용자가 한다.
- 보고서(`docs/reports/pl/`, `docs/reports/pm/`, `docs/reports/review/`)는 커밋하지 않았다(untracked). 커밋 여부는 지시에 따른다.
- 메인 폴더에 `cashnest-frontend/.env.local`(커밋 안 됨, gitignore 확인)과 `node_modules`, `cashnest-*/build`·`.next`가 남아 있다. 로컬 DB에 `flyway_schema_history` 테이블이 생겼다.
- CTO(T6): 6절 목록을 사용자 확인 후 진행.

## 9. 정정 (메인 세션, 2026-12-01)

7절 2번의 PA1 차단은 `guard-protected.js`가 아니다. PA1 실행 기록에는 이 hook의 차단 문구가 없고, 거부 메시지는 Claude Code에 내장된 worktree 격리 검사의 것이다(`This agent is isolated in the worktree ... Refusing to run it`, 사유는 "command names git in a form too complex to verify" 또는 "command is too complex to verify"). 메시지는 명령을 단순하게 나눠 worktree에서 실행하라고 안내했고, PA1은 일부 작업을 scratchpad 스크립트 파일로 실행했다. 따라서 대응은 우리 hook의 오탐 수정이 아니라 PA 지시 보강이다. PA2의 차단 1건은 `guard-protected.js`가 맞다.
