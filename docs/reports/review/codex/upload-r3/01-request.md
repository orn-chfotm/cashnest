# 목적
가계부 서비스 파일 업로드 서버의 3차(재)리뷰 판정 전에, 2차 리뷰 권장 7건과 승인된 CTO 제안 4건의 처리분에서 빠진 테스트, 틀린 단언, 놓친 결함, 문서와 코드의 불일치를 확인받는다. 답은 리뷰 보고서의 지적 목록에 쓴다.

# 배경
- 대상: 브랜치 `develop-upload`, 커밋 `0235ce852a59b07f27bfbd51db31ecf95f7739bd`. 범위: `git diff 1aa4561..0235ce8`.
- 2차 리뷰 보고서: `docs/reports/review/2027-01-01-upload.md`(필수 0건, 권장 7건, 통과). 앞선 Codex 기록: `docs/reports/review/codex/upload-r2/`.
- 처리 내용(PL 보고 `docs/reports/pl/2026-12-29-upload.md` 5.13·5.14절):
  - 권장 1: `XlsxRowReader`가 `row` 안의 `row`를 거절(PA19, 3dbdb66 테스트 → b02fb7e 구현 → dcfb130 병합). `inRow` 플래그.
  - 권장 4·5·6: 테스트 보강(PA20, f03fde7 → 5f34827). 운영 코드 변경 없음.
  - 권장 7·2: PL 보고 문구(35dda48, c6b018c).
  - 승인된 CTO 제안 4건 문서 반영: 578ff7b(이름 열 제외, 할부·할부개월 항상 제외, 아래쪽 머리글 한계 문장), 0235ce8(BE 테스트 문서 8번의 자동 테스트와 수동 측정 구분).
  - 제안의 코드 반영(PA21, ac1c263 테스트 → 3c426a0 구현 → 08940f1 병합): `KnownColumns.Header`에 이름 열 목록, `ColumnSample.isNameTitle` 공유, EXCLUDED에 `할부`, `할부개월`.
- 통합 빌드: 08940f1에서 macOS JDK 21 `./gradlew build` 122개 클래스 1,708건 통과(PL 5.14절). `git diff --stat 08940f1 0235ce8 -- cashnest-backend/src` 빈 결과라 같은 코드다. 리뷰어는 다시 실행하지 않았다. 실제 모델 측정은 다시 하지 않았다(PL).

# 이미 정해진 것
- 승인된 CTO 제안(사용자 승인, 2027-01-01): 이름 열 제외, 할부·할부개월 항상 제외, 아래쪽 머리글 한계 문장, 테스트 문서 8번 구분. 결정 문서가 원본보다 우선한다. 결정을 뒤집는 지적은 필수가 아니라 새 제안 대상이다.

# 근거
- 기준 문서: `cashnest-backend/docs/upload/01-upload-processing.md` 규칙 8(148~175행 부근), `cashnest-backend/docs/test/01-test.md` 8번·16번, `docs/project/01-requirements.md` 개인정보 행.
- 코드: `cashnest-backend/src/main/java/com/cashnest/upload/extract/KnownColumns.java`, `extract/ColumnSample.java`, `file/XlsxRowReader.java`.
- 테스트: `cashnest-backend/src/test/java/com/cashnest/upload/extract/NameColumnTest.java`, `UploadNameColumnFlowApiTest.java`, `file/XlsxNestedRowTest.java`, `UploadNestedRowApiTest.java`, `extract/HeaderTitleTest.java`, `extract/HeaderAndAnswerTest.java`, `duplicate/SameLedgerMarkTest.java`, `UploadSameLedgerMarkApiTest.java`, `UploadHeaderFlowApiTest.java`, `file/XlsxUncompressedTotalTest.java`, `UploadFlowTestSupport.java`.

# 검토 대상
`git diff 1aa4561 0235ce8 -- cashnest-backend docs/reports/pl/2026-12-29-upload.md`

# 내 생각과 자신 없는 점
지금 판단: 필수 0건. 확인한 것:
1. `ColumnSample.isNameTitle`은 전에 `hideNames`가 쓰던 판정(처음 찾은 이름 말 뒤가 LABEL_TAIL에 맞는지)과 같고, `hideNames`에 넘기는 값도 전처럼 strip한 원래 값이라 가림 결과는 바뀌지 않는다.
2. `KnownColumns.Header.of`는 머리글 행에서 이름 제목 열을 모으고 `usable`이 어떤 항목의 답이든 그 열이면 null로 바꾼다. 확정 표는 BE가 확정한 행, 미확정 표는 AI가 답한 머리글 행 기준이라 문서 규칙 8과 같다. BE가 제목으로 정하는 열은 `usable`을 거치지 않지만 아는 제목 목록에 이름 제목이 없어 겹치지 않는다. 날짜 답이 이름 열이면 null이 되어 날짜 제목으로 채운다(테스트 있음).
3. `XlsxRowReader`: `startRow`에서 `inRow`면 거절, `row` 끝에서 false. 빈 안쪽 행도 거절. 예외는 기존 경로로 `UPLOAD_FILE_UNREADABLE`.
4. PA20의 바뀐 테스트 줄은 단언을 더 강하게 한 것이고 약해진 단언은 찾지 못했다. ZIP 도구는 flags를 local·central에 같이 쓴다.
자신 없는 점:
- `isNameTitle`이 `find()`라 이름 말이 칸 중간에 있어도 잡는다(`거래처 이름`, `카드소유자`, `내용(예금주)`). 이 경우 이름 열로 보고 메모 답을 버린다. 가림에서도 같은 판정이라 일관되지만, 메모로 써야 할 열을 버릴 수 있다. 권장(문서 한계) 정도로 볼지 판단이 필요하다.
- `UploadFlowTestSupport`의 `columns` 필드(volatile, 기본 null)가 테스트마다 초기화되는지.

# 질문
1. 위 1~4의 판단 가운데 코드로 반박되는 것이 있는가? 파일과 줄로 답해 달라.
2. 이름 열 제외가 문서 규칙 8의 문장(확정·미확정 기준, `성명`/`예금주`/`고객명(한글)`은 이름 열이고 `가맹점 이름`은 아님, 칸 둘뿐이거나 숫자가 있어도 제외, 어떤 항목의 답이든 없는 값)과 어긋나는 입력이 있는가?
3. 중첩 row 거절에 빈틈(예: 다른 시트 요소, `row`가 없는 `c`, 예외 변환 경로)이 있는가?
4. PA20·PA21 테스트에서 항상 참인 단언, 기존 단언의 약화, 빠진 경계가 있는가? `UploadFlowTestSupport.columns`의 초기화 위치를 확인해 달라.
5. 위의 `find()` 판정 문제를 어느 심각도로 보는가? 문서에 한계로 적혀 있는가?
6. PL 보고 5.13·5.14절과 7절의 새 문장이 코드·커밋·테스트와 맞는가(건수 1,675, 1,708, 26건 실패 등은 기록만 대조)?

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. 확인하지 못한 것은 추정이라고 적는다.
한글 파일은 UTF-8로 읽는다. 읽지 못한 파일이 있으면 추측하지 말고 unverified에 적는다. 빌드나 테스트는 실행하지 않아도 된다.
