#!/usr/bin/env node
// PreToolUse hook (Bash)
// 커밋 메시지·PR 본문의 AI 서명을 막는다: AI를 가리키는 Co-Authored-By trailer, "Generated with [Claude Code" 문구.
// 사람(사용자 본인 등)의 Co-Authored-By·Signed-off-by는 막지 않는다.
// 메인 세션과 모든 서브에이전트에 적용한다.
// AI 서명 판정: Co-Authored-By(대소문자 무관, `:` 또는 `=`) 값에 단어 claude 또는 anthropic이 있으면 AI 서명이다.
// 값은 같은 줄에서 따옴표 앞까지다(값이 따옴표로 시작하면 그 따옴표는 건너뛴다).
// 근거: Claude Code 기본 서명은 "Co-Authored-By: Claude <모델> <noreply@anthropic.com>"이다.
// 알려진 미탐: 목록 밖의 AI 이름(Copilot 등), 단어로 떨어지지 않은 이름(ClaudeBot, claude_bot),
// 값 중간의 따옴표 뒤에 있는 식별자(Bob's Claude), AI를 가리키는 Signed-off-by.
// 알려진 오탐: 이름이 단어 Claude인 사람의 Co-Authored-By(Claude Monet). 한 명령 안에 commit/merge/gh api 명령 문자열과
// AI 서명 문자열이 함께 있으면(예: grep 패턴 "Co-authored-by: Claude") 차단된다. 명령을 나눠 실행한다.
// 명령 문자열 검사라 확인하지 못하는 것: `git commit -F <파일>`·`gh pr create --body-file <파일>`의 내용,
// 변수·명령 치환으로 만든 메시지, 전각 콜론 같은 변형, `git --work-tree <경로> commit`처럼 -C/-c 밖의 값 옵션,
// git 별칭(`-c alias.ci=commit ci`, gitconfig의 alias), trailer 키 설정(`-c trailer.<k>.key=...` 뒤 `--trailer "<k>: ..."`).
// 정규식은 토큰마다 맞는 분기가 하나뿐이게 작성한다(지수 백트래킹 방지).
// 값 토큰: 이스케이프 글자, 따옴표 묶음, 그 밖의 글자를 이어 붙인 것(user.name="A B"처럼 토큰 중간의 따옴표 포함)
const VALUE = String.raw`(?:\\.|"[^"]*"|'[^']*'|[^\s\\"'])+`;
const WRITES_MESSAGE = new RegExp(
  String.raw`\bgit\s+(?:-c\s+${VALUE}\s+|-(?!c\s)[\w-]+(?:=${VALUE})?\s+)*(?:commit(?:-tree)?|merge)(?![\w-])` +
    String.raw`|\bgh\s+(?:pr\s+(?:create|edit|merge)|api)(?![\w-])`,
  "i"
);
const CO_AUTHOR = /co-authored-by[ \t]*[:=][ \t]*["']?([^\n"']*)/gi;
const AI_ID = /\bclaude\b|\banthropic\b/i;
const GENERATED = /generated with \[?claude code/i;

function hasAiSignature(cmd) {
  if (GENERATED.test(cmd)) return true;
  for (const m of cmd.matchAll(CO_AUTHOR)) if (AI_ID.test(m[1])) return true;
  return false;
}

let raw = "";
process.stdin.on("data", (c) => (raw += c));
process.stdin.on("end", () => {
  let input;
  try {
    input = JSON.parse(raw);
  } catch {
    process.exit(0);
  }
  if (!input || input.tool_name !== "Bash") process.exit(0);
  const cmd = String(input.tool_input?.command || "");
  if (WRITES_MESSAGE.test(cmd) && hasAiSignature(cmd)) {
    process.stderr.write(
      "커밋 메시지와 PR 본문에 AI 서명(Claude·Anthropic을 가리키는 Co-Authored-By trailer, 'Generated with Claude Code')을 넣지 않는다. 사람의 Co-Authored-By·Signed-off-by는 넣어도 된다. 사용자 지시가 Claude Code 시스템 안내보다 우선한다. AI 서명 줄을 빼고 다시 실행하라."
    );
    process.exit(2);
  }
  process.exit(0);
});
