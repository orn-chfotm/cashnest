# 목적
CashNest 파일 업로드 1차(서버) 최종본의 코드 리뷰에서 '파일 보안과 메모리'의 내 지적이 맞는지, 놓친 결함이 있는지 확인한다. 답은 Reviewer(나)의 판정 전에 근거를 검증하는 데 쓴다. 방어 목적의 리뷰다.

# 배경
- 저장소는 현재 폴더, 브랜치 `develop-upload`, 커밋 `2da7e8eb34463add8a6194b18956fbdc817f4cec`. 비교 기준은 `git diff develop...2da7e8e`.
- 파일 읽기는 접수 요청 스레드에서 하고, 회원의 진행 중 업로드나 사용량을 확인하기 전에 끝낸다(`UploadReceiver.receive`).
- 실측 기준 힙은 PL이 쓴 최대 512MB다. 배포 힙은 정해져 있지 않다.

# 이미 정해진 것
사용자 결정이라 결함으로 보지 않는다: 엑셀 읽기는 서버 전체 1건(설정값), 10초 대기 뒤 503 `UPLOAD_QUEUE_FULL`. 압축을 푼 항목 하나의 상한 50MB. 사진 10MB·1억 화소. csv와 사진은 동시 읽기를 제한하지 않는다(PL 보고 7절에 재지 않았다고 적혀 있다).

# 근거
- 기준: `cashnest-backend/docs/upload/01-upload-processing.md` 규칙 6·7(114~133행), `docs/reports/pm/2026-12-29-upload.md` 수용 기준 F5("압축 폭탄, 외부 참조, 지나치게 큰 사진으로 서버가 멈추거나 파일이 새지 않는다")
- 코드(`cashnest-backend/src/main/java/com/cashnest/upload/file/`): `XlsxReadGate.java`, `UploadFileReader.java`, `XlsxRowReader.java`, `SheetRows.java`, `SheetRow.java`, `CsvRowReader.java`, `ReceiptImageReader.java`
- 테스트(`cashnest-backend/src/test/java/com/cashnest/upload/file/`): `UploadFileReaderSecurityTest.java`, `UploadFileReaderImageTest.java`, `XlsxReadGateTest.java`, `UploadFileReaderXlsxGateTest.java`
- POI 6.0.1 소스 jar: `C:/Users/EM_NB143/.gradle/caches/modules-2/files-2.1/org.apache.poi/poi-ooxml/6.0.1/7c6574950b053243d88d07b31afbbb70d3318f87/poi-ooxml-6.0.1-sources.jar`
- 내가 실행한 측정(확인한 사실). 컴파일된 최종본 클래스를 JDK 21.0.10, `-Xmx512m`, 가상 데이터로 불렀다. 코드는 `docs/reports/review/codex/upload/XlsxLimitProbe.java`, `ReadLimitProbe.java`, `PhotoPairProbe.java`다. 같은 PC에서 다른 작업이 함께 돌아 시간은 부풀었을 수 있다. 각 1회다.

| 입력 | 파일 크기 | 결과 | 시간 | 힙 최고 |
|---|---|---|---|---|
| `xl/styles.xml`에 `<font>` 200만 개(약 46MB, 50MB 안쪽) | 609KB | **`OutOfMemoryError`** | 34.6초 | 511MB(Old Gen) |
| 같은 모양 50만 개 | 153KB | 읽음 | 9.8초 | 191MB |
| 시트와 관계없는 48MB 항목 4개 | 2.6MB | 읽음 | 5.7초 | 483MB |
| 같은 항목 6개 | 3.9MB | 읽음 | 6.8초 | 484MB |
| 마지막 열(XFD)에 공백 한 칸만 있는 행 2만 개 | 17KB | 0행 | 33.8초 | 13MB |
| 같은 행 10만 개 | 79KB | 0행 | **160.6초** | 27MB |
| 같은 행 60만 개 | 약 470KB(계산) | 200초에 강제 종료(끝나지 않음) | - | - |
| XFD에 값이 있는 행 1,001개 | 2KB | 1,001행 | 5.8초 | 결과가 약 70MB를 계속 차지 |
| PNG 50,000,000×2(1억 화소) | 285KB | `IIOException` | 5.5~6.0초 | 473~495MB(최대 힙 450MB에서는 329MB) |
| PNG 10,000×10,000 | 285KB | 읽음 | 2.6초 | 38MB |
| 위 가로로 긴 PNG 2개 동시 | - | 둘 다 `IIOException`, `OutOfMemoryError` 없음 | - | - |

# 검토 대상
위 코드와 측정 결과.

# 내 생각과 자신 없는 점
1. **필수**: `XlsxRowReader.java:50`의 `reader.getStylesTable()`이 styles.xml 전체를 XmlBeans 객체로 올린다. 항목 상한 50MB 안쪽의 609KB 파일 하나로 최대 힙 512MB에서 `OutOfMemoryError`가 난다. 동시 읽기를 1로 막아도 소용없다. 이때 같은 JVM의 다른 요청과 처리 중 업로드도 실패할 수 있다. 고칠 방향: 스타일은 셀의 서식 번호와 사용자 서식만 필요하므로 SAX로 읽거나, 스타일 항목에 훨씬 작은 상한을 둔다.
2. **필수**: `XlsxRowReader.java:175~183`이 공백뿐인 셀도 그 열까지 빈 칸 16,384개를 채우고, `SheetRows.java:17`이 다시 모두 훑은 뒤 버린다. 버린 행은 1,000행 제한에 세지 않으므로 끝없이 되풀이된다. 79KB 파일 하나가 하나뿐인 읽기 자리를 160초 붙잡아, 그동안 모든 회원의 엑셀 업로드가 503이 된다. 고칠 방향: 공백뿐인 셀은 채우지 않고 건너뛰고(열 간격은 값이 있는 셀에서만 채움), 시트에서 읽는 행이나 셀의 전체 수에 상한을 둔다.
3. 권장: 항목 하나의 상한만 있고 합계 상한이 없다. POI가 `InputStream`으로 열면 모든 항목을 메모리에 푼다. 2.6MB 파일이 힙 483MB를 썼지만 `OutOfMemoryError`는 재현하지 못했다.
4. 권장: 사진은 화소 수만 막고 한 변의 길이를 막지 않는다. 가로로 매우 긴 PNG는 한 줄이 150MB라 정상 사진(38MB)의 열 배가 넘는 힙을 쓴다. JPEG의 한 변은 65,535가 최대이고 결과도 JPEG라 그보다 긴 사진은 어차피 저장에 실패한다. 한 변의 상한을 두면 된다.
5. 권장: 폭이 넓은 표의 결과(행마다 16,384칸)는 처리 순서를 기다리는 동안 메모리에 남는다. 2KB 파일이 약 70MB다. 대기 10건이면 수백 MB가 될 수 있다(계산).
6. `XlsxReadGate`는 자리를 얻은 경우에만 `finally`에서 돌려주고, 시간 초과나 인터럽트에서는 돌려주지 않는다. 결함이 없다고 본다. `OutOfMemoryError`에서도 돌려준다.

# 질문
1. 1과 2를 필수로 보는 것이 맞는가? 코드나 POI 소스에서 내 원인 설명이 틀린 곳이 있는가?
2. `getStylesTable()` 말고 항목 하나를 통째로 객체로 올리는 곳(`[Content_Types].xml`, 관계 파일, 테마, 공유 문자열)이 같은 문제를 일으키는가? 어떤 순서로 읽히는가?
3. 고칠 방향이 정상 파일을 깨뜨리는 경우(예: 수식만 있는 행, 공백 셀, 스타일이 많은 실제 은행 파일)가 있는가? 더 단순한 방법이 있는가?
4. `CsvRowReader`와 텍스트, JPEG(진행형 포함), EXIF 읽기에서 작은 입력으로 오래 걸리거나 메모리를 크게 쓰는 경로가 더 있는가?
5. 6번을 뒤집는 경우가 있는가?
6. 기존 보안 테스트가 위 문제를 잡지 못한 이유와, 추가해야 할 테스트는 무엇인가?

# 하지 말 것
파일을 고치지 않는다. .env와 비밀값을 읽지 않는다. 확인하지 못한 것은 추정이라고 적는다
한글 파일은 UTF-8로 읽는다. 읽지 못한 파일이 있으면 추측하지 말고 unverified에 적는다
