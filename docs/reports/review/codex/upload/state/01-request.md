# 목적
CashNest 파일 업로드 1차(서버) 최종본의 코드 리뷰에서 '상태 변경, 사용량 환불, 소유권, 일괄 저장, 마이그레이션'에 놓친 결함이 있는지 확인한다. 답은 Reviewer(나)의 판정 전에 근거를 검증하는 데 쓴다.

# 배경
- 저장소는 현재 폴더, 브랜치 `develop-upload`, 커밋 `2da7e8eb34463add8a6194b18956fbdc817f4cec`. 비교 기준은 `git diff develop...2da7e8e`. 화면(FE)은 범위가 아니다.
- 업로드는 접수(HTTP) 뒤 JVM 안의 ThreadPoolExecutor에서 처리한다. BE는 1대만 띄우는 것이 전제다.

# 이미 정해진 것
사용자 결정(2026-12-29~30)이라 결함으로 보지 않는다: 서버 동시 처리 1건, 대기 10건, 회원당 진행 1건, 확인 대기 10건, 7일 보관, 처리 전체의 시간 상한 없음, 사용량은 결과 완성 시 1회, 처리 중 취소해도 이미 보낸 AI 호출은 끝까지 둠. 예약 직후 행을 넣기 전에 서버가 꺼지면 1회가 남을 수 있음(감수). 마지막 상태 저장이 DB 오류로 실패하면 진행 중으로 남고 취소나 재시작 때 풀림(감수).

# 근거
- 기준: `docs/project/04-data-model.md` 8절, `docs/project/03-api-contract.md` 8절, `cashnest-backend/docs/upload/01-upload-processing.md` 규칙 1~5와 '저장'
- 코드(`cashnest-backend/src/main/java/com/cashnest/` 아래): `upload/service/*.java`, `upload/repository/*.java`, `upload/controller/UploadController.java`, `upload/dto/UploadSaveRequest.java`, `ledger/service/LedgerService.java`의 `createAll`·`rejectRows`, `ledger/dto/LedgerRequest.java`, `category/repository/CategoryRepository.java`, `ai/service/AiUsageService.java`, `ai/service/AiUsageWriter.java`, `ai/repository/`
- `cashnest-backend/src/main/resources/db/migration/V6__create_uploads.sql`
- 테스트(`cashnest-backend/src/test/java/com/cashnest/upload/`): `UploadTransitionsTest`, `UploadIntakeTest`, `UploadSaveApiTest`, `UploadSaveTransactionTest`, `UploadSchemaTest`, `UploadApiTest`, `UploadExpiryTest`, `UploadShutdownTest`, `UploadQueueTest`
- 실행 결과(메인 세션 확인): 코드 커밋 `e9b11f2`에서 `clean build` 1,323건 통과, 실패·skip 0. 그 뒤 `src` 변경 없음. PostgreSQL 기본 격리 수준(READ COMMITTED).

# 검토 대상
위 코드와 마이그레이션, 테스트.

# 내 생각과 자신 없는 점
코드를 읽은 판단이다(직접 실행하지 않음).
1. `UploadTransitions`의 complete/fail/cancel/revert는 바뀌지 않는 예약 값을 먼저 읽고 조건부 UPDATE/DELETE가 1행일 때만 같은 트랜잭션에서 환불하므로 두 번 환불되지 않는다.
2. `UploadIntakeService.accept`는 insert 실패 시 별도 트랜잭션으로 환불하고, 커밋 뒤 실행기에 넘긴다. 자리가 없으면 revert(또는 템플릿은 complete)한다. 결함을 찾지 못했다.
3. V6는 데이터 모델 8절과 컬럼·제약·인덱스가 모두 같다.
4. 회원 조건이 없는 조회(`isActive`, `findReservation(Long)`, `start`, `complete`, `fail`, `deleteQueued`, `findActiveIds`, `deleteExpired`)는 모두 서버 내부에서만 부르고 HTTP의 id가 닿지 않는다.
5. `UploadSaveService.save`는 업로드를 먼저 지운 뒤 거래를 넣어 두 탭 저장이 한 번만 된다.
6. 권장으로 적을 생각: `UploadProcessor.process`의 `catch (Throwable e)`는 `PROCESSING_ERROR`로 바꾸기만 하고 아무 로그도 남기지 않는다(바꾸는 것까지 실패해야 ERROR 한 줄). 예상 못 한 버그나 OutOfMemoryError가 나도 운영자가 원인을 알 수 없다. 메시지 없이 업로드 id와 예외 클래스 이름만 남기자는 제안이다.

# 질문
1. 위 1, 2, 5를 뒤집는 구체적인 실행 순서(스레드·트랜잭션 단위)가 있는가? 특히 `accept`의 insert 커밋 직후, `submit` 전후, `complete`가 0행일 때, 종료 중에 거절될 때.
2. 업로드·카테고리·거래 조회와 변경에서 회원 조건이 빠져 다른 회원의 데이터가 읽히거나 바뀌는 경로가 있는가?
3. V6와 데이터 모델 8절이 다른 곳이 있는가?
4. 데이터 모델 8절의 필수 테스트 (1)~(12) 중 테스트가 없거나, 있어도 단언이 약해 결함을 놓칠 것이 있는가?
5. 6번 지적은 규칙 문서(규칙 1의 마지막 항목, 규칙 9)와 모순되는가? 필수로 올려야 하는가, 권장이 맞는가?
6. 저장 API의 응답(코드, details의 field, 검사 순서)이 계약과 다른 곳이 있는가?

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. 확인하지 못한 것은 추정이라고 적는다
한글 파일은 UTF-8로 읽는다. 읽지 못한 파일이 있으면 추측하지 말고 unverified에 적는다
