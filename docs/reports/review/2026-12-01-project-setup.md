# project-setup 통합 리뷰

- task: `project-setup` / design: none
- 대상: `develop-project-setup` HEAD 2918f43, 범위 `git diff 47df8aa..2918f43` (50개 파일)
  - 17ee326 `.claude/settings.json` `worktree.baseRef: head`
  - d0ee97e (PA1 병합, a334882) BE 골격 + `global/`
  - 2918f43 (PA2 병합, df209f7) FE 골격 + `shared/`
- 기준: PM 기획(`docs/reports/pm/2026-12-01-project-setup.md`), `docs/project/02-architecture.md`, `docs/project/04-data-model.md`, `docs/ai-process/`, `cashnest-backend/docs/`, `cashnest-frontend/docs/`
- 결론: **필수 지적 0건, 권장 지적 6건.** 정확성·보안·컨벤션 모두 통과.
- 빌드·테스트: 재실행하지 않았다(파일을 쓰는 명령이 되므로). PL 실행 결과(BE `./gradlew clean build` 종료 0, 테스트 2개 통과 / FE `npm test` 종료 0, 3개 통과)를 근거로 삼았다. `npm run build`(AC5)와 로컬 실행(AC4·AC6·AC10)은 이 리뷰에서 확인하지 않았으므로 PL 최종 보고로 확인한다.

## 1. 하네스 설정 (17ee326)

- JSON 형식: 정상. `worktree` 키는 최상위에 있고 기존 `hooks`(PreToolUse·SubagentStart·SubagentStop) 구조와 겹치지 않는다. hook 스크립트(`guard-protected.js`, `gate-design.js`, `steps/*.js`)에는 worktree 기준 커밋을 다루는 코드가 없어 충돌하지 않는다.
- 효과: `git worktree list`에서 PA1(a334882)·PA2(df209f7) worktree가 있고, 두 커밋 모두 17ee326을 부모로 한다(PL 확인과 일치). 1차 실행의 origin/main(d20ebeb) 기준 문제가 해결됐다.
- 부작용(권장 R2): `head`는 **PA를 띄우는 시점의 메인 폴더 HEAD**를 기준으로 삼는다. 메인 폴더가 다른 브랜치(`develop`, 다른 topic 브랜치 등)에 체크아웃돼 있으면 PA가 잘못된 기준에서 조용히 시작한다. 지금은 PA 지시서의 시작 커밋 검사(사람이 쓰는 절차)에만 의존하며 hook이 강제하지 않는다. 또 이 설정은 PA뿐 아니라 이 프로젝트의 모든 worktree 생성에 적용된다.
- 관련(권장 R1): `.claude/worktrees/`가 루트 `.gitignore`에 없어 `git status`에 `?? .claude/worktrees/`로 보인다(기획 R9). `git add -A`/`git add .`를 쓰면 worktree가 embedded repo로 커밋될 수 있다.

## 2. 범위 밖 미포함 (AC8)

| 항목 | 결과 |
|---|---|
| Spring Security, spring-security-test, jjwt, OAuth2 Client, POI, Commons CSV, Lombok | 없음 (`build.gradle.kts` 확인) |
| `rethrowSecurity` | 없음. 나머지 `GlobalExceptionHandler`는 문서 예제와 동일 |
| Flyway 마이그레이션 | 없음 (`src/main/resources`에 yml 2개만 추적됨) |
| Spring AI | `spring-ai-bom` + `spring-ai-openai`(starter 아님)만. 설정·Bean·`ai` 패키지 없음 |
| `accept-float-as-int` | 없음 |
| `proxy.ts`, 401 interceptor, `features/`, Recharts | 없음. `src/`는 `app/`, `shared/{api,hooks,lib}`만 |
| create-next-app 부산물(`public/`, README, AGENTS.md, CLAUDE.md 덮어쓰기) | 없음 |
| 보호 경로 변경 | `.claude/settings.json`(17ee326)만. `cashnest-*/CLAUDE.md`, `cashnest-*/docs/`, `docs/project/` 변경 없음 |

## 3. 보안

- 비밀값: 추적 파일 중 env 계열은 `.env.example`(루트, 기존)과 `cashnest-frontend/.env.example`(`BE_INTERNAL_URL=http://127.0.0.1:8080`)뿐이다. 비밀번호·키 문자열 없음. 루트 `.gitignore`의 `.env`, `.env.*`와 FE `.gitignore`의 `.env*`/`!.env.example`이 `.env.local`을 막는다.
- `application-local.yml`: `server.address: 127.0.0.1`, `spring.config.import: optional:file:../.env[.properties]`, datasource는 `${DB_URL}`/`${DB_USERNAME}`/`${DB_PASSWORD}` — 기획 B6·아키텍처 §8과 동일.
- FE: `dev`·`start` 모두 `-H 127.0.0.1`. rewrites는 `/api/:path*`만. Axios는 상대 경로·XSRF 설정만, baseURL·토큰 헤더 없음. `BE_INTERNAL_URL`은 `server.ts`(`server-only`)와 `next.config.ts`에서만 읽는다.
- 오류 응답: 500은 고정 message(`INTERNAL_ERROR`), 바인딩 실패 reason은 고정 문구로 Java 타입명 노출을 막는다(문서와 동일).

## 4. 정확성·문서 일치

### BE
- `SuccessResponse`, `FailResponse`(+`Detail`), `PageResponse`: `api/01-response.md` 예제와 동일.
- `BaseException`/`ApplicationException`/`AuthException`/`ExceptionCode`/`SystemExceptionCode`: `exception/01·02` 예제와 동일(코드·문구 포함).
- `GlobalExceptionHandler`: `exception/03` 예제에서 `rethrowSecurity`만 제외(기획 6절 3). 로그 수준 규칙(5xx ERROR+stack trace, 404 INFO, 그 외 4xx WARN) 동일.
- AC3: `NotFoundResponseTest`가 `GET /api/__not-found` → 404, JSON STRICT `{"code":"NOT_FOUND","message":"요청한 경로를 찾을 수 없습니다.","details":[]}`를 확인한다. 경로 없음 예외가 `handleExceptionInternal`로 가서 `NOT_FOUND`가 되는 흐름과 맞다.
- `BaseTimeEntity`: `@MappedSuperclass` + `AuditingEntityListener`, `created_at`/`updated_at` `Instant`, `nullable=false`, `created_at updatable=false` — 데이터 모델 서두(`TIMESTAMPTZ NOT NULL` ↔ `Instant`, JPA Auditing)와 일치. `@LastModifiedDate`는 생성 시에도 채워지므로 NOT NULL과 충돌하지 않는다.
- `application.yml` `ddl-auto: validate`(모든 프로파일) — 데이터 모델과 일치.
- 테스트: Testcontainers `postgres:16-alpine`(아키텍처 §2의 DB 이미지와 일치), `@ServiceConnection`. 두 `@SpringBootTest`가 같은 구성이라 컨텍스트 캐시를 공유한다. `OPENAI_API_KEY` 설정 없음(AC2).

### FE
- `client.ts`, `server.ts`, `types.ts`, `errors.ts`, `httpStatus.ts`, `handleRequestError.ts`, `handleFormError.ts`, `useRequest.ts`, `notify.ts`, `formErrors.ts`: 각 문서(data/01·02, error/01, form/01) 예제와 동일. 문서가 생략한 `import`(예: `errors.ts`의 `FailResponse` 타입)만 보충됐다.
- `useRequest.test.ts`: 같은 렌더 안 연속 호출 차단(`useRef`), 기본 오류 처리 함수 호출, 전달한 `onError` 우선 — test/01의 최소 요구(F7) 충족. `features/*/api`가 아닌 `handleRequestError`를 `vi.mock`으로 대체해 실제 호출·alert가 없다.
- `components.json` aliases: `components`·`ui` → `@/shared/ui`, `utils` → `@/shared/lib/utils`, `lib`, `hooks` — component/03 규칙 1과 동일. 아직 설치된 컴포넌트가 없어 `shared/ui/` 생성 위치는 첫 컴포넌트 설치 때 확인 대상으로 남는다.
- `layout.tsx` `lang="ko"`, `page.tsx`는 "CashNest" 글자만(F11). `next.config.ts`의 `@tailwindcss/turbopack` 로더는 Tailwind 공식 패키지(4.3.5)의 README 사용법과 같다.

## 5. PL 수용 판단 검토

| # | 판단 | 의견 |
|---|---|---|
| a | shadcn init 의존성을 F2 일부로 봄 | 타당. `globals.css`가 `tw-animate-css`, `shadcn/tailwind.css`를 import하고, `utils.ts`가 `cn`을 쓰며, `base-nova` 스타일은 primitive로 `@base-ui/react`를 쓴다. `cn`은 shadcn-ui 저장소의 패키지(`github.com/shadcn-ui/cn`)로 확인했다. 다만 0.5.2(1.0 이전)이고 스택 표·라이브러리 도입 절차에 기록이 없으므로 CTO(T6)에서 스택 문서에 남기길 권장(R3) |
| b | `BaseTimeEntity`를 `global/domain/` | 타당(여러 도메인이 상속하는 공통 클래스이며 `global/` 하위가 맞다). BE 스택 §2 디렉터리 트리에 `domain/`이 없으므로 문서 반영 권장(R6) |
| c | TypeScript 6.0.3 | 타당. Next 16.4.6 호환을 위한 선택이며 문서 규칙과 무관 |
| d | `start`에 `-H 127.0.0.1` | 타당. 아키텍처 §8 "모든 서버는 127.0.0.1에만"과 일관 |
| e | `spring-boot-testcontainers`, `junit-platform-launcher` | 타당. `@ServiceConnection`에 필요하고, launcher는 Gradle의 JUnit Platform 실행에 필요(Initializr 기본) |
| f | `shared/lib/formErrors.ts` | 타당. form/01 규칙 2에 경로까지 명시돼 있고 `handleFormError`가 의존 |
| g | Geist 제거, globals.css 2줄 삭제 | 타당. 외부 폰트 다운로드를 없애고 F11(최소 화면)에 맞다. `--font-sans`는 Tailwind 기본 테마 값을 써서 `--font-heading`/`font-sans`가 깨지지 않는다 |

## 6. 지적

### 필수
없음.

### 권장
| # | 파일:줄 | 문제 | 수정점 |
|---|---|---|---|
| R1 | `.gitignore:10` | `.claude/worktrees/`가 무시되지 않아 메인 폴더 `git status`에 나타나고, `git add -A`/`.` 사용 시 PA worktree가 embedded repo로 커밋될 수 있다 | 루트 `.gitignore`(PL 소유)에 `.claude/worktrees/` 추가. 그 전까지는 PL이 `git add` 대상을 명시 |
| R2 | `.claude/settings.json:2` | `baseRef: head`는 PA 생성 시점의 메인 폴더 HEAD에 의존한다. 메인 폴더가 `develop-<topic>`이 아니면 PA가 잘못된 기준에서 시작하며, 이를 막는 것은 지시서의 수동 시작 검사뿐이다. 설정이 프로젝트의 모든 worktree 생성에 적용된다는 점도 문서에 없다 | CTO 제안: `docs/ai-process/02-workflow.md`에 "PA 호출 동안 메인 폴더는 `develop-<topic>` 체크아웃 유지" 전제를 명시하고, 가능하면 `steps/pa.js`(SubagentStart)에서 메인 폴더 현재 브랜치가 `develop-*`가 아니면 경고를 기록 |
| R3 | `cashnest-frontend/package.json:11` | shadcn init이 추가한 `@base-ui/react`, `class-variance-authority`, `cn`(0.5.2, 1.0 이전), `lucide-react`, `shadcn`, `tw-animate-css`가 FE 스택 표에 없다. 라이브러리 도입 절차와의 관계가 문서상 불명확하다 | CTO(T6) 문서 정리 때 "shadcn/ui 초기화 의존성"으로 스택 문서에 기록하고, `base-nova`(Base UI) 스타일 선택도 함께 남긴다. 코드 변경 불필요 |
| R4 | `cashnest-backend/build.gradle.kts:24` | `querydsl-apt` 7.8과 런타임 `querydsl-jpa` 7.8.2(core 7.8.1) 버전이 다르다. 엔티티가 아직 없어 Q클래스 생성·호환은 검증되지 않았다 | auth topic에서 첫 엔티티 추가 시 Q클래스 생성과 쿼리 실행을 테스트로 확인하고, apt 패치가 나오면 버전을 맞춘다 |
| R5 | `cashnest-frontend/next.config.ts:3` | `BE_INTERNAL_URL`이 없으면 rewrites 대상이 `undefined/api/...`가 된다(기획 R6). 문서 예제와 같은 코드라 이번 지적 대상은 아니나 빌드 시점 결정 여부가 미정이다 | 코드에서 임의 기본값을 넣지 말고, PL 최종 보고에 빌드 시 환경변수 결과를 남긴 뒤 CTO(T6) `⚠ 검증 전` 해제 제안에서 처리 |
| R6 | `cashnest-backend/src/main/java/com/cashnest/global/domain/BaseTimeEntity.java:1` | `global/domain/` 패키지가 BE 스택 §2 디렉터리 구조에 없다 | CTO(T6)에서 `cashnest-backend/docs/01-stack-and-structure.md` §2에 `global/domain/`(공통 엔티티 상위 클래스) 추가 제안 |
