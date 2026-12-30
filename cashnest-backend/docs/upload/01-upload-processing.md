# 업로드 처리 (upload 패키지)

> 확인함(upload PL 1차, 2026-12-29, 가상 데이터, [PL 보고](../../../docs/reports/pl/2026-12-29-upload.md) 5절): 강제 종료와 정상 종료(JMX) 뒤의 재시작 정리와 사용량 환불, 1,000건 저장 시간, 실제 Ollama에서 중복 10쌍씩 4번(2026-12-30, 5.6절)과 다른 양식의 열 찾기, 텍스트 10줄씩 보내기의 시간과 정확도(긴 줄 포함), 고친 카테고리 추천 지시문(은행 내역 14/14), 유형이 빈 거래의 중복 판단(2026-12-30, 5.5절, 카드 내역 24행 2회 모두 24/24).
> ⚠ 검증 전: 실제 OpenAI, 운영 환경의 SIGTERM, 실제 은행·카드사 파일. 확인하고 결과를 남긴 항목만 이 줄에서 지운다.
> `import`와 규칙에 무관한 코드는 생략했다(`// ...`). 클래스·메서드 이름은 예시이며 PL이 정한다.

관련 문서: [API 계약 §8](../../../docs/project/03-api-contract.md) · [데이터 모델 §8](../../../docs/project/04-data-model.md) · [AI 호출](../ai/01-ai-call.md) · [예외 처리](../exception/03-handling.md)

## 핵심 규칙
1. 진행 중(`QUEUED`, `PROCESSING`)에서 벗어나는 변경은 한 Bean에 모은다. 조건부 UPDATE나 DELETE로 1행이 바뀐 경우에만 같은 트랜잭션에서 예약을 돌려준다.
2. 실행기는 `upload`의 Bean 하나가 JDK `ThreadPoolExecutor`를 안에 갖고 관리한다. `@Async`와 Boot 기본 실행기를 쓰지 않는다.
3. 취소는 DB를 먼저 확정하고, 그다음 실행기의 대기 목록에서 그 작업을 뺀다.
4. 작업 스레드는 AI를 부르기 전마다 업로드가 아직 진행 중인지 확인하고, 아니면 멈춘다. AI 호출 동안 트랜잭션을 잡지 않는다.
5. 재시작 정리는 웹 요청을 받기 전에 한다.
6. 원본은 메모리에서만 다룬다. 파일 읽기와 사진 줄이기는 접수 요청 안에서 끝낸다.
7. 파일은 믿지 않는다. 크기, 행 수, 화소 수를 읽기 전이나 읽는 도중에 막는다.
8. AI가 준 값은 모두 다시 검사한다.
9. 파일 이름, 파일 내용, 후보, AI 응답을 로그와 예외 메시지에 넣지 않는다. 로그에는 업로드 id, 종류, 상태만 쓴다. 파일을 읽다 난 예외는 메시지에 내용이 섞일 수 있으므로 cause로 넘기지 않고 클래스 이름만 남긴다([예외 구조](../exception/01-hierarchy.md) 규칙 3의 예외).

---

## 규칙 1. 상태를 먼저 바꾼 쪽만 사용량을 돌려준다

✅ 올바른 예
```java
// upload/service/UploadTransitions.java
@Transactional
public boolean cancel(Long userId, Long uploadId) {
    Optional<LocalDate> reserved = uploadQueryRepository.findUsagePeriodStart(userId, uploadId); // 접수 뒤 바뀌지 않는 값
    if (uploadQueryRepository.deleteActive(userId, uploadId) != 1) {   // WHERE status IN (QUEUED, PROCESSING)
        return false;                                                  // 완성이나 다른 취소가 먼저 기록됐다
    }
    reserved.ifPresent(day -> aiUsageService.cancelInCurrentTransaction(
            new AiUsageTicket(userId, AiFeature.UPLOAD_SCAN, day)));
    return true;
}
```

❌ 금지 예
```java
// ❌ 상태를 읽고 판단: 읽은 뒤 완성되면 결과가 지워지고 사용량도 돌아간다
if (upload.getStatus() == UploadStatus.PROCESSING) {
    uploadRepository.delete(upload);
    aiUsageService.cancel(ticket);   // 별도 트랜잭션: 사이에 서버가 꺼지면 1회가 남는다
}
```
- 완성, 실패, 템플릿의 중복 확인 실패, 접수 되돌리기, 재시작 정리도 같은 모양이다. 전체 표는 데이터 모델 §8에 있다.
- 벌크 변경 뒤에는 영속성 컨텍스트가 비워진다([Repository 규칙 8](../persistence/01-repository.md)).
- 작업에서 어떤 예외나 Error가 나도 마지막에 실패로 바꾼다. AI 실패는 `AI_UNAVAILABLE`, 열을 찾지 못하면 `COLUMNS_NOT_RECOGNIZED`, 그 밖은 `PROCESSING_ERROR`다. 이 변경까지 실패하면 ERROR 한 줄만 남긴다. 사용자가 취소하거나 재시작 때 정리된다.

## 규칙 2~3. 실행기와 대기 자리

- 설정: `cashnest.upload.concurrency`(기본 1), `cashnest.upload.queue-capacity`(기본 10). `cashnest.upload.xlsx-read-concurrency`(기본 1)는 엑셀을 동시에 읽는 수다. 셋 다 1 이상만 허용하고, 1보다 작으면 기동에 실패한다. OpenAI를 쓸 때는 concurrency를 2~3으로 올릴 수 있다.
- 접수한 순서대로 처리한다(FIFO). 작업 객체는 업로드 id와 이미 읽어 둔 입력(줄인 사진, 읽은 행)을 가진다. `MultipartFile`은 넘기지 않는다.
- Spring의 `ThreadPoolTaskExecutor` Bean 대신 JDK 클래스를 쓰는 이유: 대기 목록의 작업이 우리 객체 그대로여야 id로 찾아 뺄 수 있다. 실행기 Bean을 등록하면 Boot의 기본 실행기 설정이 빠질 수 있는데, 이를 피한다.

✅ 올바른 예
```java
// upload/service/UploadQueue.java
record UploadJob(Long uploadId, Runnable work) implements Runnable {
    @Override
    public void run() {
        work.run();
    }
}

/** 자리가 없으면 false. */
public boolean offer(UploadJob job) {
    try {
        executor.execute(job);   // submit이 아니다: submit은 작업을 FutureTask로 감싸 id로 찾을 수 없다
        return true;
    } catch (RejectedExecutionException e) {
        return false;
    }
}

/** 기다리는 작업을 빼서 자리를 바로 비운다. 이미 시작했으면 아무 일도 하지 않는다. */
public void remove(Long uploadId) {
    executor.getQueue().removeIf(task -> task instanceof UploadJob job && job.uploadId().equals(uploadId));
}
```
```java
// 취소: 커밋이 끝난 뒤 대기 목록에서 뺀다 (이 메서드에는 트랜잭션이 없다)
if (uploadTransitions.cancel(userId, uploadId)) {
    uploadQueue.remove(uploadId);
}
```
- 빼기 직전에 작업 스레드가 그 작업을 꺼냈어도 안전하다. 시작할 때 `QUEUED → PROCESSING` 변경이 0행이라 AI를 부르지 않고 끝난다.
- 처리 중에 취소하면 이미 보낸 AI 호출은 끝까지 둔다(최대 5분). 그 스레드는 호출이 끝나야 다음 작업을 시작한다. 스레드 중단으로 호출을 끊는 방법에 의존하지 않는다(미확인).
- 종료: 스레드는 daemon으로 만들고, Bean을 닫을 때 `shutdownNow()`를 부른다. 실행기가 닫히는 중이면 작업은 상태를 바꾸지 않고 끝낸다. 남은 행은 다음 기동의 정리가 `SERVER_STOPPED`로 바꾸고 돌려준다.

❌ 금지 예
```java
// ❌ DB만 지우고 대기 목록은 그대로: 접수와 취소를 되풀이하면 빈 작업이 자리 10개를 모두 차지한다
uploadTransitions.cancel(userId, uploadId);
```

## 규칙 4. 처리 순서
1. `QUEUED → PROCESSING`. 0행이면 끝낸다.
2. 추출: 사진 1번, 텍스트 10줄씩 최대 4번, 다른 양식은 열 뜻 1번. 텍스트는 한 번이라도 실패하면 전체가 실패다.
3. 카테고리 추천: 사진과 텍스트는 추출과 함께 받는다. 다른 양식은 많이 나온 가게 이름 40개까지 1번 묻는다. 이 호출이 실패하면 전체가 실패다.
4. 중복 확인: 비교할 쌍을 추리고 10쌍씩 최대 4번 묻는다. 금액이 같고 날짜가 하루 안쪽이어야 하며, 둘 다 유형이 있으면 유형도 같아야 한다. 어느 한쪽의 유형이 비어 있으면 유형은 따지지 않는다. 쌍은 파일의 행 순서, 같은 행에서는 날짜가 가까운 순서로 고른다. 호출이 하나라도 실패하면 받은 판단을 모두 버리고 `duplicate_check`를 `FAILED`로 둔다. 업로드는 실패시키지 않는다.
5. 한 번의 짧은 트랜잭션으로 `READY`와 후보를 저장한다.
- AI 호출마다 `AiExecutor.executeReserved`를 따로 부르고, 부르기 전에 진행 중인지 확인한다.
- 템플릿은 접수할 때 쌍을 추린다. 쌍이 없으면 예약 없이 바로 `READY`다. 뒤에서는 그 쌍으로 4만 한다.
- 처리 전체의 시간 상한은 두지 않는다.

## 규칙 5. 재시작과 만료
- 재시작 정리는 `SmartInitializingSingleton`에서 한다. 웹 서버가 요청을 받기 전에 불리므로 방금 접수한 업로드를 실패로 바꾸지 않는다. `ApplicationRunner`는 웹 서버가 열린 뒤에 실행되므로 쓰지 않는다. 업로드마다 트랜잭션을 나누고, 하나가 실패해도 나머지를 계속하며 기동을 멈추지 않는다.
- 만료 삭제는 `@Scheduled`로 1시간마다, 기동 직후 1번 실행한다. `@EnableScheduling`은 `upload`의 설정 클래스에 둔다.

## 규칙 6~7. 파일 읽기

공통
- `spring.servlet.multipart.file-size-threshold`를 요청 최대 크기와 같게 둔다. 기본값 0은 작은 파일도 디스크에 임시 파일로 만든다. 접수에서 `byte[]`로 꺼내 쓰고 요청이 끝나면 버린다.
- 종류는 확장자로 고르고 내용의 앞부분으로 확인한다(jpg `FF D8 FF`, png 서명, xlsx는 zip). csv와 txt에 NUL 문자가 있으면 거절한다.
- 글자는 UTF-8로 엄격하게 풀어 보고(BOM은 지움) 실패하면 CP949(`x-windows-949`)로 푼다. 그것도 실패하면 400이다.

엑셀·CSV (Apache POI, Commons CSV)
- POI의 스트리밍 읽기를 쓴다. `XSSFWorkbook`으로 전체를 올리지 않는다(5MB 안쪽 파일이 약 350MB를 썼다). 첫 시트만 읽고 행 수 제한을 넘는 순간 멈춘다.
- 수식은 저장된 값만 읽는다. `FormulaEvaluator`를 쓰지 않는다. 저장된 값이 없으면 오류 행이다.
- 압축을 푼 항목 하나의 크기 상한(`ZipSecureFile.setMaxEntrySize`)은 50MB다. 상한에 가까운 2.9MB 파일은 10.4초와 힙 최고 257MB를 썼고, 상한을 넘으면 0.5초 안에 400이었다(2026-12-29, 최대 힙 512MB, 가상 데이터, 각 1회). 외부 참조와 압축 폭탄은 POI 기본값이 거절하며 그 기본값을 풀지 않는다.
- xlsx는 서버 전체에서 동시에 읽는 수를 `cashnest.upload.xlsx-read-concurrency`(기본 1)로 제한한다. 제한이 없을 때 큰 파일 3개가 겹치자 최대 힙 512MB에서 메모리가 모자라 모두 실패했다. 값을 올리려면 최대 힙을 함께 늘리고 큰 파일을 겹쳐 올려 확인한다(2 이상은 재지 않았다). 크기와 형식을 확인한 뒤 차례를 최대 10초(상수) 기다리고, 차례가 오지 않으면 `UPLOAD_QUEUE_FULL`이다. 차례는 읽기에 실패해도 반드시 돌려준다(`finally`). 기다리는 동안 DB 트랜잭션을 잡지 않는다. BE 1대가 전제라 JVM 안의 `Semaphore`로 충분하다. csv는 대상이 아니다. 기본값 1에서 상한에 가까운 엑셀 3개를 겹쳐 올렸을 때 힙 최고 402~480MB, 접수는 가장 늦은 것이 4.4~6.4초였다(2026-12-29, 가상 데이터).
- 파싱 중의 모든 `RuntimeException`과 `IOException`을 400 `UPLOAD_FILE_UNREADABLE`로 바꾼다.
- 날짜로 읽는 것: 엑셀의 날짜 셀, `2026-12-01`, `2026.12.01`, `2026/12/01`, `20261201`, 뒤에 시각이 붙은 것(시각은 버림). 연도가 없는 날짜는 오류다. 금액: 정수, 천 단위 쉼표, 앞뒤의 `원`·`₩`. 소수는 오류다. 음수는 템플릿에서는 오류다. 다른 양식에서 유형 열이 없으면 AI가 열과 함께 준 기준(출금 열과 입금 열, 부호, 모두 지출)으로 유형을 정하고, 정할 수 없으면 비워 둔다.
- `org.apache.poi`와 `org.apache.commons.csv`는 `upload`에서만 import한다.
- 템플릿은 미리 만든 xlsx를 `src/main/resources/upload/`에 두고 그대로 보낸다. 만드는 코드는 두지 않는다.

사진 (JDK `ImageIO`)
- 픽셀을 읽기 전에 가로×세로를 확인하고 1억 화소를 넘으면 400이다.
- 줄이며 읽고, JPEG의 회전값(EXIF)을 적용하고, 전체 약 110만 화소로 줄인 JPEG로 다시 저장한다. 긴 변이 아니라 전체 화소를 기준으로 한다(세로로 긴 영수증의 글자를 지키기 위해서다). 다시 저장하면 위치 정보가 없어진다. 화소 수는 PL 1차 실측으로 조정할 수 있다.
- `ImageIO`에는 메모리 스트림(`MemoryCacheImageInputStream`)을 준다. 디스크 캐시를 쓰지 않는다.

✅ 올바른 예
```java
byte[] original = file.getBytes();                       // 요청 스레드에서 꺼낸다
ReceiptImage image = receiptImageReader.shrink(original); // 이것만 작업에 넘긴다
```

❌ 금지 예
```java
// ❌ MultipartFile을 작업 스레드에 넘김: 요청이 끝나면 지워져 NoSuchFileException이 난다
uploadQueue.offer(new UploadJob(id, () -> process(file)));
```

## 규칙 8. AI에 보내는 것과 받은 것
- 다른 양식의 앞쪽 최대 15행은 모든 숫자(0~9, 전각 숫자 포함)를 9로 바꿔 보낸다. 칸마다 열 문자(`A=이용일`)를 붙이고 열 문자로 답을 받는다. 열 번호로 물으면 로컬 모델이 틀렸다.
- 성명·고객명·예금주처럼 이름을 뜻하는 말 옆의 값은 가린다. 다 가리지는 못하므로 화면에서 미리 알린다.
- AI가 고른 열은 BE가 실제 값으로 확인한다. 날짜 열과 금액 열에서 비어 있지 않은 값의 절반 넘게 읽히지 않으면 `COLUMNS_NOT_RECOGNIZED`다. 절반이라는 기준은 시작값이다.
- 카테고리는 이름으로 보내고 이름으로 받는다. 추천 지시문에는 유형 코드(`EXPENSE`, `INCOME`)가 아니라 목록 안의 이름을 쓰라고 적는다. 적지 않으면 로컬 모델이 유형 코드로 답해 추천이 모두 비었다. 같은 유형의 내 카테고리와 이름이 정확히 같을 때만 쓰고, 여럿이면 정렬 순서 첫 번째다. 목록에 없으면 버린다. 카테고리 id와 거래 id는 AI에 보내지 않는다.
- 날짜·금액·유형은 거래 입력 규칙으로 다시 검사한다. 줄 번호와 쌍 번호가 보낸 범위 밖이거나 겹치면 버린다. AI가 답하지 않은 쌍은 확인하지 못한 것으로 둔다.
- 중복을 물을 때 유형이 빈 거래는 유형을 모른다고 드러내 보낸다. 지시문에 '두 거래의 유형이 같다'고 적지 않는다. 유형을 모른다는 것만으로 중복이라고 하거나 아니라고 하지 않게 한다.
- 중복 이유는 200자로 자른다.

## 저장
- `ledger`에 여러 건을 저장하는 서비스 메서드를 두고 `upload`가 부른다. 카테고리는 한 번에 조회해 행마다 조회하지 않는다. 태그는 다루지 않는다.
- 카테고리 오류는 잘못된 행을 모두 모아 details에 `items[<위치>].categoryId`로 넣는다([예외 처리](../exception/03-handling.md)).
- 1,000건 저장은 30초 안에 끝나야 한다. 실제 PostgreSQL에서 2.8~4.4초였다(2026-12-29, 가상 데이터).
