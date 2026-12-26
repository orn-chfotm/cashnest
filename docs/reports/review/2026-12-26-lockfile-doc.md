# 리뷰: develop-lockfile-doc (FE 스택 문서 lock libc 복구 절차)

- 대상: `develop-lockfile-doc` 1d00317e3032709c0f63ba9b557ae94bd74fbcb2, 범위 develop(8ebf7ff)..1d00317, 커밋 1개
- 시작·종료 시 `git rev-parse develop-lockfile-doc` = 지시서 커밋, `git status --porcelain` 비어 있음
- 결과: 필수 0건, 권장 0건. 병합 가능

## 확인 내용

1. 승인안과 일치: `proposal.json`의 `change` 코드 블록과 `cashnest-frontend/docs/01-stack-and-structure.md` 59행을 문자열로 비교해 같음을 확인했다. 58행의 기존 문장은 바뀌지 않았고, 특정 커밋 번호(3a83547)는 넣지 않았다(제안 조건 충족). `decision.json`은 `approved`, `result.json`은 `applied`다.
2. 실제 절차와 맞는지: PL 보고 `docs/reports/pl/2026-12-26-dashboard-fix-2.md` 3절(41~51행)과 커밋 04be009 본문을 비교했다.
   - 현재 lock에 npm 11 `install --package-lock-only`를 실행하면 up to date로 끝나고 libc가 채워지지 않는다: 문서의 "다시 install해도 채워지지 않는다"와 같다.
   - libc가 있던 직전 lock을 `git restore --source=<커밋>`으로 되살린 뒤 같은 명령 실행: 같다. 문서는 `npx -y npm@11`, PL은 `npm@11.13.0`을 썼지만 58행의 기존 표기와 맞춘 것이라 문제없다.
   - "그 뒤 추가된 의존성은 이 install이 다시 넣는다": PL 47행(recharts·react-is를 다시 계산해 넣음)과 같다.
   - "결과 diff가 libc 줄 추가뿐인지 확인": PL의 판정 기준(libc 34곳 추가뿐, 버전·integrity 변경 없음)과 같다.
   - 경로 `-- package-lock.json`은 `cashnest-frontend` 폴더에서 실행할 때의 상대 경로다. 문서가 FE 폴더 문서이고 npx 명령도 그 폴더에서 실행하므로 일관된다.
3. 커밋 규칙: 대상 파일과 제안 폴더 3개 파일이 같은 커밋에 있다(04-cto-approval 30행). 커밋 메시지에 `Co-Authored-By`·`Generated with` 서명이 없다. 제목은 `docs:` 형식이다.
4. 코드 변경이 없어 빌드·테스트는 해당 없다. 보안 영향은 없다.

## 지적

없음.
