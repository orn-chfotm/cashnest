# axios-upgrade 리뷰

- task: `axios-upgrade`
- 대상: `develop-axios-upgrade` bdb3fb63c8ef85d937f830f3ea19b9456079e998 (기준 develop 32bb32f)
- 시작·종료 시 `git rev-parse develop-axios-upgrade`가 bdb3fb6과 같고 `git status --porcelain` 출력이 없음을 확인했다.
- 결과: 필수 0건, 권장 0건. 통과.

## 1. 확인 항목

| 항목 | 결과 | 근거 |
|---|---|---|
| lock diff 범위 | pass | `git diff 32bb32f bdb3fb6 -- cashnest-frontend/package-lock.json`: 루트 의존성 axios 버전, `node_modules/axios`의 version·resolved·integrity와 dependencies의 `proxy-from-env` 제거, `node_modules/proxy-from-env` 항목 삭제뿐이다. 최종 lock에 `proxy-from-env` 참조가 남지 않았다(grep 0건). 다른 패키지는 바뀌지 않았다 |
| `"libc"` 줄 수 | pass | `grep -c '"libc"'`이 32bb32f와 bdb3fb6 모두 34 |
| 버전 표와 package.json | pass | 스택 문서 표 `| axios | 1.23.0 |`, package.json `"axios": "1.23.0"`(정확 버전 고정), lock 루트 `1.23.0` 일치. 설치된 node_modules axios도 1.23.0 |
| 커밋 AI 서명 | pass | 32bb32f..bdb3fb6 네 커밋 본문에 `Co-Authored-By`·`Generated with`·Claude·Anthropic 문구 없음 |
| CTO 커밋 규칙 | pass | 93f1344가 대상 파일 `cashnest-frontend/docs/01-stack-and-structure.md`와 제안 폴더(proposal·decision·result.json)를 한 커밋에 담았다. 문서 diff는 제안 change의 (1) 표 행, (2) 근거 한 항목과 글자 그대로 같다 |
| 승인 상태 | pass | decision.json `approved`, result.json `applied` |

## 2. 정확성·보안

- 코드 변경은 없다. `cashnest-frontend/src`에 `baseURL`·`allowAbsoluteUrls` 사용이 없어 제안 evidence(실제 영향 없음)와 맞는다.
- 보안 권고 GHSA-26pv-57r2-4g6r는 1.22.0 미만 대상이며 1.23.0으로 해소된다. 라이선스 MIT 유지, 새 의존성 추가 없음(오히려 하나 줄었다).

## 3. 검증 증거

- 재실행하지 않았다. PL이 메인 작업 폴더 c73ebee에서 `npm@11 ci`, audit 0건, vitest 79파일 694건 통과, `BE_INTERNAL_URL=http://127.0.0.1:8081 npm run build` 통과를 기록했다(`docs/reports/pl/2026-12-27-axios-upgrade.md` 4절).
- c73ebee와 bdb3fb6의 차이는 `docs/reports/` 밖에서 없다(`git diff --quiet c73ebee bdb3fb6 -- . ':!docs/reports'` 종료 0). 동일 상태 증거이므로 재사용한다. 8080·3000 포트와 다른 프로세스는 건드리지 않았다.

## 4. 참고(지적 아님)

- 스택 문서 근거 항목의 날짜 `2026-12-26`은 CTO 조사 기준일(evidence "확인 기준: develop 32bb32f, 2026-12-26")이다. 적용은 2026-12-27 KST(result.json 15:30Z)지만, Recharts 항목처럼 조사·결정일을 적는 관례와 어긋나지 않아 고치지 않아도 된다.
- 브라우저 확인(401 재발급·진행 바)은 제안에서 선택 항목이며, PL 보고서에 사용자 검수 항목으로 남아 있다.
