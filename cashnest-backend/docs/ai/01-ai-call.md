# AI 호출 (ai 패키지)

> ⚠ 검증 전: 실제 OpenAI 호출. 키가 생긴 뒤 수동으로 확인하고 결과를 남긴 다음 표기를 지운다.
> 확인함(ai-base, 2026-12-28): 모의 구현과 로컬 가짜 HTTP 서버는 자동 테스트로 확인했다. 실제 Ollama(0.40.26, `qwen3.5:4b`)는 텍스트, 이미지, 컨텍스트 초과, 연결할 수 없는 주소 4건을 수동으로 불러 확인했다([PL 보고](../../../docs/reports/pl/2026-12-28-ai-base.md) 9.1). 2026-12-31에는 macOS에서 `qwen3.5:4b`를 `/v1/chat/completions`로 직접 불러 확인했다. Ollama 0.40.26은 컨텍스트를 넘는 입력을 HTTP 400으로 거절했고, 컨텍스트 안의 입력에는 `json_schema`로 요청한 형식대로 답했다. 같은 컴퓨터의 0.31.1에서는 두 조건 모두 충족하지 못했다([PL 보고](../../../docs/reports/pl/2026-12-29-upload.md) 5.11절).
> `import`와 규칙에 무관한 코드는 생략했다(`// ...`). 클래스·메서드 이름은 예시이며 PL이 정한다.

관련 문서: [API 계약의 AI 공통 절](../../../docs/project/03-api-contract.md) · [아키텍처 §5](../../../docs/project/02-architecture.md) · [데이터 모델 ai_usages](../../../docs/project/04-data-model.md) · [예외 처리](../exception/03-handling.md)

## 핵심 규칙
1. 외부 AI 호출은 `ai` 패키지의 AI 클라이언트 interface로만 한다. `ai`는 다른 도메인(`ledger`, `category`, `statistics`, `user`)을 import하지 않고, 다른 도메인이 `ai`의 실행기를 가져다 쓴다. `global`도 `ai`를 import하지 않는다.
2. AI 클라이언트의 입력은 기능, 시스템 지시문, 사용자 텍스트, 이미지(바이트 + MIME 형식, 0개 이상), 결과 타입(record)이다. 회원 id·이메일·이름을 넣는 자리를 두지 않는다.
3. 기능 서비스는 실행기만 부른다. 실행기는 '차감 → 작업(AI 호출 1번 이상 + 결과 만들기) → 완성하지 못하면 취소' 순서를 한 곳에서 처리한다. 입력 검증(파일 형식·크기 등)은 실행기를 부르기 전에 끝낸다. 검증 실패는 차감하지 않는다. 결과 변환과 저장은 실행기에 넘기는 작업 안에 둔다. 저장은 AI 호출이 모두 끝난 뒤 작업의 마지막에 다른 Bean의 짧은 트랜잭션으로 한다. 실행기가 값을 돌려준 뒤에는 기능 서비스가 실패할 수 있는 일을 하지 않는다(그 뒤의 오류는 취소되지 않는다). 예외(upload): 요청이 끝난 뒤 처리하므로 접수 때 `AiUsageService.consume`으로 먼저 예약하고, 뒤에서는 `AiExecutor.executeReserved`로 AI만 부른다. 이 메서드는 차감도 취소도 하지 않고 AI 실패 변환과 로그만 `execute`와 같게 한다. 예약을 돌려주는 책임은 `upload`의 상태 변경에 있다([업로드 처리](../upload/01-upload-processing.md) 규칙 1). 다른 기능은 `execute`를 쓴다.
4. 실행기는 트랜잭션 밖에서 부른다. 차감과 취소는 다른 Bean의 메서드에서 각각 별도 트랜잭션(`REQUIRES_NEW`)으로 확정한다. AI 호출 동안 DB 트랜잭션·잠금을 잡지 않는다. 예외(upload): 뒤에서 처리한 결과의 취소는 `AiUsageService.cancelInCurrentTransaction`으로 한다. 상태 변경 트랜잭션에 참여해야(`Propagation.MANDATORY`) 둘이 함께 확정된다. 트랜잭션 밖에서 부르면 예외가 난다. `executeReserved`는 `execute`처럼 트랜잭션 밖에서 부른다.
5. 작업이 정상으로 끝나지 않으면 예외 종류와 관계없이 차감을 취소한다. AI 실패(시간 초과, 제공자 오류, 컨텍스트 초과, 잘린 응답, 거부, 응답 형식 오류, 빈 결과)는 503 `AI_UNAVAILABLE`로 바꾸고, 그 밖의 예외는 바꾸지 않고 그대로 던진다. 취소가 실패해도 원래 오류로 응답하고, 취소 실패는 기능과 예외 클래스 이름만 ERROR 한 줄로 남긴다. 작업이 던지는 예외 메시지에 AI 응답 원문을 넣지 않는다. 자동 재시도는 하지 않는다. 제공자가 429를 돌려줘도 503이다(429 `AI_USAGE_LIMIT_EXCEEDED`는 우리 한도에만 쓴다). 여러 번 부르는 작업에서 일부 호출이 실패해도 기능이 나머지로 정상 결과(200)를 만들기로 정했으면 완성한 것으로 보고 센다. 그렇게 할지는 기능 topic이 정한다. 실패해도 다른 방식(API ↔ 로컬 LLM)으로 자동 전환하지 않는다. upload는 503 대신 업로드 상태로 실패를 알린다. 추출이나 카테고리 추천에서 `executeReserved`가 `AI_UNAVAILABLE`을 던지면 `upload`가 잡아 `failure_code`로 바꾼다. 중복 확인에서 던지면 `upload`가 업로드를 `READY`로 바꾸고 `duplicate_check`에 `FAILED`를 기록하며, 템플릿만 예약을 돌려준다. 취소가 실패하면 상태 변경도 되돌아가므로 사용자 취소나 재시작 정리가 다시 처리한다.
6. 빈 결과는 '응답 본문이 없거나 공백' 또는 '구조화 타입으로 바꾼 결과가 null'만 뜻한다. 결과 안의 목록이 0건인 경우는 빈 결과가 아니며 정상·실패 판단은 기능 topic이 한다.
7. 로그는 실행기가 `execute`·`executeReserved` 호출마다 한 줄(INFO)로 기능, 결과(`SUCCESS`, `LIMIT_EXCEEDED`, `TIMEOUT`, `PROVIDER_ERROR`, `CONTEXT_EXCEEDED`, `TRUNCATED`, `FILTERED`, `INVALID_FORMAT`, `EMPTY`, `WORK_FAILED`(AI 실패가 아닌 작업 안의 오류)), 걸린 시간(ms)만 남긴다. 프롬프트, 응답 원문, 이미지, 키, 회원 id는 남기지 않는다. `OPENAI_LOG` 환경변수를 쓰지 않고 `com.openai`·`org.springframework.ai` 로그 수준을 DEBUG 이하로 내리지 않는다.
8. 모의 구현은 기능별 고정 예시를 돌려주고 입력을 분석하지 않는다. 예시는 기능 topic이 결과 타입마다 Bean 하나로 등록하고 파일 하나에 모은다(모의 구현은 기능과 결과 타입이 모두 맞는 예시를 고른다). 등록되지 않은 기능은 빈 결과와 같이 503이다.
9. 테스트는 AI 클라이언트 테스트 대역으로 응답(정상, 형식 오류, 시간 초과, 빈 결과, 잘린 응답, 거부)을 테스트마다 정한다. OpenAI·Ollama 구현은 로컬 가짜 HTTP 서버로 확인한다([BE 테스트](../test/01-test.md)).
10. AI 클라이언트 구현은 실패를 `ai` 패키지 내부 예외 `AiCallException`(실패 종류 enum만 가짐, 원래 예외의 메시지를 담지 않음)으로 실행기에 알린다. 이 예외는 실행기가 잡아 503으로 바꾸므로 응답·핸들러로 나가지 않는다. 도메인에 예외 클래스를 두지 않는 BE 구조 §2의 예외다.
11. OpenAI 형식의 구현(OpenAI, Ollama)은 본문을 쓰기 전에 종료 사유를 검사한다. HTTP 200이어도 `ChatGenerationMetadata.getFinishReasonCategory()`가 `COMPLETED`일 때만 본문을 쓴다. 검사 순서: 결과 없음 → `EMPTY`, `TRUNCATED` → `TRUNCATED`, `FILTERED`(내용 필터, 모델의 refusal) → `FILTERED`, 그 밖(`TOOL_CALL`, `OTHER`, `UNSPECIFIED`) → `INVALID_FORMAT`, 본문이 공백 → `EMPTY`, 구조화 변환 실패 → `INVALID_FORMAT`. 거부는 본문이 비어 있으므로 종료 사유를 본문보다 먼저 본다. 제공자 오류의 `code()`가 `context_length_exceeded`면 `CONTEXT_EXCEEDED`, 아니면 `PROVIDER_ERROR`다(이 값은 ⚠ 검증 전. 값이 달라도 취소와 503은 같고 로그 종류만 달라진다). `TOOL_CALL`의 처리는 ai-chat topic이 정한다. Ollama는 오류 `code`가 null이라 컨텍스트 초과도 `PROVIDER_ERROR`로 남는다. 취소와 503은 같다. 오류 메시지 문자열로 종류를 추측하지 않는다.
12. 구현은 `ai/client/` 아래 방식별 폴더로 나눈다. 의존은 `api`·`local` → `openaicompat` → 공통 interface 한 방향이고, 방식끼리는 서로 import하지 않는다. 기능 서비스와 실행기는 공통 interface만 쓴다. 모의 예시 등록(`mock`의 interface)만 예외로 기능 topic이 구현한다.
   - `openaicompat`: 요청 만들기, 재전송 차단(`maxRetries(0)`과 HTTP client의 재전송 차단), 종료 사유 검사, 실패 분류, 구조화 변환. 두 방식에 똑같이 적용하며 방식별로 다시 만들지 않는다. `com.openai`·`okhttp3`·`org.springframework.ai`는 이 폴더에서만 import한다.
   - `api`: OpenAI 설정값과 키 검사. `local`: Ollama 설정값, 주소 검사, 자리표시 키, `reasoningEffort` `none`, HTTP 프록시 사용 안 함(`Proxy.NO_PROXY`. JVM에 HTTP 프록시 설정이 있어도 요청이 그 프록시로 가지 않는다). 남는 조건: JVM 옵션으로 `socksProxyHost`를 주고 `socksNonProxyHosts`를 빈 값으로 두면 로컬 주소도 SOCKS 프록시로 갈 수 있다(소스로만 확인, ⚠ 검증 전). 두 옵션을 함께 쓰지 않는다. 방식마다 다른 값만 `openaicompat`에 넘긴다.
   - 제공자 추가: OpenAI와 같은 형식이면 `api`나 `local`에 설정과 Bean 등록을 더한다. 형식이 다르면 새 폴더에 `AiClient` 구현을 더한다. 둘 다 `provider` enum 값과 설정 블록을 함께 더하고 기능 코드는 바꾸지 않는다.
13. 로컬 LLM(`ollama`)은 기동할 때 연결이나 모델을 검사하지 않는다. AI와 관계없는 기능까지 멈추지 않게 하고, Ollama를 나중에 켜도 BE를 다시 시작하지 않게 하기 위해서다. 연결 실패와 모델 없음(404)은 호출할 때 `PROVIDER_ERROR`이며 차감을 취소하고 503이다(업로드는 규칙 5의 예외를 따른다). 실제 OpenAI 키를 Ollama로 보내지 않도록 자리표시 키와 주소를 항상 넣는다. BE는 `num_ctx`를 요청에 넣지 않는다. 실제 컨텍스트 크기는 Ollama 서버가 모델을 올릴 때 정하며, 실행 중인 모델의 값은 `/api/ps`의 `context_length`에서 확인한다. `qwen3.5:4b`의 컨텍스트 크기는 Windows에서 4,096 token이었다(2026-12-28). 다른 프로젝트와 함께 쓰는 macOS의 Ollama 0.40.26에서는 같은 날에도 32,768 token과 4,096 token을 모두 확인했다(2026-12-31). 값이 달라진 원인은 확인하지 못했다. `qwen3.5:4b`의 모델 정보에 표시된 최대 컨텍스트는 262,144 token이다. 컨텍스트 초과를 HTTP 400으로 거절하는 환경에서는 BE가 해당 호출을 실패로 처리한다. 일반 AI 요청은 503 `AI_UNAVAILABLE`로 응답한다. 업로드는 추출이나 카테고리 추천이 실패하면 `FAILED`가 되고 `failureCode`는 `AI_UNAVAILABLE`이다. 중복 확인만 실패하면 `READY`가 되고 `duplicateCheck`는 `FAILED`다(규칙 5). 같은 입력도 실제 컨텍스트 크기에 따라 처리되거나 거절될 수 있다. 업로드할 때 AI에 보낸 요청의 입력 token 수는 가상 엑셀 파일 5개로만 쟀다(2026-12-31, macOS의 Ollama 0.40.26, `qwen3.5:4b`, 측정 중 컨텍스트 32,768 token, [PL 보고](../../../docs/reports/pl/2026-12-29-upload.md) 5.12절). AI 요청 30건의 입력 token 수는 열 찾기 6건이 554~596 token, 카테고리 추천 12건이 255~303 token, 중복 확인 12건이 316~332 token이었다. 파일마다 후보는 5~8건이었고 중복 확인은 한 번에 한 쌍씩 요청했다. 이번 측정 기록에는 출력 token 수가 없고 컨텍스트가 4,096 token인 환경에서 같은 요청이 처리되는지도 확인하지 않았다. 열이 많은 파일의 열 찾기, 가게 이름 40개의 카테고리 추천, 중복 10쌍 확인, 텍스트 10줄과 사진 추출에 필요한 입력 token 수는 재지 않았다(⚠ 검증 전). 실제 Ollama로 측정할 때는 컴퓨터, Ollama 버전, 모델과 함께 측정 직전과 직후의 `context_length`와 확인 시각을 기록한다. 대상 모델이 올라와 있지 않아 값을 확인할 수 없으면 그 사실을 적는다. 로컬 LLM은 다음 두 조건을 모두 확인한 환경에서만 쓴다. ① 컨텍스트를 넘는 입력을 HTTP 400으로 거절한다. ② 컨텍스트 안의 입력에 `json_schema`로 요청한 형식대로 답한다. 이 프로젝트에서 두 조건을 모두 충족한 것으로 확인한 조합은 Ollama 0.40.26과 `qwen3.5:4b`뿐이다(Windows 2026-12-28, macOS 2026-12-31). macOS의 Ollama 0.31.1은 같은 모델에서 컨텍스트를 넘는 입력에도 HTTP 200으로 답했고, 요청한 형식도 지키지 않았다. 처리한 입력의 token 수와 답의 내용으로 보아 입력 앞부분이 잘린 것으로 추정한다. 0.31.1과 0.40.26 사이의 버전과 0.40.26 이후 버전은 확인하지 않았다. 모델, Ollama 버전, 컴퓨터 중 하나라도 바뀌면 사용 전에 가상 데이터로 두 조건을 다시 확인한다. `/api/ps`에서 대상 모델의 `context_length`를 확인하고 `/v1/chat/completions`에 그보다 긴 입력을 보내 HTTP 400과 컨텍스트 초과를 뜻하는 오류 내용을 확인한다. 짧은 입력에는 응답 본문이 요청한 스키마에 맞는지 확인한다. 입력을 오류 없이 자르는 조합은 일부만 읽은 결과가 정상으로 보이므로 쓰지 않는다(아키텍처 §9 #12).

## 규칙 1~2. interface와 입력

✅ 올바른 예
```java
// ai/client/AiClient.java
public interface AiClient {

    <T> T call(AiRequest<T> request);
}

// ai/client/AiRequest.java: 회원 식별 정보 필드가 없다
public record AiRequest<T>(AiFeature feature, String systemPrompt, String userText,
                           List<AiImage> images, Class<T> resultType) {
}

public record AiImage(byte[] bytes, String mimeType) {
}
```

❌ 금지 예
```java
// ❌ 회원 정보를 넘길 자리가 있다: 프롬프트에 식별 정보가 들어갈 수 있다
public record AiRequest<T>(Long userId, String email, String userText, Class<T> resultType) {
}
```

## 규칙 3~5. 실행기

✅ 올바른 예
```java
// ai/service/AiExecutor.java (트랜잭션 없음. 로그는 생략)
public <T> T execute(Long userId, AiFeature feature, Function<AiClient, T> work) {
    AiUsageTicket ticket = aiUsageService.consume(userId, feature); // REQUIRES_NEW, 한도 도달이면 429
    boolean completed = false;
    try {
        T result = work.apply(aiClient);                            // AI 호출 1번 이상 + 변환 + 마지막에 저장
        completed = true;
        return result;
    } catch (AiCallException e) {
        throw new ApplicationException(AiExceptionCode.AI_UNAVAILABLE);
    } finally {
        if (!completed) {
            cancelQuietly(ticket);                                  // 모든 실패에서 취소. 취소 실패가 원래 오류를 덮지 않는다
        }
    }
}
```
```java
// ai/service/AiExecutor.java: 이미 예약한 작업의 AI 호출. upload만 쓴다
public <T> T executeReserved(AiFeature feature, Function<AiClient, T> work) {
    try {
        return work.apply(aiClient);          // 로그는 생략
    } catch (AiCallException e) {
        throw new ApplicationException(AiExceptionCode.AI_UNAVAILABLE);
    }
}

// ai/service/AiUsageService.java: 바깥 트랜잭션과 함께 확정되는 취소. upload만 쓴다
@Transactional(propagation = Propagation.MANDATORY)
public void cancelInCurrentTransaction(AiUsageTicket ticket) {
    aiUsageQueryRepository.decrementAboveZero(ticket.userId(), ticket.feature(), ticket.periodStart());
}
```

❌ 금지 예
```java
// ❌ 트랜잭션 안에서 AI 호출: 응답을 기다리는 동안 사용량 행 잠금과 DB 연결을 잡는다
@Transactional
public ScanResult scan(Long userId, MultipartFile file) {
    aiUsageRepository.increment(userId, AiFeature.UPLOAD_SCAN);
    return aiClient.call(request);
}
```
```java
// ❌ 실행기 밖에서 저장: 저장에 실패하면 사용자는 결과를 못 받았는데 사용량 1회가 남는다
ReportResult result = aiExecutor.execute(userId, AiFeature.REPORT, client -> client.call(request));
reportWriter.save(userId, result);
```

## 규칙 7. 로그

✅ 올바른 예
```java
log.info("ai call feature={} result={} elapsedMs={}", feature, result, elapsedMs);
```

❌ 금지 예
```java
// ❌ 프롬프트와 응답 원문을 남김
log.info("prompt={} response={}", request.userText(), responseText);
```
