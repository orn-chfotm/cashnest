# Backend 기술 스택 / 구조

> 상위 문서: [루트 아키텍처](../../docs/project/02-architecture.md) · 이 문서는 BE 기술 내용만 다룬다.

## 1. 기술 스택

| 구분 | 선택 | 비고 |
|---|---|---|
| 언어 | Java 21 (LTS) | |
| 프레임워크 | Spring Boot (착수 시점 최신 안정 버전) | Web, Validation, Security, Data JPA |
| 빌드 | Gradle (Kotlin DSL) | |
| ORM | Spring Data JPA (Hibernate) | |
| 동적/통계 쿼리 | QueryDSL | 필터 검색·집계 쿼리 |
| DB 마이그레이션 | Flyway | 스키마 버전 관리 |
| 인증 | Spring Security, OAuth2 Client, JWT (jjwt) | |
| AI 연동 | Spring AI (OpenAI) | 리포트·챗봇·영수증 추출 |
| 엑셀/CSV 파싱 | Apache POI, Commons CSV | |
| API 문서 | springdoc-openapi (Swagger UI) | |
| 테스트 | JUnit 5, Mockito, Testcontainers(PostgreSQL) | |

프로젝트를 초기화할 때 선택한 정확한 버전을 이 표에 기록한다.

## 2. 디렉터리 구조

```
cashnest-backend/
├─ docs/
└─ src/main/java/com/cashnest/
   ├─ global/            # 설정, 보안, 예외 처리, 공통 응답
   │  ├─ config/
   │  ├─ security/       # JWT 쿠키 필터, 인증 쿠키, CSRF, OAuth2 핸들러
   │  ├─ error/          # 공통 예외, ExceptionCode, GlobalExceptionHandler
   │  └─ response/       # SuccessResponse, FailResponse, PageResponse
   ├─ user/              # 회원, 소셜 계정
   ├─ transaction/       # 거래, 정기 거래
   ├─ category/
   ├─ upload/            # 엑셀/CSV, 영수증
   ├─ budget/            # 예산, 저축 목표
   ├─ statistics/        # 통계 집계 (조회 전용)
   └─ ai/                # 리포트, 챗봇, OpenAI 연동
      (각 도메인: controller / service / repository / domain / dto / exception)
```

- **도메인별 패키지** 구조. 레이어는 `controller → service → repository` 단방향 의존

## 3. BE 구현 규약

| 항목 | 규약 |
|---|---|
| 오류 처리 | `@RestControllerAdvice`에서 일괄 처리, 도메인별 예외 코드 enum ([구조](exception/01-hierarchy.md) · [코드](exception/02-exception-code.md) · [처리](exception/03-handling.md)) |
| 엔티티 | 생성/수정 시각 공통 상속(`BaseTimeEntity`), 연관관계 기본 `LAZY` |
| 설정 분리 | `application-local.yml` 등 프로파일, 비밀값은 환경변수(`.env`, 커밋 금지) |
| AI 호출 | `ai` 패키지 서비스 계층에 한정, 모델명·온도는 `application.yml` 설정값 |

API 형식(경로, 응답, 페이징, 금액, 날짜)은 루트 아키텍처의 공통 규약을 따른다.
주제별 상세 규칙: [Repository](persistence/01-repository.md) · [Entity](persistence/02-entity.md) · [DTO record](dto/01-record.md) · [객체 변환](dto/02-conversion.md) · [입력 검증](dto/03-validation.md) · [응답 형식](api/01-response.md) · [쿠키 인증](security/01-cookie-auth.md)

## 4. 로컬 실행

```
docker compose up -d postgres   # 루트에서 DB만 실행
./gradlew bootRun               # localhost:8080
```
