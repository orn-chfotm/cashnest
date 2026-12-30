# 목적
CashNest 파일 업로드 1차(서버) 최종본의 코드 리뷰에서 '중복 확인, AI로 나가는 값, 로그, 문서와 코드의 일치'에 놓친 결함이 있는지 확인한다. 답은 Reviewer(나)의 판정 전에 근거를 검증하는 데 쓴다.

# 배경
- 저장소는 현재 폴더, 브랜치 `develop-upload`, 커밋 `2da7e8eb34463add8a6194b18956fbdc817f4cec`. 비교 기준은 `git diff develop...2da7e8e`. 화면(FE) 구현은 범위가 아니다.
- AI는 설정에 따라 mock, 로컬 Ollama, OpenAI다. 운영은 OpenAI가 기본이다.

# 이미 정해진 것
사용자 결정(2026-12-29~30)이라 결함으로 보지 않는다.
- 텍스트 40줄·4,000자, 10줄씩 최대 4번. 중복은 최대 40쌍, 10쌍씩 최대 4번. 금액이 같고 날짜 하루 이내, 한쪽이라도 유형이 비면 유형을 보지 않음. 호출 하나라도 실패하면 중복 확인 전체 `FAILED`.
- 유형을 모르면 비움. 중복 이유 문장이 가끔 부정확한 것은 알려진 한계.
- 이름을 다 가리지 못하는 한계(`docs/reports/pl/2026-12-29-upload.md` 7절): `성명(부서)` 같은 제목, 메모 열의 송금 상대, 텍스트와 사진의 내용은 AI로 간다. 화면에서 미리 알린다.

# 근거
- 기준: `docs/project/03-api-contract.md` 8절, `docs/project/01-requirements.md`(개인정보 115행 부근, UPL-11), `docs/project/02-architecture.md` 5·6절, `cashnest-backend/docs/upload/01-upload-processing.md` 규칙 4·8·9, `cashnest-backend/docs/ai/01-ai-call.md`
- 코드(`cashnest-backend/src/main/java/com/cashnest/upload/` 아래): `duplicate/DuplicateChecker.java`, `duplicate/DuplicatePairs.java`, `duplicate/DuplicateAnswer.java`, `extract/*.java`, `repository/DuplicateLedgerQueryRepositoryImpl.java`, `service/UploadReceiver.java`, `file/CsvRowReader.java`, `file/XlsxRowReader.java`
- 테스트(`cashnest-backend/src/test/java/com/cashnest/upload/`): `duplicate/DuplicateCheckerTest.java`, `extract/*Test.java`
- 실행 결과(메인 세션 확인): 코드 커밋 `e9b11f2`에서 `clean build` 1,323건 통과. 그 뒤 `src` 변경 없음.

# 검토 대상
위 코드와 테스트, 문서.

# 내 생각과 자신 없는 점
코드를 읽은 판단이다.
1. `findPairs`는 지난 행만 상대로 쌓고 자신은 비교 뒤에 넣으므로 자기 자신과 엮이지 않고 한 쌍은 한 번만 잡힌다. 유형 묶음(`sameDay`, `nextDays`)의 키도 겹치지 않는다. 거래 조회는 회원 조건이 있다.
2. `check`의 쌍 번호는 `asked`를 만드는 순서와 마지막 루프의 `number += row.asked()`가 같은 순서라 네 번의 호출에 걸쳐 맞는다.
3. 권장으로 적을 생각: `ColumnSample.of`는 행을 15개로 제한하지만 열 수를 제한하지 않는다. 칸은 100자까지다. xlsx는 16,384열, CSV는 열 상한이 없다. 그래서 한 줄에 칸이 수십만 개인 5MB CSV를 올리면 수 MB짜리 프롬프트를 AI로 보낸다. OpenAI에서는 비용, 로컬에서는 거절(업로드 실패와 환불)이다.
4. 확신이 없는 것: 다른 양식에서 온 후보의 메모와 결제수단은 열 찾기와 가게 이름 추천에서는 숫자를 9로 가려 보내지만, 중복 확인(`DuplicateChecker.Side.of`)에서는 가리지 않고 보낸다. 메모나 결제수단 열에 계좌·카드·승인번호가 있으면 그대로 나간다. 규칙 8은 앞쪽 15행만 가리라고 적고, 요구사항은 "중복 확인에 필요한 거래 정보"가 AI로 간다고 적어 위반은 아니라고 본다. 권장으로 적을지 고민 중이다.
5. 테스트 보완 커밋 `d9605a9`, `0d7f228`은 단언을 약하게 하지 않았다고 본다. 뒤의 것은 `containsOnly`를 `allMatch`로 바꿨는데, 바로 앞 단언이 표시된 행 번호를 정확히 확인한다.

# 질문
1. 1, 2를 뒤집는 입력(같은 행 번호, 빈 유형, 40쌍 경계에 걸친 행, 3건 초과 상대, 하루 경계)이 있는가?
2. AI의 답이 잘못됐을 때(번호 중복, 범위 밖, null, 목록 없음, 열 문자 이상) 틀린 행에 값이 붙거나 예외로 전체가 실패하는 경로가 있는가? 테스트가 없는 것은 무엇인가?
3. 3번의 심각도는 권장이 맞는가? 4번은 문서의 어느 문장과 어긋나는가, 아니면 어긋나지 않는가?
4. 파일 이름, 파일 내용, 후보, AI 응답이 로그나 예외 메시지에 남는 경로가 있는가(Hibernate·Spring·스케줄러가 남기는 로그 포함)?
5. 5번의 두 커밋(`git show d9605a9`, `git show 0d7f228`)에서 단언이 약해진 곳이 있는가?
6. 기준 문서끼리, 또는 문서와 코드가 어긋나는 문장이 있는가? 파일과 줄로 알려 달라. PM 보고(`docs/reports/pm/2026-12-29-upload.md`)의 갱신 전 표시는 빼도 된다.

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. 확인하지 못한 것은 추정이라고 적는다
한글 파일은 UTF-8로 읽는다. 읽지 못한 파일이 있으면 추측하지 말고 unverified에 적는다
