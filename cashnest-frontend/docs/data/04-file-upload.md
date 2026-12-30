# 파일 업로드와 상태 조회

> ⚠ 검증 전: 파일 요청의 401 재시도, 느린 회선의 10MB 전송, `next dev`의 본문 크기 설정, 화면을 떠날 때의 확인. upload PL 2차에서 확인하고 결과를 남긴 뒤 표기를 지운다.
> `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

관련 문서: [API 계약 §8](../../../docs/project/03-api-contract.md) · [브라우저 요청](02-client-request.md) · [전역 진행 바](03-global-progress.md) · [오류 처리](../error/01-handling.md) · [쿠키 인증](../auth/01-cookie-auth.md)

## 핵심 규칙
1. 파일은 `api` 인스턴스에 `FormData`로 보낸다. `Content-Type`을 직접 넣지 않는다.
2. 보내기 전에 확장자와 크기를 화면에서 먼저 검사한다. 글자 수와 행 수는 BE가 검사한다.
3. 파일을 보내기 직전에 남은 횟수를 조회한다. 토큰이 만료됐으면 이 작은 요청에서 재발급된다.
4. 상태는 진행 중인 업로드가 있고 화면이 보일 때만 5초 간격으로 묻는다. 이 요청은 전역 진행 바에 잡히지 않게 한다.
5. 접수 오류는 alert이 아니라 파일 선택 자리에 보인다.
6. 고친 후보는 화면 상태로만 갖고 있고, 저장할 때 보낸 순서로 오류 행을 찾는다.

---

## 규칙 1~3. 파일 보내기

- `next.config.ts`에 `experimental: { proxyClientMaxBodySize: '12mb' }`를 둔다. BE의 요청 최대 크기(12MB)와 같아야 한다. 기본값(10MB)은 본문을 잘라 보내 30초 뒤 500이 된다. `experimental` 설정이므로 Next.js를 올릴 때 다시 확인한다.
- 화면 검사: `jpg`·`jpeg`·`png`는 10MB, `xlsx`·`csv`는 5MB. `heic`·`heif`는 BE와 같은 문구로 jpg나 png로 바꾸도록 안내한다. BE 검사를 대신하지 않는다.
- 파일을 보내는 도중 받은 401은 BE가 본문을 다 받지 않고 답한 것이라 연결 오류로 보일 수 있다. 그래서 3의 작은 요청으로 먼저 재발급한다. 공통 재발급 interceptor는 그대로 둔다.
- 보내는 중에는 버튼을 막는다(`useRequest`의 `isPending`). 자동으로 다시 보내지 않는다.

✅ 올바른 예
```ts
// features/upload/api/upload.api.ts
export async function createUpload(file: File) {
  const form = new FormData();
  form.append('file', file);
  const response = await api.post<SuccessResponse<Upload>>('/api/uploads', form); // 경계 문자열은 브라우저가 넣는다
  return response.data.data;
}
```
```ts
// features/upload/hooks/useUploadFile.ts
run(async () => {
  setUsage(await fetchAiUsages());        // 401이면 여기서 재발급된다
  const upload = await createUpload(file);
  // 목록에 더하고 남은 횟수를 다시 조회 ...
}, onUploadError);
```

❌ 금지 예
```ts
// ❌ Content-Type을 직접 지정: 경계 문자열이 빠져 BE가 파일을 찾지 못한다
api.post('/api/uploads', form, { headers: { 'Content-Type': 'multipart/form-data' } });
```

템플릿 내려받기: `api`로 `responseType: 'blob'` 요청을 보내고 받은 파일을 저장한다. 링크로 바로 열면 토큰이 만료됐을 때 오류 JSON 화면이 열린다. 실패하면 응답 본문도 Blob이라 `message`를 읽을 수 없으므로 기본 문구를 보인다.

## 규칙 4. 상태를 주기적으로 묻기

- `/uploads`의 첫 목록은 서버에서 조회해 훅의 처음 값으로 넘긴다. 이후 갱신은 훅이 한다([브라우저 조회 규칙 4](02-client-request.md)).
- `QUEUED`나 `PROCESSING`이 있을 때만 `GET /api/uploads`를 부른다. 앞 응답을 받은 뒤 5초를 센다. 응답이 늦어도 요청이 겹치지 않는다.
- 화면이 가려지면(`document.visibilityState`) 멈추고, 다시 보이면 바로 한 번 부른다. 화면을 떠나면 타이머와 요청을 정리한다.
- 이 요청에는 `_background: true`를 준다. 요청 수를 늘리고 줄이는 interceptor가 이 값을 보고 둘 다 건너뛴다. 재발급 뒤 다시 보낸 요청에도 같게 적용된다.
- 조회가 실패하면 alert을 띄우지 않고 다음 차례에 다시 묻는다. 401(재발급 실패)만 공통 처리에 넘겨 로그인 화면으로 간다.
- 접수한 뒤, 상태가 `READY`나 `FAILED`로 바뀐 것을 본 뒤, 취소한 뒤에는 `GET /api/ai/usages`를 다시 불러 남은 횟수를 갱신한다.
- 취소가 409 `UPLOAD_ALREADY_FINISHED`면 목록을 다시 불러 결과를 보인다.
- 캘린더의 '가져오기' 표시는 캘린더 page가 서버에서 목록을 조회해 `READY`와 `FAILED`의 수를 넘긴다. 캘린더에서는 주기적으로 묻지 않는다. 0이면 표시하지 않는다.

✅ 올바른 예
```ts
// features/upload/hooks/useUploadList.ts
useEffect(() => {
  if (!hasActive || !visible) {
    return;
  }
  const controller = new AbortController();
  let timer: number;
  const poll = async () => {
    try {
      setUploads(await fetchUploads({ signal: controller.signal, _background: true }));
    } catch (error) {
      handlePollingError(error);          // 401만 공통 처리, 나머지는 다음 차례에 다시
    }
    if (!controller.signal.aborted) {
      timer = window.setTimeout(poll, 5000);
    }
  };
  timer = window.setTimeout(poll, 5000);
  return () => {
    controller.abort();
    window.clearTimeout(timer);
  };
}, [hasActive, visible]);
```

❌ 금지 예
```ts
// ❌ 항상 도는 setInterval: 진행 중인 것이 없거나 화면이 가려져도 부르고, 응답이 늦으면 겹친다
setInterval(() => router.refresh(), 5000);
```

## 규칙 5. 오류 안내

- 접수 오류는 BE의 `message`를 파일 선택 자리에 `role="alert"`로 보인다. 다른 문구가 필요한 것만 `code`로 나눈다.
  - 429 `AI_USAGE_LIMIT_EXCEEDED`: 다시 쓸 수 있는 시각(`GET /api/ai/usages`의 `resetAt`)과 '템플릿은 계속 올릴 수 있습니다'를 함께 보인다.
  - 503은 상태가 아니라 `code`로 구별한다(`UPLOAD_QUEUE_FULL`). 엑셀을 읽을 차례가 오지 않은 경우에도 이 코드이며 템플릿 엑셀도 받을 수 있다. BE의 `message`를 그대로 보이고 자동으로 다시 보내지 않는다. 엑셀은 응답까지 10초 넘게 걸릴 수 있으므로 그동안 버튼을 막고 보내는 중임을 보인다.
  - 응답이 없는 네트워크 오류: 접수됐을 수도 있으므로 목록을 다시 불러온 뒤 기본 문구를 보인다.
- `failureCode` 문구는 API 계약 §8의 표를 `features/upload/lib`의 상수로 둔다.
- AI 안내 문구("AI가 만든 참고 정보이며 재무 자문이 아닙니다.")는 `shared/lib/aiNotice.ts`에 상수 하나로 두고 뒤의 AI 화면도 이것을 쓴다. 템플릿은 `duplicateCheck`가 `DONE`일 때만 보인다.

## 규칙 6. 후보 확인 화면

- 고친 값과 뺀 행은 화면 상태로만 둔다. 정렬(날짜순), 묶기(카테고리별), 거르기(오류만 등)는 고친 값을 기준으로 FE가 한다. 보기를 바꿔도 고친 내용과 뺀 표시가 남아야 하므로 행은 `rowNumber`로 구별하고 화면에서의 순서로 구별하지 않는다.
- 저장할 수 있는 행: 빼지 않았고, 유형·거래일·금액·카테고리가 있고, 거래 입력 폼과 같은 검증 함수를 통과한 행이다. 유형이나 카테고리가 비어 있으면 저장할 건수가 아니라 빠지는 건수에 넣는다. 저장할 건수가 0이면 저장 버튼을 막는다.
- 빠지는 건수의 내역은 직접 뺀 것, 오류, 유형 없음, 카테고리 없음으로 나눈다. 한 행이 여럿에 해당하면 이 순서에서 처음 맞는 것 하나로만 센다. 그래야 내역의 합이 빠지는 건수와 같다.
- 저장 버튼을 누르면 바로 보내지 않고 확인 창을 띄운다. 제목은 "N건을 저장할까요?"다. 빠지는 행이 있으면 "빠지는 M건은 저장한 뒤에 다시 볼 수 없습니다.", 없으면 "모든 거래를 저장합니다."를 보인다. '더 확인하기'는 요청을 보내지 않고 고친 내용을 그대로 둔 채 창만 닫는다. '저장'을 눌러야 보낸다.
- 읽지 못한 값(null)의 입력칸은 비워 두고 `errors`의 reason을 그 칸 아래와 목록의 표시 칸에 보인다. 원래 값을 입력칸에 채우지 않는다. 시안은 원래 값을 칸에 보이지만 이 규칙을 따른다.
- 유형이 비어 있는 행에는 '유형 없음'을 표시한다. '카테고리 없음'처럼 이 행만 모아 볼 수 있게 하고, '확인 필요' 묶음에도 넣는다.
- 유형이 비어 있는 행에 카테고리를 고르면 그 카테고리의 유형도 함께 정한다. 수정 팝업과 여러 행 일괄 지정이 같다. 유형만 먼저 고를 수도 있다. 이미 유형이 있는 행은 그 유형의 카테고리만 고를 수 있고, 카테고리를 골라도 유형이 바뀌지 않는다. 서버는 유형을 추측해 채우지 않는다.
- 유형이 비어 있으면 팝업에 지출과 수입의 카테고리를 제목을 나눠 모두 보인다. 고르면 유형이 켜지고 그 유형의 카테고리만 남는다.
- 여러 행을 고르면 지출, 수입, 유형 없음의 건수를 나눠 보이고 각각 따로 지정한다. '유형 없음 n건'에는 지출과 수입의 카테고리를 모두 보인다. 고른 카테고리는 그 부분의 행에만 적용한다.
- 팝업에서는 유형 버튼으로 바꾼다. 유형을 바꾸면 카테고리가 비워진다. 다시 '유형 없음'으로 돌리는 기능은 두지 않는다.
- 여러 행에 카테고리를 지정한 뒤에는 안내에 '되돌리기'를 보인다. 누르면 방금 지정한 행들의 유형과 카테고리가 지정하기 전 값으로 돌아간다. 마지막 지정 한 번만 되돌릴 수 있고, 다음 변경을 하면 사라진다.
- 한 행에 오류와 중복 의심(또는 확인 못함)이 함께 있으면 표시를 둘 다 보이고, 수정 팝업에도 두 이유를 모두 보인다. 거르기에서는 두 조건에 모두 나온다. '확인 필요' 묶음의 순서는 오류, 유형 없음, 중복 의심, 확인 못함이고, 여럿에 해당하면 앞선 것의 자리에 한 번만 둔다.
- 비교표는 받은 비슷한 거래를 모두 열로 보인다. 열 제목은 상대가 내 기존 거래(`LEDGER`)면 '내 가계부의 비슷한 거래'이고, 내 기존 거래가 여러 건이면 '내 가계부 1', '내 가계부 2'다. 같은 파일의 앞 행(`FILE`)이면 '이 파일의 n행'이고 n은 상대의 `rowNumber`다. `matchCount`가 받은 수보다 크면 표 아래에 '외 n건'을 보인다. AI의 이유에는 첫 번째 비슷한 거래에 대한 것임을 함께 적는다(비슷한 거래가 2건 이상일 때).
- 저장 실패의 `items[3].amount`는 보낸 배열의 네 번째 행이다. 보낼 때 `rowNumber` 순서를 함께 기억해 화면의 행으로 바꾼다. `ledgerDateInRange`는 거래일 오류로 보인다. 실패해도 고친 내용은 그대로 둔다.
- 저장이 404 `UPLOAD_NOT_FOUND`면 문구를 보이고 `/uploads`로 가는 길을 준다.
- 고친 내용이 있을 때 떠나기 전 확인: 새로고침과 창 닫기는 `beforeunload`, 화면 안의 이동은 확인 창으로 한다. App Router에서 뒤로 가기를 막을 수 있는지는 확인하지 않았다. PL 2차에서 확인하고 안 되면 사용자에게 보고한다.
- 1,000행을 그리기 위한 라이브러리는 넣지 않는다. 필요하면 [라이브러리 도입 절차](../01-stack-and-structure.md)를 거친다.

✅ 올바른 예
```ts
const sent = rows.filter(isSavable);
await saveUpload(id, sent.map(toItem));
// 실패: items[3] → sent[3].rowNumber
```

❌ 금지 예
```ts
// ❌ 화면에 보이는 순서로 찾음: 뺀 행이 있거나 보기를 바꾸면 다른 행에 오류가 표시된다
rows[3];
```

## 테스트
- 단위 테스트: 확장자·크기 검사의 경계값, 저장할 수 있는 행의 판정(유형 없음, 카테고리 없음 포함)과 두 건수, 빠지는 내역의 합(여럿에 해당하는 행은 한 번만), 확인 창에서 '더 확인하기'를 누르면 요청이 없고 고친 내용이 남음, 오류와 중복이 함께 있는 행의 표시와 순서, 비교표 제목(내 가계부, 이 파일의 n행)과 '외 n건', 유형이 빈 행에 카테고리를 고르면 유형도 정해짐(한 행, 여러 행), 이미 유형이 있는 행의 유형은 바뀌지 않음, 유형이 섞인 선택에서 고른 부분의 행만 바뀜, 되돌리기 뒤 유형과 카테고리가 이전 값과 같음, 오류 위치를 행으로 바꾸기, 보기 전환 뒤 고친 내용 유지, 조회 훅(진행 중이 없으면 안 부름, 가려지면 멈춤, 응답 뒤 5초, 떠나면 정리), `_background` 요청이 요청 수를 바꾸지 않음(성공, 실패, 401 재발급 뒤 재시도).
- 브라우저 확인: 10MB 사진 접수, 11MB 사진과 5MB를 넘는 엑셀의 413 문구, access_token 쿠키를 지운 뒤 파일 올리기, 상태를 묻는 동안 진행 바가 깜빡이지 않음, 네트워크 속도 제한 Slow 4G에서 10MB 전송.
