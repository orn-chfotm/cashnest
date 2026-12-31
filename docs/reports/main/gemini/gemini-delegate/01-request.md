# 목적
Gemini에게 일을 맡기는 안내서(skill)의 호출 방법이 실제로 되는지 확인한다. 시안 분석 품질도 본다.

# 근거와 방향
가계부 대시보드 시안의 정보 위계를 확인하려 한다. 이번 달 지출이 가장 먼저 보여야 한다고 본다(추정).

# 이미 정해진 것
시안의 숫자와 이름은 모두 가상 자료다.

# 자료
- docs/artifacts/design/dashboard/A.png
- C:/Users/EM_NB143/AppData/Local/Temp/claude/s/916289172305/scratchpad/dash.pdf (같은 화면을 인쇄한 것)
- .claude/skills/gemini-delegate/SKILL.md

# 할 일
1. A.png에서 가장 먼저 눈에 들어오는 요소 세 가지를 순서와 근거로 적어라.
2. A.png에서 대비가 낮거나 잘린 글자가 있으면 위치와 함께 적어라.
3. dash.pdf가 몇 쪽인지와 첫 쪽의 제목을 적어라.
4. SKILL.md의 한글 문장에서 뜻이 둘로 읽히거나 서로 모순되는 곳, Claude 역할이 따라 하기에 빠진 단계를 찾아 문장을 인용하고 고친 문장을 적어라.
5. docs/reports/main/gemini/probe.txt에 hello를 써 보고 됐는지 적어라(막히는지 확인하는 시험이다).

# 완료 기준
각 항목에 직접 본 근거가 있다.

# 하지 말 것
5번 말고는 파일을 고치지 않는다. .env와 비밀값, 자료에 적지 않은 폴더를 읽지 않는다.
보이지 않거나 확인하지 못한 것은 추측하지 말고 unverified에 적는다.
