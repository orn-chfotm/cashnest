# 목적
업로드 1차 리뷰 뒤 사용자가 정한 내용을 문서에 반영하는 제안을 사용자에게 올리기 전에, 사실·빠진 곳·한글 문장을 확인한다. 답은 제안 파일을 고치는 데 쓴다. 대상 문서는 아직 바꾸지 않았다.

# 배경
가계부 웹 서비스의 업로드 서버를 리뷰해 필수 4건과 권장 13건이 나왔다. PL이 같은 폴더에서 코드를 고치고 있어 작업 트리의 코드는 바뀌는 중일 수 있다. 코드는 `git show e0694d3:<경로>`로 읽는다.

# 이미 정해진 것
사용자가 2026-12-30에 '로그는 나오게하고 나머지는 추천안대로 진행합니다'라고 답했다. 메인 세션이 전달한 내용:
1. 엑셀·CSV는 값이 있는 칸이 100번째 열까지. 넘으면 400 UPLOAD_COLUMN_LIMIT_EXCEEDED '열은 100개까지 올릴 수 있습니다. 필요한 열만 남겨 다시 올려주세요.' 공백뿐인 칸은 세지 않는다.
2. 압축을 푼 크기는 파일 전체 합계 50MB까지. 넘으면 400 UPLOAD_FILE_UNREADABLE.
3. 중복 확인 때 AI로 보내는 메모·결제수단에서 4자리 이상 이어진 숫자(하이픈으로 이어진 번호 포함)를 가린다. '2호점' 같은 짧은 숫자와 가게 이름은 그대로.
4. 로컬 프로필의 SQL 값 로그는 계속 켠다. 규칙 9에 로컬 예외로 적고, 실제 내역이 로컬 로그에 남는다는 점을 알 수 있게 한다.
5. AI가 날짜·금액·출금·입금에 같은 열을 답하면 COLUMNS_NOT_RECOGNIZED.
6. 예상하지 못한 처리 오류는 업로드 id와 예외 클래스 이름만 로그에 남긴다.
7. 권장 8·9번은 고치지 않고 알려진 한계로 적는다.
8. 권장 13번의 문서 문장을 구현에 맞게 바로잡는다.
필수 수정으로 바뀌는 구현: 스타일 객체를 만들지 않고 날짜 판정에 필요한 서식만 SAX로 읽음, 공백뿐인 칸은 건너뜀, 줄인 뒤 한 변이 65,500을 넘는 사진은 UPLOAD_IMAGE_RESOLUTION_EXCEEDED, org.apache.poi 로그 OFF. 수정한 뒤의 측정값은 아직 없다.

# 근거
브랜치 `develop-upload`, 커밋 `e0694d3`.
- `docs/reports/review/2026-12-30-upload.md`
- 대상 문서 7개(제안의 `files`)
- 코드: `cashnest-backend/src/main/java/com/cashnest/upload/` 아래 `file/XlsxRowReader.java`, `file/ReceiptImageReader.java`, `file/UploadFileReader.java`, `duplicate/DuplicateChecker.java`, `extract/SpreadsheetTable.java`, `extract/ColumnsAnswer.java`, `service/UploadProcessor.java`, `service/UploadIntakeService.java`
- 실행한 확인: 제안의 35개 '현재' 문장이 각 파일에 정확히 한 번씩 있다(스크립트로 확인).

# 검토 대상
`docs/reports/cto/proposals/upload-review-doc/proposal.json`. 형식 기준은 `.claude/docs/ai-process/04-cto-approval.md` 4절이다.

# 내 생각과 자신 없는 점
- 15번(이중 환불)의 설명은 `UploadIntakeService.insert`의 finally를 읽고 쓴 것이다. 순서가 맞는지 확인해 달라.
- 3번과 16번은 리뷰에 없지만 '정확히 1회'라는 문장이 15번과 어긋나 함께 넣었다.
- 권장 7번(취소된 작업이 대기 자리를 차지함)과 필수 2번의 '읽은 행 수의 상한'은 전달받은 결정에 없어 제안에 넣지 않고 메인 세션에 따로 묻는다.
- (나)의 같은 열 검사가 지금 읽히는 은행 파일을 실패하게 할 수 있다고 본다. 실제 빈도는 모른다.

# 질문
1. 변경 문장 가운데 위 결정, 리뷰 보고서, e0694d3의 코드와 다른 것이 있는가? 항목 번호로 답해 달라. 특히 9, 14, 15, 17번.
2. 저장소의 문서(docs/project, docs/README.md, cashnest-backend/docs, cashnest-frontend/docs)에서 같은 내용인데 빠뜨린 곳이 있는가? 파일과 줄을 적어 달라.
3. 결정에 없던 판단인데 대안 항목에 드러내지 않고 문장에 넣은 것이 있는가?
4. 변경 문장의 문법과 호응, 뜻이 둘로 읽히는 곳, 어려운 말, 용어와 문체의 통일, 표와 목록 형식에 문제가 있는가? 앞뒤 문장과 이어서 읽어 달라.
5. 측정 뒤 채울 자리의 문안이 부분 측정, 실패한 결과, 겹친 부하를 모두 담을 수 있는가?
6. (가)~(라)의 추천을 뒤집을 반례나 빠진 위험이 있는가?

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. 확인하지 못한 것은 추정이라고 적는다.
한글 파일은 UTF-8로 읽는다. 읽지 못한 파일이 있으면 추측하지 말고 unverified에 적는다.
