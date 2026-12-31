# 목적
가계부 서비스의 파일 업로드 서버 구현(BE) 2차 리뷰의 판정을 내리기 전에, 빠진 테스트, 틀린 단언, 놓친 결함, 내 판단이 맞는지, 문서와 코드가 일치하는지 확인받는다. 답은 리뷰 보고서의 필수/권장 지적 목록에 쓴다.

# 배경
- 리뷰 대상: 브랜치 `develop-upload`, 커밋 `c5a2ba2bc3eacda1fffe3bd9146b59e66e5a3b2c`. 기준 `develop` `964fd25`.
- 1차 리뷰(`docs/reports/review/2026-12-30-upload.md`, 대상 `2da7e8e`)는 필수 4건, 권장 13건이었다. 필수 4건은 모두 고쳐졌다(PL 보고 5.7절). 이번에는 `2da7e8e..c5a2ba2`의 변경을 중점으로 본다.
- 그 뒤 들어온 코드: PA12(필수 1~4), PA13(열 100개, 압축 해제 합계 50MB, 중복 확인 숫자 가림, 처리 오류 로그), PA14(열 겹침 검사), PA15(글자 "null"), PA16(아는 열 제목으로 머리글 확정, `KnownColumns`), PA17(날짜·금액·메모가 같으면 BE가 직접 중복 표시), PA18(머리글을 확정한 표에서 BE가 정하지 못한 메모·결제수단 열 답이 표 밖이면 그 항목만 null).
- 마이그레이션 V6, ai·ledger·global 패키지는 `2da7e8e` 이후 바뀌지 않았다(`git diff --stat 2da7e8e c5a2ba2 -- cashnest-backend/src/main/resources/db` 빈 결과, upload 밖 src 변경 없음).
- 실제 모델 측정: macOS 26.4.1 arm64, Ollama 0.40.26, qwen3.5:4b, 가상 데이터. 0.31.1은 규칙 13 전제를 못 지켜 측정하지 않음. `2cdbb0f`에서 18회 중 16회 처리(카드 1 2회 `COLUMNS_NOT_RECOGNIZED`). PA18 뒤 `fe3f987`에서 18회 모두 처리·기대값 일치. 실제 OpenAI와 실제 은행·카드사 파일은 미확인.
- 이전 측정(`2cdbb0f`)에서 처리된 카드 1의 결제수단에 할부개월 값(`일시불`, `3`)이 들어갔다. AI가 표 안의 다른 열(할부개월)을 결제수단으로 고른 경우이며 PA18로 고쳐지지 않는다.

# 이미 정해진 것
- 사용자 결정(PL 보고 8절, 2026-12-29~31): 머리글 규칙 네 가지 '가'(카드 내역은 AI에 계속 묻는다, 서버가 직접 표시한 행의 나머지 비슷한 거래는 AI에 묻지 않는다, AI를 부르지 않고 끝난 다른 양식도 사용량 1회, 카드번호·승인번호·시간 열은 항상 제외), PA18의 선택 항목 예외(2026-12-31), 로컬 SQL 값 로그 유지, 권장 8·9는 한계로 문서만.
- 결정 문서가 원본 자료보다 우선한다. 이 결정을 뒤집는 지적은 필수가 아니라 새 제안 대상이다.

# 근거
- 빌드: `fe3f987`에서 macOS JDK 21 `./gradlew build` 118개 클래스 1,662건 통과(PL 보고 5.12절). `git diff --stat fe3f987 c5a2ba2 -- cashnest-backend/src cashnest-backend/build.gradle.kts` 빈 결과라 같은 코드다. 리뷰어는 다시 실행하지 않았다.
- 실측 출력: `docs/reports/pl/upload-measure/2026-12-31-macos-final8-pa18.txt`, `2026-12-31-macos-final8.txt`.
- PL 보고: `docs/reports/pl/2026-12-29-upload.md` 5.7~5.12절, 7절(한계), 9절(집중 항목 1~10).
- 기준 문서: `docs/project/01-requirements.md`, `02-architecture.md`, `03-api-contract.md`(§8 업로드), `04-data-model.md`(§8), `cashnest-backend/docs/upload/01-upload-processing.md`(특히 155~180행), `cashnest-backend/docs/ai/01-ai-call.md` 규칙 13, `cashnest-backend/docs/test/01-test.md`.

# 검토 대상
`git diff 2da7e8e c5a2ba2 -- cashnest-backend/src cashnest-backend/docs docs/project cashnest-frontend/docs`. 주요 파일(경로 앞부분 `cashnest-backend/src/main/java/com/cashnest/upload/`):
- `extract/KnownColumns.java`(전체), `extract/SpreadsheetTable.java`(read, width, isInTable, hasRequiredColumns), `extract/CandidateExtractor.java` 158~174행, `extract/AiText.java`
- `duplicate/DuplicateChecker.java` 66~139행(findPairs 직접 표시), 141~200행, mask, Key; `duplicate/DuplicatePairs.java`
- `file/XlsxDateStyles.java`, `file/XlsxRowReader.java`(open, TotalLimitInputStream, endCell, isDateStyle), `file/CsvRowReader.java`, `file/ReceiptImageReader.java` 50~70행
- `service/UploadProcessor.java` submit, `service/UploadReceiver.java` 60~92행, `application.yml` POI 로그
- 테스트: `cashnest-backend/src/test/java/com/cashnest/upload/` 아래 `extract/HeaderAndAnswerTest.java`, `extract/HeaderTitleTest.java`, `duplicate/SameLedgerMarkTest.java`, `UploadSameLedgerMarkApiTest.java`, `UploadHeaderFlowApiTest.java`, `file/XlsxStyleDateTest.java`, `file/XlsxUncompressedTotalTest.java`, `file/UploadColumnLimitTest.java`, `UploadCancelRaceTest.java`, `UploadLibraryLogTest.java`

# 내 생각과 자신 없는 점
지금 판단: 필수 0건. 확인한 것(코드를 직접 읽음):
1. `KnownColumns.resolve`: 확정 표면 날짜·금액(또는 출금·입금)·제목으로 정한 메모·결제수단은 BE 값, AI가 다른 머리글 행을 답하면 답 전체를 버림, `optional`은 BE가 정한 열을 가리키는 답을 먼저 버리고(unless) 그 뒤 표 밖 판정. `CandidateExtractor`가 넘기는 `SpreadsheetTable.width(rows)`와 `read` 안의 width는 같은 rows로 계산. 미확정 경로(`fromAnswer`)와 `read`의 범위 검사는 그대로. `needsAnswer()`가 false면 answer가 null인데 그때는 confirmed가 null이 아니라 `fromAnswer`에서 NPE가 나지 않음.
2. `DuplicateChecker.findPairs`: 메모 키는 같은 맵에 별도 키로 한 번 더 담기므로 메모 없는 키 조회와 겹쳐 세지 않음. 직접 표시는 같은 날(sameDay 키)만, matchCount는 메모가 같은 상대 수, MAX_PAIRS에서 빼지 않음, 직접 표시한 행도 earlierRows에 쌓음. 회원 조건은 `findComparable(userId, ...)`. `notNeeded`, `markUnchecked`, `check` 성공 모두 `markDirect`를 거침.
3. 파일: `XlsxDateStyles`는 cellXfs/numFmts만 SAX로 읽고 메모리는 xf 수 x 2바이트. `TotalLimitInputStream`은 실제로 푼 바이트 합계로 50MB 상한. 열 제한 101번째 열 이후 값이면 `UPLOAD_COLUMN_LIMIT_EXCEEDED`, 공백 셀은 칸을 만들지 않음, 저장값 없는 수식은 그 전에 표시. 사진은 줄인 뒤 한 변 65,500 초과면 화소 읽기 전에 거절.
4. `UploadProcessor.submit`은 offer 뒤 isActive를 보고 아니면 remove. isActive가 DB 오류를 던지면 500이지만 작업은 처리됨(PL 7절에 한계로 적혀 있음).
5. 문서: 1차 리뷰 권장 13(계약 4곳)은 고쳐졌고(계약 151, 227, 238, 258행), 직접 표시·선택 항목 예외 문장(BE 업로드 처리 문서 161~180행, 계약 258~264행)이 코드와 맞는다고 봄.

권장 후보:
- A. 할부개월이 결제수단으로 들어가는 것: BE 업로드 처리 문서 167~168행("AI가 표 안의 다른 열을 잘못 고른 경우에는 이 범위 검사로 걸러내지 못한다")에 이미 한계로 적혀 있어 알려진 한계로 판정. 다만 PL 7절 한계 목록에는 '표 안의 다른 열을 고른 결제수단' 사례가 명시돼 있지 않음. `할부`, `할부개월` 같은 제목을 '항상 제외'에 넣는 것은 사용자 결정 범위 밖이라 새 제안 대상으로 권장.
자신 없는 점:
- `TotalLimitInputStream`이 POI `ZipInputStreamZipEntrySource`가 항목을 읽는 경로(read/skip 외 다른 메서드)를 모두 거치는지.
- `KnownColumns.of`가 15행 중 첫 번째로 조건에 맞는 행을 고르므로, 데이터 행이 우연히 제목과 같은 글자일 때의 영향(문서에 '머리글보다 위의 행' 한계만 적혀 있음).
- `SpreadsheetTable.read`가 확정 표에서도 유형 열 외 전체 범위 검사를 계속 하는데, 확정 표에서 이 검사로 실패할 수 있는 경로가 남았는지(내 판단: 날짜·금액·출금·입금·제목 메모·결제수단은 머리글 행의 셀 위치라 항상 width 안, 남은 메모·결제수단은 optional로 걸러져 없음).

# 질문
1. 위 1~5의 판단 가운데 코드로 반박되는 것이 있는가? 파일과 줄을 들어 답해 달라.
2. `KnownColumns`/`SpreadsheetTable`에서 확정 표가 여전히 `COLUMNS_NOT_RECOGNIZED`가 되거나, 미확정 표의 동작이 PA16 이전과 달라진 경로가 있는가?
3. `DuplicateChecker` 직접 표시에서 다른 회원 거래와 엮이거나, 자기 자신과 엮이거나, 한 상대가 두 번 세어지는 경로가 있는가? 메모 비교가 문서(BE 업로드 처리 문서 178~179행, 계약 263행)와 다른 곳이 있는가(예: 중복 확인에 보내는 값이 아닌 저장 값 비교, 같은 날만)?
4. `TotalLimitInputStream`의 합계 상한을 우회하는 읽기 경로가 있는가(예: 상위 클래스의 다른 read 메서드, POI가 항목을 다시 여는 경우)?
5. 위 테스트 파일들에서 빠진 경계 테스트나 실제 동작을 검사하지 않는 단언(항상 참인 단언, 순서를 보지 않는 단언 등)이 있는가? 구체 메서드 이름과 줄로 답해 달라.
6. 권장 A의 판정(알려진 한계, 필수 아님)이 기준 문서에 비추어 맞는가? 할부개월 열이 결제수단으로 가면 개인정보·AI 전송 측면의 문제가 있는가?
7. 이번 변경으로 AI에 새로 나가는 값이 생겼는가(열 질문 생략, 직접 표시, 숫자 가림 포함)? 가림이 빠진 경로가 있는가?
8. md 변경(`cashnest-backend/docs/upload/01-upload-processing.md`, `cashnest-backend/docs/ai/01-ai-call.md` 규칙 13, `docs/project/03-api-contract.md`, `04-data-model.md`, `02-architecture.md`, `cashnest-frontend/docs/data/04-file-upload.md`)과 코드가 어긋난 곳이 있는가? 측정 수치(prompt_tokens 554~596/255~303/316~332, 30건, 18회)가 실측 출력 파일과 맞는가?

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. 확인하지 못한 것은 추정이라고 적는다.
한글 파일은 UTF-8로 읽는다. 읽지 못한 파일이 있으면 추측하지 말고 unverified에 적는다.
빌드나 테스트를 실행하지 않아도 된다(실행 증거는 위 근거).
