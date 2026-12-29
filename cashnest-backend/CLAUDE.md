# CashNest Backend

Java 21, Spring Boot, JPA, PostgreSQL. 프로젝트 전체 규칙은 루트 `CLAUDE.md`와 `docs/`를 따른다.

- BE 기술 문서는 `docs/`에 있다. 작업 전 [docs/01-stack-and-structure.md](docs/01-stack-and-structure.md)와 아래 목록에서 작업에 해당하는 규칙 문서를 확인한다.
- 구현 규칙은 한 파일에 모으지 않고 주제별 md로 나누며, 필요하면 디렉터리로 구분한다.
- 이 폴더의 `CLAUDE.md`와 `docs/`는 CTO만 수정한다.
- 문서를 추가하면 이 파일의 목록도 갱신한다.

## 문서
- [01-stack-and-structure.md](docs/01-stack-and-structure.md) — 기술 스택, 패키지 구조, BE 구현 규약
- [persistence/01-repository.md](docs/persistence/01-repository.md) — JPA / QueryDSL Repository 분리, 쿼리 작성 규칙
- [persistence/02-entity.md](docs/persistence/02-entity.md) — Entity 생성·상태 변경 규칙
- [dto/01-record.md](docs/dto/01-record.md) — DTO record, 불변성, QueryDSL projection
- [dto/02-conversion.md](docs/dto/02-conversion.md) — DTO ↔ Entity 객체 변환
- [dto/03-validation.md](docs/dto/03-validation.md) — DTO 입력 검증 (jakarta.validation)
- [exception/01-hierarchy.md](docs/exception/01-hierarchy.md) — 커스텀 예외 구조
- [exception/02-exception-code.md](docs/exception/02-exception-code.md) — 공통·도메인 예외 코드 enum
- [exception/03-handling.md](docs/exception/03-handling.md) — GlobalExceptionHandler, Security 예외, 로그
- [api/01-response.md](docs/api/01-response.md) — 성공·실패·페이지 응답 형식, FE 처리
- [api/02-swagger.md](docs/api/02-swagger.md) — controller swagger 어노테이션, 공통 오류 응답, DTO @Schema
- [comment/01-javadoc.md](docs/comment/01-javadoc.md) — Javadoc 대상·내용, swagger 설명과 나누기
- [injection/01-constructor.md](docs/injection/01-constructor.md) — 생성자 주입, Lombok @RequiredArgsConstructor·@NoArgsConstructor 사용 범위
- [security/01-cookie-auth.md](docs/security/01-cookie-auth.md) — 인증 쿠키 발급, JWT 필터, CSRF
- [ai/01-ai-call.md](docs/ai/01-ai-call.md) — AI 클라이언트·실행기, 차감·취소 순서, 실패 503, 모의 구현, 로그 금지 항목
- [upload/01-upload-processing.md](docs/upload/01-upload-processing.md) — 업로드 상태 변경, 실행기와 대기 자리, 취소, 재시작 정리, 파일 읽기, AI 입출력 검사
- [test/01-test.md](docs/test/01-test.md) — 테스트 실행, 실제 DB, 필수 대상, 보안 필터 적용, 외부 HTTP 가짜 서버, 업로드의 뒤 처리
