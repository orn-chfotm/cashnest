#!/usr/bin/env node
// PreToolUse hook: 보호 경로는 cto 에이전트(와 메인 세션=사용자)만 수정할 수 있다.
const PROTECTED = [
  /^docs\/project\//,
  /^docs\/ai-process\//,
  /^docs\/ai-feedback\//,
  /^docs\/README\.md$/,
  /^CLAUDE\.md$/,
  /^cashnest-(backend|frontend)\/docs\//,
  /^cashnest-(backend|frontend)\/CLAUDE\.md$/,
  /^\.claude\/(?!worktrees\/)/,
];
const ALLOWED_AGENT = "cto";

let raw = "";
process.stdin.on("data", (c) => (raw += c));
process.stdin.on("end", () => {
  let input;
  try {
    input = JSON.parse(raw);
  } catch {
    process.exit(0);
  }
  const agent = input.agent_type;
  if (!agent || agent === ALLOWED_AGENT) process.exit(0);

  const target = input.tool_input && (input.tool_input.file_path || input.tool_input.notebook_path);
  if (!target) process.exit(0);

  let p = String(target).replace(/\\/g, "/");
  const root = String(input.cwd || process.env.CLAUDE_PROJECT_DIR || "").replace(/\\/g, "/");
  // worktree 경로(.claude/worktrees/<name>/)와 프로젝트 루트를 벗겨 상대 경로로 만든다
  p = p.replace(/^.*?\.claude\/worktrees\/[^/]+\//, "");
  if (root && p.toLowerCase().startsWith(root.toLowerCase() + "/")) p = p.slice(root.length + 1);

  if (PROTECTED.some((re) => re.test(p))) {
    process.stderr.write(
      `'${p}'는 CTO만 수정할 수 있다. 수정이 필요하면 PL을 통해 CTO에게 요청하라. 보고서/산출물은 docs/reports/, docs/artifacts/ 에 작성한다.`
    );
    process.exit(2);
  }
  process.exit(0);
});
