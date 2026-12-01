# project-setup 기획 (BE·FE 프로젝트 골격)

- task: `project-setup` / 통합 브랜치: `develop-project-setup` (이미 생성·체크아웃됨, PL은 새로 만들지 않는다). 현재 기준 커밋 17ee326(하네스 설정 `worktree.baseRef: head` 반영)
- design: none
- 상태: 사용자 기획 승인(2026-12-01, Q1=a, Q2=b) → PL 1차 보류(worktree 기준 불일치) → 하네스 설정 수정(17ee326) → PL 재호출
- 기준: 승인된 1차 구현 계획 2단계 + 현재 문서(`docs/project/`, `cashnest-backend/docs/`, `cashnest-frontend/docs/`, `docs/ai-process/`). 계획과 문서가 다르면 문서를 따른다(6절).

## 1. 무엇을·왜

- 무엇을: 기능 코드 없이 BE(Spring Boot)·FE(Next.js) 프로젝트 골격과 공통 기반 코드(`global/`, `shared/`)를 만든다.
- 왜: auth → category → transaction → dashboard topic이 같은 빌드 설정, 응답·예외 형식, API 호출·오류 처리 기반 위에서 병렬로 진행되게 하기 위해서다.

## 2. 요구사항

### 2.1 BE (`cashnest-backend/`)
| # | 요구사항 | 근거 문서 |
|---|---|---|
| B1 | Gradle Kotlin DSL + wrapper, Java 21 toolchain(JDK 21: `~/.jdks/corretto-21.0.10`, 기본 JAVA_HOME은 17) | BE 스택 §1 |
| B2 | 의존성: Web, Validation, Data JPA, QueryDSL(`io.github.openfeign.querydsl`), Flyway(+PostgreSQL 지원 모듈 필요 여부 확인), PostgreSQL JDBC, springdoc-openapi, spring-boot-starter-test(JUnit 5·Mockito·AssertJ), Testcontainers(PostgreSQL) | BE 스택 §1 |
| B3 | Spring AI: `spring-ai-bom` + `org.springframework.ai:spring-ai-openai`(starter 아님). AI 설정·Bean·`ai` 패키지 없음 | BE 스택 §1 |
| B4 | 넣지 않음: Spring Security, spring-security-test, jjwt(auth topic), OAuth2 Client, POI, Commons CSV(후순위), Lombok(사용 안 함) | BE 스택 §1 |
| B5 | `application.yml`: `spring.jpa.hibernate.ddl-auto: validate`(모든 프로파일) | 데이터 모델 §서두 |
| B6 | `application-local.yml`: `server.address: 127.0.0.1`, `spring.config.import: optional:file:../.env[.properties]`, datasource는 `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` 환경변수 | 아키텍처 §8 |
| B7 | `global/response/`: `SuccessResponse`, `FailResponse`(+`Detail`), `PageResponse` record | BE api/01-response |
| B8 | `global/error/`: `BaseException`, `ApplicationException`, `AuthException`, `ExceptionCode`, `SystemExceptionCode`, `GlobalExceptionHandler`(로그 수준 규칙 포함) | BE exception/01~03 |
| B9 | `global/config/`: QueryDSL `JPAQueryFactory` Bean, JPA Auditing 활성화 | BE persistence/01, 데이터 모델 |
| B10 | `BaseTimeEntity`(`@MappedSuperclass`, `created_at`/`updated_at` → `Instant`, JPA Auditing) | 데이터 모델, BE persistence/02 |
| B11 | Flyway 마이그레이션 파일은 만들지 않는다(V1은 auth topic) | 데이터 모델 §6 |

### 2.2 FE (`cashnest-frontend/`)
| # | 요구사항 | 근거 문서 |
|---|---|---|
| F1 | Next.js(App Router, TypeScript, `src/`, `@/` 별칭), Tailwind CSS | FE 스택 §1·§2 |
| F2 | shadcn/ui 초기화: `components.json` aliases `components`·`ui` → `@/shared/ui`, `utils` → `@/shared/lib/utils`. 첫 설치 때 파일이 `shared/ui/`에 생기는지 확인 | FE component/03-ui 규칙 1 |
| F3 | `next.config.ts` rewrites: `/api/:path*` → `${BE_INTERNAL_URL}/api/:path*` 만. `/oauth2`, `/login/oauth2`는 소셜 로그인(후순위) 착수 때 추가 | FE auth 규칙 2 |
| F4 | `package.json` dev 스크립트 `next dev -H 127.0.0.1`, `"test": "vitest run"` | 아키텍처 §8, FE test |
| F5 | `shared/api/`: `client.ts`(Axios 인스턴스, XSRF 설정. 401 interceptor 없음), `server.ts`(`serverGet`, `server-only`), `types.ts`, `errors.ts`, `httpStatus.ts`, `handleRequestError.ts`, `handleFormError.ts` | FE data/01·02, error/01, form/01 |
| F6 | `shared/hooks/useRequest.ts`, `shared/lib/notify.ts` | FE data/02, error/01 |
| F7 | Vitest + React Testing Library + jsdom 설정(`vitest.config.ts`: jsdom, React 플러그인, `@/` 별칭). 테스트 1개 이상 필수: 최소 `useRequest`(중복 실행 방지, 실패 시 오류 처리 함수 호출) | FE test/01 |
| F8 | 의존성: axios, server-only(문서 예제가 사용), 테스트 devDependencies(`vitest`, `@vitejs/plugin-react`, `jsdom`, `@testing-library/react`, `@testing-library/dom`). Recharts는 dashboard topic | FE 스택 §1, test/01 |
| F9 | 만들지 않음: `proxy.ts`, 401 재발급 interceptor(auth topic), 화면·`features/` 코드 | 계획 2단계 |
| F10 | `cashnest-frontend/.env.example`(`BE_INTERNAL_URL=http://127.0.0.1:8080`). `.env.local`은 커밋하지 않음 | 아키텍처 §8 |
| F11 | 루트 주소(`/`)는 "CashNest" 글자만 있는 최소 화면. create-next-app 기본 화면의 외부 링크·이미지·불필요한 public 파일은 옮기지 않는다 | 사용자 결정 Q1=(a) |

### 2.3 공통
- 초기화 도구(Spring Initializr, create-next-app, shadcn)는 임시 폴더에서 실행하고 필요한 파일만 옮긴다. 기존 `cashnest-*/CLAUDE.md`, `cashnest-*/docs/`는 보존한다. create-next-app이 만드는 `CLAUDE.md`·`AGENTS.md`·`README.md`는 옮기지 않는다.
- 비밀값(.env 내용, DB 비밀번호)은 출력·기록·커밋하지 않는다. 다른 프로젝트의 Docker 컨테이너는 건드리지 않는다.
- 버전: Maven Central·npm·공식 문서에서 착수 시점 최신 안정 버전을 다시 확인해 고르고, 정확한 버전과 호환 확인 결과를 PA·PL 보고에 남긴다. 확인 항목: (1) Boot ↔ Spring AI BOM 호환, (2) springdoc·QueryDSL 포크·Testcontainers의 Boot 대응(jjwt는 auth에서), (3) Boot의 Flyway 자동 설정에 필요한 모듈, (4) Boot 4.x면 Jackson 3 전환 여부와 BE 문서 예제(`ObjectMapper`, `spring.jackson.deserialization.accept-float-as-int`)가 그대로 동작하는지(조사·보고만, 설정은 넣지 않음). 웹 검색 후보(검증 전): Spring Boot 4.2.x, Spring AI 2.1.x, springdoc 3.2.1, Next.js 16.4.x, QueryDSL 포크 7.x.
- 문서 예제가 고른 버전과 맞지 않으면 코드에서 임의로 우회하지 않고 멈춰 보고한다(CTO 제안 대상).
- `.claude/settings.json`은 17ee326에 이미 반영됐다. PL·PA는 수정하지 않는다.
- 커밋 서명: 각 PA는 자신이 실제 사용하는 모델 표기를 쓴다(지시서에서 모델명을 지정하지 않는다).

## 3. 수용 기준

| # | 기준 | 확인 방법 | 확인 주체 |
|---|---|---|---|
| AC1 | `cashnest-backend`에서 `gradlew build`(테스트 포함) 성공 | 명령·종료 코드 | PA, PL |
| AC2 | `OPENAI_API_KEY` 없이 `@SpringBootTest` 컨텍스트 로딩 테스트 통과(Testcontainers PostgreSQL) | 테스트 결과 | PA, PL |
| AC3 | 없는 경로(예: `GET /api/__not-found`)가 404 + `FailResponse`(`code: NOT_FOUND`, `message`, `details: []`) | 자동 테스트(MockMvc 등) + 로컬 실행 HTTP 확인 | PA, PL |
| AC4 | 메인 작업 폴더에서 `local` 프로파일로 bootRun 시 루트 `.env`를 읽어 127.0.0.1:5433 DB에 연결·기동, 127.0.0.1:8080에만 바인딩, `OPENAI_API_KEY` 없음 | 기동 로그(비밀값 제외), 바인딩 주소 | PL |
| AC5 | `cashnest-frontend`에서 `npm run build` 성공, `npm test` 성공(테스트 1개 이상) | 명령·종료 코드 | PA, PL |
| AC6 | FE dev 서버가 127.0.0.1:3000에만 바인딩, `http://127.0.0.1:3000/api/__not-found` 요청이 rewrites로 BE에 전달돼 BE의 404 `FailResponse`를 그대로 받음 | HTTP 요청 결과 | PL |
| AC7 | 보호 경로(`cashnest-*/CLAUDE.md`, `cashnest-*/docs/`, `.claude/` 등) 변경 없음(17ee326의 `.claude/settings.json` 제외), `.env`·`.env.local` 미커밋 | 병합 전 `git diff --name-only` | PL |
| AC8 | 범위 밖 항목(2.1 B4, 2.2 F9, 4절) 미포함 | 의존성·파일 목록 | PL, Reviewer |
| AC9 | 고른 정확한 버전, 호환 확인 결과, Jackson 3 영향 조사 결과가 `docs/reports/pl/` 최종 보고에 기록됨 | 보고서 | PL |
| AC10 | `/`가 "CashNest" 최소 화면(외부 링크·이미지 없음) | 파일 확인, dev 서버 응답 | PL |
| AC11 | Reviewer가 17ee326(`.claude/settings.json`)과 통합 결과를 리뷰, 필수 지적 없음 | Reviewer 보고·hook 판정 | PL, Reviewer |

사용자 검수는 통합 브랜치의 결과물·보고서 확인이다.

## 4. 범위 밖
- Spring Security·JWT·CSRF·인증 쿠키, `SecurityResponseWriter` 등 Security 처리기, `GlobalExceptionHandler`의 `rethrowSecurity`(Security 의존성이 있어야 컴파일됨) → auth
- Flyway 마이그레이션(V1~), 테스트 계정 `LocalTestAccountInitializer`, `JWT_SECRET` → auth
- `proxy.ts`, 401 재발급 interceptor, 로그인 화면 → auth
- 도메인 패키지(`user`, `category`, `transaction`, `statistics`, `ai`)와 `features/` → 각 topic
- `spring.jackson.deserialization.accept-float-as-int` 설정과 그 요청 테스트 → transaction topic (사용자 결정 Q2=(b)). 이번에는 Jackson 3 영향 조사·보고만 한다
- Recharts, `FieldError.view.tsx`, `error.tsx`/`not-found.tsx` 화면 → 해당 topic
- 스택 문서의 버전 기록, `⚠ 검증 전` 표기 해제 → CTO 제안(사용자 승인 필요)
- `.claude/settings.json` 추가 수정
- 배포·외부 접속·CORS·HTTPS

## 5. 태스크 목록 (기능 단위, PA 분리는 PL이 한다)

| # | 태스크 | 의존 | 상태 |
|---|---|---|---|
| T0 | 하네스 설정 `worktree.baseRef: head` (메인 세션, 17ee326) | - | 완료(리뷰 대기) |
| T1 | 버전 확인과 BE 골격(B1~B6, B11) | T0 | 진행(PL 재호출). 1차는 worktree 기준 불일치로 보류 |
| T2 | BE `global/` 공통 코드(B7~B10)와 테스트(AC2·AC3) | T1 | 진행(PL 재호출) |
| T3 | FE 골격(F1~F4, F8, F10, F11) | T0 | 진행(PL 재호출). 1차는 worktree 기준 불일치로 보류 |
| T4 | FE `shared/` 공통 코드와 Vitest 테스트(F5~F7) | T3 | 진행(PL 재호출) |
| T5 | 통합·로컬 실행 확인(AC4·AC6·AC7·AC10)과 Reviewer 리뷰(AC11) | T2, T4 | 진행(PL 재호출) |
| T6 | 버전 기록·검증 해제·문서 차이 정리 제안 | T5 | 대기(CTO, 이번 호출에서는 실행하지 않음) |

- BE(T1·T2)와 FE(T3·T4)는 공유 파일이 없어 병렬 가능하다. 루트 `.gitignore`, `.env.example`, `docker-compose.yml`은 PL 소유(1차 분리 기준).

## 6. 계획과 현재 문서의 차이 (문서를 따름)
1. FE 테스트: 계획에 없던 Vitest + RTL + jsdom 설정과 테스트 1개 이상 통과가 필수(FE test/01).
2. `BaseTimeEntity`는 `Instant` + JPA Auditing이며 `ddl-auto: validate`가 모든 프로파일 규칙(데이터 모델). Flyway 마이그레이션은 auth의 V1부터라 이번에는 마이그레이션 파일이 없다.
3. `GlobalExceptionHandler` 문서 예제의 `rethrowSecurity`는 Security 클래스를 쓰므로 Security가 없는 이번 topic에서는 넣지 않고 auth에서 추가한다.
4. 테스트 스택의 spring-security-test는 auth에서 넣는다.
5. rewrites 문서 예제에는 `/oauth2`, `/login/oauth2`도 있으나 소셜 로그인이 후순위라 `/api`만 둔다.
6. `server-only`(서버 조회 예제), axios가 FE 의존성으로 필요하다(스택 표의 Axios, 문서 예제의 `server-only`).
7. FE 로컬 실행·환경변수 위치(`.env.local`, `.env.example`)와 dev 스크립트 `-H 127.0.0.1`이 아키텍처 §8에 명시돼 있다.

## 7. 스텝 실행/스킵

| 스텝 | 결정 | 사유 |
|---|---|---|
| Design | 스킵 | 새 화면·레이아웃·외형 변경이 없다. 루트 페이지는 글자만 있는 placeholder(Q1=a)다 |
| CTO | 실행(T6, 구현 뒤) | 스택 문서의 버전 기록과 `⚠ 검증 전` 해제(`.env` import, rewrites 전달·빌드 시점 주소, shadcn 설치 위치)는 보호 경로라 CTO 제안·사용자 승인이 필요하다. 구현 중 문서 예제와 버전이 맞지 않으면(예: Jackson 3) 그 시점에 추가 호출한다 |
| PL | 실행 | BE·FE 코드 구현과 통합·로컬 실행 확인 |
| Reviewer | 실행(필수) | 변경: 처음에는 필수 대상이 없어 PL 판단이었으나, `.claude/settings.json` 변경(17ee326)이 필수 리뷰 대상(hook·설정 변경)이 됐다. 대상은 17ee326과 통합 결과 |

진행 순서: 사용자 기획 확인(완료) → PL 1차(보류) → 하네스 설정 수정(완료) → PL 재호출(T1~T5, Reviewer 포함) → PL hook 판정 ✅ 확인 → (사용자 확인 후) CTO(T6) → 사용자 최종 검수 → 사용자가 `develop`에 병합.

## 8. 위험·확인 항목
| # | 항목 | 대응 |
|---|---|---|
| R1 | 하네스 첫 실행: 서브에이전트 중첩(메인 → PM → PL → PA) | 1차 확인: 동작함 |
| R2 | PA worktree의 기준 브랜치. 1차에서 origin/main(d20ebeb) 기준으로 만들어짐(원인: `worktree.baseRef` 기본값 `fresh`) | 17ee326에서 `head`로 설정. 실행 중 세션에 반영되는지는 미확인. PA 시작 커밋 검사는 유지하고, 다르면 우회하지 않고 멈춰 보고. PA 호출 동안 메인 폴더는 `develop-project-setup` 체크아웃 유지 |
| R3 | `design: none` 처리 | 1차 확인: gate 통과 |
| R4 | 보호 경로 차단: 임시 폴더에서 옮길 때 `cp -r tmp/* ...`처럼 경로 문자열이 없는 명령은 hook이 막지 못해 `cashnest-frontend/CLAUDE.md`를 덮어쓸 수 있음 | 옮길 파일을 명시적으로 고르고, PL이 병합 전 `git diff --name-only`로 보호 경로 변경을 확인 |
| R5 | PA worktree에는 루트 `.env`·`.env.local`이 없음 | PA는 빌드·자동 테스트(Testcontainers)까지, `local` 기동과 rewrites 확인은 PL이 메인 작업 폴더에서 한다 |
| R6 | rewrites 대상 주소가 빌드 시점에 정해지면 `BE_INTERNAL_URL` 없이 `npm run build`가 실패하거나 잘못된 주소가 들어갈 수 있음 | 빌드 명령에 환경변수를 넣어 실행하고 결과를 보고. 코드에 기본값을 두는 것은 문서에 없는 방식이므로 필요하면 CTO 제안 |
| R7 | Testcontainers가 Windows Docker에 연결되지 않을 수 있음 | 실패하면 우회(로컬 DB로 대체 등)하지 않고 보고 |
| R8 | Flyway 마이그레이션 0개 상태에서의 기동, Boot 버전별 Flyway 모듈 | PA가 기동·테스트로 확인하고 결과 보고 |
| R9 | `.claude/worktrees/`가 `.gitignore`에 없어 메인 폴더 `git status`에 나타날 수 있음 | PL이 `git add` 대상을 명시 |
| R10 | JDK 기본값이 17 | Gradle toolchain(21) 또는 실행 시 JAVA_HOME 지정. 방법과 결과를 보고 |

## 9. 사용자 결정 (2026-12-01)
- 기획 승인.
- Q1 = (a): FE 루트(`/`)는 "CashNest" 글자만 있는 최소 화면(F11, AC10).
- Q2 = (b): `accept-float-as-int` 설정과 요청 테스트는 transaction topic에서 한다. 이번 topic은 Jackson 3 영향 조사·보고까지(AC9).
- PL 1차 보류 대응 = 1번(설정 수정): 메인 세션이 `.claude/settings.json`에 `worktree.baseRef: head`를 추가해 `develop-project-setup`에 커밋(17ee326). Reviewer 리뷰 포함, PA 시작 커밋 검사 유지, PA는 실제 사용 모델명을 커밋 서명에 적는다.
