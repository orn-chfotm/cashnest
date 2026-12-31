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

## 실행

Windows Git Bash에서만 돌려 봤다. macOS에서는 `final8.sh`의 `taskkill`을 `kill`로 바꿔야 한다.

1. 이 폴더를 저장소 밖 임시 폴더로 복사한다. 실행하면 비밀값 파일(끝나면 지움)과 로그가 생기므로 저장소 안에서 돌리지 않는다.
2. `cashnest-backend`에서 `./gradlew clean build`로 jar를 만든다.
3. Docker와 Ollama(`qwen3.5:4b`)를 켠다. 18090, 18091, 55433 포트가 비어 있어야 한다.
4. JDK 21의 `java`와 jar의 절대 경로를 지정해 실행한다. 약 20~30분 걸린다.
   ```bash
   JAVA=/path/to/jdk-21/bin/java JAR=/path/to/cashnest-backend/build/libs/<이름>.jar bash final8.sh
   ```

도중에 멈추면 `docker rm -f -v cashnest-upload-measure`로 임시 DB를 지우고, 서버와 중계 프로세스, `secret.txt`, `dbpw.txt`가 남지 않았는지 확인한다. 로컬 개발용 `cashnest-postgres`는 쓰지 않는다.
