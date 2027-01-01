# upload PL 통합 보고 (2차, 화면)

- task: `upload`, design: `upload-r3`, 통합 브랜치 `develop-upload`(시작 HEAD bc00133, 마지막 병합 024828a)
- 근거: 인계 `docs/reports/pm/2026-12-31-upload-handoff.md` 2절 6번·3절, 기획 `docs/reports/pm/2026-12-29-upload.md`, API 계약 §7·§8, FE `docs/data/04-file-upload.md`
- 시안: 후보 확인은 `docs/artifacts/design/upload-r3/A.html`(+`A-category.png`, `A-popup.png`), 목록·올리기·오류 안내·캘린더 진입은 `docs/artifacts/design/upload/A.html`(`upload-r3/selection.json`의 note)
- 1차(BE) 기록: `2026-12-29-upload.md`. 3차 리뷰 권장 3·4·5의 처리는 그 보고의 11절에도 적었다.
- 상태: 모든 PA가 끝나 병합했고 통합 검증을 마쳤다. 리뷰 전이다. 브라우저 확인은 사용자 검수로 넘긴다(7절).

## 1. 작업 분리

| PA | 브랜치 | 내용 | design | test-first | 의존 |
|---|---|---|---|---|---|
| PA22 | `develop-upload-PA22` | 3차 리뷰 권장 3·4·5: BE 테스트만 보강 | none | integrated(테스트만) | 없음 |
| PA23 | `develop-upload-PA23` | FE 공통 기반: HttpStatus 413·503, `proxyClientMaxBodySize` 12mb, `_background` 요청의 요청 수 제외, AI 안내 상수, 업로드 타입·API·서버 조회, 파일 검사, 문구 상수 | upload-r3 | test → implement(공통 요청 interceptor) | 없음 |
| PA24 | `develop-upload-PA24` | `/uploads` 목록·올리기·상태 조회·취소·버리기·템플릿·오류 안내, 캘린더 '가져오기' | upload-r3(`upload/A.html`) | integrated | PA23 |
| PA25 | `develop-upload-PA25` | `/uploads/[id]` 후보 확인: 보기 전환·거르기·확인 필요 묶음·일괄 지정·되돌리기·수정 팝업·비교표·빠지는 내역·저장 확인 창·저장 실패·떠나기 확인 | upload-r3 | integrated | PA23 |

- PA22와 PA23은 bc00133에서 병렬로, PA24와 PA25는 PA23 병합 뒤 80e1609에서 병렬로 진행했다.
- PA24와 PA25의 충돌을 막으려고 컴포넌트 이름을 나눴다. PA24는 `UploadList*`·`UploadPicker*`·`UploadStatus*`, PA25는 `Candidate*`·`UploadReview*`·`UploadSave*`다. PA23 파일은 둘 다 바꾸지 않았다.
- 도메인끼리는 직접 import하지 않는다. 캘린더의 건수는 `app/(main)/calendar/page.tsx`가 조회해 ledger view에 prop으로 넘긴다. 거래 폼의 검증 함수(`validateLedgerForm`)는 `app/(main)/uploads/[id]/UploadReviewAssembly.view.tsx`가 upload 화면에 넘긴다.

## 2. PA23 테스트 사전 검토 (1c46ecc)

hook 판정은 ⏸ 보류(18:23:33)로, 정상 red였다.

| 항목 | 확인 |
|---|---|
| ① 실행 결과와 실패 원인 | `npm test` 종료 코드 1, 747건 중 704 통과·43 실패이고 실패는 모두 새 테스트의 단언 실패다. `tsc` 오류 1건은 바꾸지 않은 `layout.tsx`의 `LayoutProps`로, `.next`가 없는 worktree에서 난 것이다 |
| ② 테스트 커밋 구성 | `test:` 커밋 하나, 15개 파일(테스트와 골격), 운영 동작 변경 없음 |
| ③ 수용 기준별 테스트 | 기준 1~7마다 있음(기준 5 타입은 api 테스트가 사용) |
| ④ 영역별 필수 대상 | `_background`: 성공·실패·401 재발급 뒤 재시도·재발급 실패·중단 뒤 포그라운드 요청 수 유지. `_background: false`는 센다(회귀) |
| ⑤ 계약 응답 형식 | 문구 8개(413·확장자 문구, failureCode 4종, AI 안내, 템플릿 파일 이름)를 계약·BE 코드와 grep으로 대조했고 모두 같다 |
| ⑥ 기대값·경계·비동기 | 정확히 10MB·5MB는 통과, 1바이트 넘으면 거절. 비동기는 `vi.waitFor`로 기다린다 |

테스트 보완은 없었다. 구현 단계에서 1c46ecc 이후 테스트 diff는 없다.

## 3. PA 결과와 병합

| PA | hook | 커밋 | 병합 | 보호 경로 | 테스트 커밋 순서 |
|---|---|---|---|---|---|
| PA22 | ✅ 18:27:13 | 7ef2978 | b95a444 | 없음(BE 테스트 4개) | `test:` 하나. 지운 줄은 약한 단언(`string(..)`)과 대역 설정뿐이고 더 엄격한 단언으로 바꿨다 |
| PA23 | ⏸ 18:23:33 → ✅ 18:26:06 | 1c46ecc → 2e81a5f | 80e1609 | 없음(FE 17개 파일) | test → feat, 1c46ecc 이후 테스트 diff 없음 |
| PA24 | ✅ 18:33:06 | 13345ff → 011f152 → 1f3e9ba | 6653f73 | 없음(모두 `cashnest-frontend/src`) | test → test 보완 → feat. 보완은 Blob 대입 한 줄(타입 오류)이고 단언은 같다. 011f152 이후 테스트 diff 없음 |
| PA25 | ✅ 18:36:50 | 91d788a → b1d713a | 024828a | 없음(새 파일만, 기존 파일 수정 없음) | test → feat, 91d788a 이후 테스트 diff 없음 |

- 네 병합 모두 충돌이 없었다.
- 네 PA 브랜치와 `worktree-agent-*` 브랜치, worktree를 정리했다. 남은 worktree는 메인 작업 폴더뿐이다.
- 자동 수정은 한 번도 쓰지 않았다.

## 4. 통합 검증 (PL, 메인 작업 폴더)

| 커밋 | 명령 | 종료 코드 | 결과 |
|---|---|---|---|
| b95a444 | `JAVA_HOME=temurin-21.0.4 ./gradlew build --console=plain -q` (cashnest-backend, clean 없음) | 0 | 122개 클래스 1,710건, 실패·오류·skip 0(18:28:18~18:32:28) |
| 024828a | `npm test` (cashnest-frontend) | 0 | 95개 파일 830건 통과 |
| 024828a | `BE_INTERNAL_URL=http://127.0.0.1:18090 npm run build` | 0 | `/calendar`, `/uploads`, `/uploads/[id]` 생성 |
| 024828a | `tsc --noEmit` (build 뒤) | 0 | 출력 없음 |

- BE 코드는 b95a444 이후 바뀌지 않았다(`git diff --name-only b95a444..024828a -- cashnest-backend` 0줄). 그래서 BE 빌드 결과를 024828a에도 쓴다.
- lint: `package.json`에 lint 스크립트와 ESLint 의존성이 없어 실행하지 않았다. 타입 검사(`tsc --noEmit`)와 build 안의 타입 검사로 대신했다. lint를 넣는 것은 새 도구 도입이라 범위 밖이다.

### 4.1 Next.js 프록시를 거친 파일 전송 (인계 2절 6번)

- 임시 DB 컨테이너, BE jar(18090, 모의 구현), `next start`(127.0.0.1:18092)를 띄우고 모든 요청을 18092로 보냈다.
- 포트는 실행 인자로만 정했고, 다른 프로젝트(8080·3000)는 건드리지 않았다.
- 도구와 출력: `docs/reports/pl/upload-measure/run-with-next.sh`, `proxy-size.mjs`, `2027-01-01-macos-next-proxy.txt`

| 파일 | 바이트 | 결과 | 걸린 시간 |
|---|---|---|---|
| 잡음 PNG(정확히 10MB) | 10,485,760 | 201 → READY | 278ms |
| 잡음 PNG(11MB) | 11,534,336 | 413 `FILE_TOO_LARGE`, 계약 문구 | 43ms |
| csv 5MB+1바이트 | 5,242,881 | 413 `FILE_TOO_LARGE` | 22ms |
| xlsx 5MB+1바이트 | 5,242,881 | 413 `FILE_TOO_LARGE` | 18ms |

- next 로그에 오류가 없었다. 10MB 본문이 잘리지 않고 BE까지 갔다.
- 같은 컴퓨터 안의 전송이다. 느린 회선(Slow 4G)과 브라우저의 `FormData` 전송은 확인하지 않았다(7절).

### 4.2 로컬 실행 확인 (수용 기준 흐름, 024828a)

`screen-smoke.mjs`와 `nf-check.mjs`로 확인했다. 브라우저가 아니라 서버가 그린 HTML과 API 응답이다.

| 흐름 | 결과 |
|---|---|
| `/uploads` 빈 목록 | 200, 템플릿·AI 안내 있음 |
| `/calendar` 0건 | 200, '가져오기' 있음, 건수 표시 없음(V4의 0이면 숨김) |
| csv 접수 → 상태 | 201 QUEUED → READY 1건(모의 구현) |
| `/uploads` 1건 | 200, 파일 이름과 `/uploads/1` 링크 |
| `/calendar` 확인 대기 1건 | '확인할 업로드 1건' |
| `/uploads/1` | 200, 날짜순·카테고리별·저장 |
| 저장 → 다시 저장 | 201 savedCount 1 → 404 `UPLOAD_NOT_FOUND`(B6) |
| `/uploads/999999` | 200. 본문에 "이미 저장했거나 보관 기간이 지난 결과입니다."와 noindex가 있다. `loading.tsx`가 응답을 먼저 보내므로 상태 코드는 200이다 |

정리도 매번 확인했다. 컨테이너가 없고, 18090·18092에서 수신하는 프로세스가 없고, 비밀값 임시 파일이 없다.

## 5. 문서·계약·시안의 차이와 정해야 할 것 (메인 세션 보고용)

계약 → FE 문서 → 시안 순으로 따랐다. 보호 경로 문서는 바꾸지 않았다.

### 5.1 사용자 결정이 필요한 것

| # | 내용 | 지금 구현 | 근거 |
|---|---|---|---|
| D1 | 뒤로 가기로 후보 확인 화면을 떠날 때 확인을 받지 못한다(V2) | 새로고침·창 닫기는 `beforeunload`, 화면 안의 링크·메뉴는 확인 창으로 받는다. 뒤로 가기는 막지 않는다. 처음 후보는 서버에 남는다 | Next 16.4.6 App Router는 `popstate`를 받은 뒤에 처리한다. 이때는 이미 기록이 바뀌어 취소할 수 없다(PA25 코드 확인). history 조작 우회는 넣지 않았다. FE 문서 규칙 6은 "안 되면 사용자에게 보고"라고 정했다 |
| D2 | 캘린더 page가 업로드 목록도 서버에서 조회한다. 업로드 API가 5xx면 캘린더 전체가 오류 화면이 된다. 4xx면 건수만 뺀다 | 기존 `serverGet` 방식 그대로 | 업로드 장애와 캘린더를 분리할지는 결정이 필요하다. 분리하려면 5xx도 건수만 빼면 된다 |
| D3 | 목록 화면의 '버리기'에는 확인 창이 없고(시안과 같음), 후보 확인 화면의 버리기에는 확인 창이 있다(PA25가 정함) | 그대로 | 확인 대기 결과가 한 번에 사라지므로 목록에도 확인 창을 둘지 정해야 한다 |
| D4 | 후보 확인 화면에서 새 카테고리를 만들 수 없다 | `CategoryPickerView`를 쓰지 않고 시안의 아이콘 칸(`CategoryIconView`)을 바로 펼쳤다 | `CategoryPickerView`는 한 유형만 스스로 조회하는 단계 화면이다. FE 문서의 '유형 없음이면 지출·수입을 함께 보인다'와 시안의 펼친 아이콘 칸에 맞지 않는다. 새 카테고리 등록이 필요하면 따로 작업한다 |
| D5 | 고친 내용이 있을 때 로그아웃하거나 401로 로그인 화면에 가면 `beforeunload` 확인이 뜬다. 로그아웃은 요청이 끝난 뒤 이동하므로, 취소하면 로그아웃된 채 화면에 남는다 | 그대로 | 둘 다 `window.location.assign`이다. 고치려면 user·shared 코드를 바꿔야 해 이번 범위 밖이다 |

### 5.2 문서에 없어 PA가 정한 것 (리뷰에서 확인)

- txt 파일의 화면 크기 검사를 10MB로 했다. 계약 §8은 txt를 받지만 바이트 상한이 없다. BE의 multipart 파일 상한(10MB)에 맞췄다. FE 문서의 화면 검사 목록에는 txt가 없다.
- 429 안내는 FE 문서 문구('템플릿은 계속 올릴 수 있습니다')를 따랐다. 시안은 "템플릿 파일은 지금도 올릴 수 있습니다."다.
- 파일을 여러 개 끌어 놓으면 "한 번에 파일 1개만 올릴 수 있습니다."를 보인다(새 문구).
- 파일 입력에 `accept`를 두지 않았다. 형식을 제한하면 HEIC를 고를 수 없어 F6 안내가 나오지 않는다.
- 응답이 없는 접수 오류와 BE `code`가 없는 5xx는 목록을 다시 불러온 뒤 기본 문구를 보인다.
- 취소·버리기가 404 `UPLOAD_NOT_FOUND`면 목록을 다시 불러온 뒤 alert을 띄운다.
- 제외한 행의 팝업에서 '적용'을 누르면 그 행이 다시 포함된다(시안 동작).
- 응답이 없거나 5xx인 저장 실패에는 '한 건도 저장되지 않았습니다'를 붙이지 않는다.
- '카테고리 없음' 거르기 건수에는 유형 없는 행과 오류 행도 들어간다. 빠지는 내역은 한 행을 하나로만 센다.
- 메뉴에 새 항목을 두지 않았다. 시안의 메뉴는 캘린더·통계·설정뿐이다. 휴대폰에서 `/uploads`에 있을 때 캘린더 탭이 켜지도록 `mainMenu`의 캘린더 `prefixes`에 `/uploads`를 더했다.
- AI 사용량 타입과 `fetchAiUsages`는 지금 upload만 쓰므로 `features/upload`에 뒀다. 다른 도메인이 쓰게 되면 `shared`로 옮겨야 한다.

### 5.3 시안과 다르게 한 것 (문서를 따름)

- 읽지 못한 값(시안의 '12-32', '비어 있음')은 칸을 비우고 reason을 보인다(FE 문서 규칙 6).
- 시안의 'AI: 이유'는 '이유:'로 바꿨다(FE 문서: 화면에서는 '이유'라고만 부른다).
- '유형 없음'의 표시·거르기·빠지는 내역을 더했다(기획 7.3 M2, 인계 3절). 시안에는 없다.
- '확인 필요' 묶음의 순서는 FE 문서(오류 → 유형 없음 → 중복 의심 → 확인 못함)를 따랐다. 기획 7.1에는 유형 없음이 없다.
- 빠지는 내역의 순서는 직접 뺀 것 → 오류 → 유형 없음 → 카테고리 없음이다. 시안은 카테고리 없음을 먼저 보인다.
- 실패 이유와 접수 오류 문구는 계약을 따랐다(기획 7.2). 시안의 오류 제목 줄은 두지 않고 BE `message`만 보인다.

## 6. 리뷰에서 집중할 부분

1. `cashnest-frontend/src/shared/api/client.ts`: 요청 수 interceptor가 `_background`를 건너뛴다. 재발급 interceptor와의 순서, 재시도한 요청의 config 유지, 실패 경로의 `error.config?._background`를 본다. 공통 요청 경로라 모든 화면에 영향이 있다.
2. `features/upload/hooks/useUploadList.ts`: 주기적 조회의 정리(abort·timer), 가려짐·복귀, 실패 시 401만 공통 처리한다.
3. `features/upload/hooks/useUploadFile.ts`: 남은 횟수 조회 → 접수 순서, 접수 오류 code별 표시, 네트워크 오류 뒤 목록 다시 불러오기.
4. `features/upload/lib/candidateRows.ts`·`candidateSave.ts`: 저장할 수 있는 행 판정, 빠지는 내역(한 행 한 번), 보낸 배열 위치 → rowNumber 변환, 카테고리를 고르면 유형도 정해지는 규칙(이미 유형이 있으면 바꾸지 않음), 되돌리기.
5. `app/(main)/uploads/[id]/UploadReviewAssembly.view.tsx`: 검증 함수를 넘기는 조립 방식이 디렉터리 규칙(도메인끼리 직접 import 금지)과 Server/Client 규칙에 맞는지 본다.
6. `useCandidateLeaveGuard.ts`: 확인 창과 `beforeunload`의 범위, 5.1의 D1·D5.
7. `app/(main)/calendar/page.tsx`: 업로드 조회가 추가된 뒤의 오류 처리(5.1 D2).
8. BE 테스트(PA22): `UploadNameColumnFlowApiTest`·`NameColumnTest`·`HeaderTitleTest`·`UploadFlowApiTest`의 새 단언이 권장 3·4·5를 그대로 확인하는지 본다.

## 7. 브라우저 확인 목록 (사용자 검수)

PL과 PA는 브라우저를 쓰지 않았다. dev 서버도 띄우지 않았다.

파일 전송과 인증
1. 10MB 사진 접수. 11MB 사진과 5MB를 넘는 엑셀·CSV의 413 문구가 파일 선택 자리에 보이는지
2. 개발자 도구로 `access_token` 쿠키를 지운 뒤 파일 올리기(남은 횟수 조회에서 재발급되는지)
3. 네트워크 속도 제한 Slow 4G에서 10MB 전송. 보내는 중에 버튼이 막히는지
4. HEIC 사진을 고를 때의 안내. iPhone에서 사진을 고를 때 HEIC가 어떤 형식으로 넘어오는지
5. 템플릿 파일이 실제로 저장되는지(파일 이름 `cashnest-upload-template.xlsx`)
6. 끌어 놓기와 여러 파일 끌어 놓기

목록과 상태
7. 상태를 묻는 동안 전역 진행 바가 깜빡이지 않는지
8. 다른 탭으로 가면 조회가 멈추고 돌아오면 바로 한 번 묻는지
9. 뒤로 가기로 `/uploads`에 돌아왔을 때 목록이 예전 값으로 남는지(라우터 캐시, 추정)
10. 캘린더 '가져오기'의 건수와 0건일 때 숨김

후보 확인 화면
11. 데스크톱에서 수정 팝업이 오른쪽 전체 높이로, 640px 미만에서 아래에 뜨는지
12. 휴대폰의 행 카드 배치. 일괄 칸, 아래 저장 막대, 탭바가 겹치지 않는지(`bottom-[116px]`는 계산값)
13. 표 머리 고정, 오른쪽 일괄 칸 고정, 알림 막대 위치
14. 1,000행에서 날짜순 보기(전부 그림), 팝업 입력, 전체 선택의 속도(V1)
15. 새로고침·창 닫기 확인, 메뉴와 '업로드 목록' 링크의 확인 창, '나가기' 뒤 이동
16. 뒤로 가기(확인 없이 나간다, 5.1 D1). 로그아웃할 때의 확인 창(5.1 D5)
17. 저장 뒤 `/calendar` 이동, 저장 실패 표시, 삭제된 카테고리로 저장한 뒤의 표시와 고친 값 유지
18. `/uploads/999999`의 안내 화면
19. 중간 폭을 포함해 시안(`upload-r3/A.html`, `A-category.png`, `A-popup.png`, `upload/A.html`)과 눈으로 비교

## 8. 시간과 재호출 (hook 기록 기준, 2027-01-01)

| 일 | 시작 | 끝 | 비고 |
|---|---|---|---|
| PA22 | 18:19:34 | 18:27:13 | 1회 |
| PA23 test | 18:19:34 | 18:23:33 | 정상 red 보류 |
| PA23 implement | 18:24:18 | 18:26:06 | §1-5 재호출(worktree 정리 뒤 새 격리 호출, `resume: develop-upload-PA23 1c46ecc`) |
| PA24 | 18:27:25 | 18:33:06 | 1회 |
| PA25 | 18:27:53 | 18:36:50 | 첫 호출은 다른 PA의 보고가 먼저 도착해 실행되지 않았다. 바로 같은 지시로 다시 불렀다(대기 시간은 측정하지 않음) |
| BE 통합 빌드 | 18:28:18 | 18:32:28 | PA24·PA25와 다른 폴더에서 실행 |
| 프록시 확인 | 18:34:13 | 18:34:15 | 서버 기동 시간 제외 |
| 로컬 실행 확인 | 18:38:28 | 18:38:29 | 서버 기동 시간 제외 |

PL의 문서 읽기와 검토 시간은 측정하지 않았다.
