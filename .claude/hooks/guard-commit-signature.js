#!/usr/bin/env node
// PreToolUse hook (Bash)
// 커밋 메시지·PR 본문의 AI 서명(Co-Authored-By trailer, "Generated with Claude Code")을 막는다.
// 메인 세션과 모든 서브에이전트에 적용한다. 명령 문자열 검사라 `git commit -F <파일>`의 내용은 확인하지 못한다.
const WRITES_MESSAGE =
  /\bgit\s+(?:(?:-C|-c)\s+(?:"[^"]*"|'[^']*'|\S+)\s+|--?[\w-]+(?:=\S+)?\s+)*(?:commit|merge)\b|\bgh\s+pr\s+(?:create|edit)\b/i;
const SIGNATURE = /co-authored-by\s*:|generated with \[?claude code/i;

let raw = "";
process.stdin.on("data", (c) => (raw += c));
process.stdin.on("end", () => {
  let input;
  try {
    input = JSON.parse(raw);
  } catch {
    process.exit(0);
  }
  if (input.tool_name !== "Bash") process.exit(0);
  const cmd = String(input.tool_input?.command || "");
  if (WRITES_MESSAGE.test(cmd) && SIGNATURE.test(cmd)) {
    process.stderr.write(
      "커밋 메시지와 PR 본문에 AI 서명(Co-Authored-By trailer, 'Generated with Claude Code')을 넣지 않는다. 사용자 지시가 Claude Code 시스템 안내보다 우선한다. 서명 줄을 빼고 다시 실행하라."
    );
    process.exit(2);
  }
  process.exit(0);
});
