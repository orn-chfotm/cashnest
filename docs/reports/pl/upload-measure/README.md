# upload 실제 모델 재측정 도구

[PL 보고](../2026-12-29-upload.md) 5.9절과 5.10절의 측정을 다시 하는 스크립트와 가상 파일이다. 은행·카드사 이름, 계좌번호, 금액은 모두 지어낸 것이다.

| 파일 | 내용 |
|---|---|
| `files/*.xlsx` | 은행 1(`bank`), 은행 2(`bank2`), 은행 3(`bank3`), 카드 1(`card1`), 카드 2(`card2`) |
| `final8.sh` | 임시 DB와 서버를 띄우고 측정한 뒤 정리한다 |
| `final8.mjs` | 다섯 파일을 번갈아 3번, 은행 1만 3번 더 올려(모두 18회) 기대값과 비교한다 |
| `proxy8.mjs` | Ollama로 가는 요청과 응답을 `cap8/`에 저장한다 |
| `lib.mjs`, `server.sh` | API 호출과 서버 실행 |
| `2026-12-31-partial.txt` | 11회까지 하고 멈춘 측정의 출력 |
| `run-with-next.sh` | 임시 DB, 서버(모의 구현), `next start`(18092)를 띄워 `SCRIPT`의 스크립트를 Next.js 주소로 실행하고 정리한다(macOS용. `FE`에 cashnest-frontend 절대 경로, 먼저 `next build`) |
| `proxy-size.mjs` | Next.js 프록시로 10MB 사진, 11MB 사진, 5MB+1바이트 csv·xlsx를 보낸다 |
| `screen-smoke.mjs`, `nf-check.mjs` | 화면 2차의 로컬 실행 확인(목록·캘린더·후보 화면 HTML, 접수·저장·다시 저장, 없는 id) |
| `2027-01-01-macos-next-proxy.txt` | 위 세 스크립트의 출력 |
| `ctx-check.py` | 측정 전에 Ollama가 컨텍스트를 넘는 입력을 거절하는지, 형식을 지키는지 직접 확인한다(BE AI 호출 규칙 13) |
| `2026-12-31-macos-context-check.txt` | macOS·Ollama 0.31.1에서 위 확인의 결과. 성립하지 않아 측정하지 않았다 |
| `2026-12-31-macos-ollama-0.40.26-context-check.txt` | 같은 컴퓨터에서 Ollama를 0.40.26으로 올린 뒤의 확인. 통과 |
| `2026-12-31-macos-final8.txt` | macOS·Ollama 0.40.26의 18회 측정 출력 |
| `2026-12-31-macos-final8-pa18.txt` | PA18(선택 항목 비우기) 반영 뒤 같은 환경의 18회 측정 출력. `/api/ps`와 `prompt_tokens` 포함 |

## 실행

Windows Git Bash와 macOS에서 돌려 봤다. macOS에서는 복사본의 `final8.sh`에서 `taskkill`을 `kill`로 바꾸고 `MSYS_NO_PATHCONV=1`을 빼며, `chmod +x server.sh`를 한다.

1. 이 폴더를 저장소 밖 임시 폴더로 복사한다. 실행하면 비밀값 파일(끝나면 지움)과 로그가 생기므로 저장소 안에서 돌리지 않는다.
2. `cashnest-backend`에서 `./gradlew clean build`로 jar를 만든다.
3. Docker와 Ollama(`qwen3.5:4b`)를 켠다. 18090, 18091, 55433 포트가 비어 있어야 한다.
   Ollama 버전이나 컴퓨터가 바뀌었으면 먼저 `python3 -I ctx-check.py 3`과 컨텍스트(`/api/ps`의 `context_length`)를 넘는 줄 수로 돌려, 넘는 입력이 오류(HTTP 400)로 거절되고 답이 스키마를 지키는지 본다. 아니면 측정하지 않는다.
4. JDK 21의 `java`와 jar의 절대 경로를 지정해 실행한다. 약 20~30분 걸린다.
   ```bash
   JAVA=/path/to/jdk-21/bin/java JAR=/path/to/cashnest-backend/build/libs/<이름>.jar bash final8.sh
   ```

도중에 멈추면 `docker rm -f -v cashnest-upload-measure`로 임시 DB를 지우고, 서버와 중계 프로세스, `secret.txt`, `dbpw.txt`가 남지 않았는지 확인한다. 로컬 개발용 `cashnest-postgres`는 쓰지 않는다.
