#!/usr/bin/env node
// PreToolUse hook (Edit|Write|NotebookEdit|Bash)
// 1) 보호 경로는 cto 에이전트(와 메인 세션=사용자)만 수정할 수 있다.
// 2) reviewer 에이전트는 읽기 전용이다. docs/reports/review/ 보고서 작성만 허용한다.
// Bash 검사는 명령 문자열 휴리스틱이라 우회가 가능하다. 최종 방어선은 PL의 병합 전 git diff 확인이다.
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
// Bash 명령 문자열 안에서 보호 경로를 찾는 패턴 (상대/절대 경로 모두)
const PROTECTED_IN_CMD = [
  /(^|[\s"'=:(\/])(?:\.\/)?docs\/(?:project|ai-process|ai-feedback)\//,
  /(^|[\s"'=:(\/])(?:\.\/)?docs\/README\.md/,
  /(^|[\s"'=:(\/])CLAUDE\.md/,
  /\.claude\/(?!worktrees\/)/,
  /cashnest-(?:backend|frontend)\/docs\//,
];
// Windows는 대소문자를 구분하지 않으므로 경로 패턴은 모두 대소문자 무시
const ci = (list) => list.map((r) => new RegExp(r.source, "i"));
const PROTECTED_CI = ci(PROTECTED);
const PROTECTED_IN_CMD_CI = ci(PROTECTED_IN_CMD);
// Bash 명령 안의 경로 우회 표기(`/./`, `//`, `a/../`)를 접는다
const cleanCmd = (s) => {
  let c = s;
  for (let i = 0; i < 5; i++) {
    c = c.replace(/\/\.(?=\/)/g, "").replace(/\/{2,}/g, "/").replace(/[^\/\s"'=:]+\/\.\.\//g, "");
  }
  return c;
};
const FILE_WRITE =
  /(?:^|[\s;&|(`])(?:rm|rmdir|mv|cp|tee|touch|truncate|ln|dd|install|mkdir|chmod|chown)(?=\s)|\b(?:sed|perl)\b[^|;&]*\s-[a-zA-Z]*i|\b(?:Set-Content|Add-Content|Out-File|Remove-Item|Move-Item|Copy-Item|New-Item|Clear-Content)\b|\bgit\s+(?:-\S+\s+)*(?:checkout|restore|reset|rm|mv|apply|clean|stash)\b/i;
const GIT_WRITE =
  /\bgit\s+(?:-\S+\s+)*(?:add|commit|checkout|switch|reset|restore|merge|rebase|push|pull|apply|stash|cherry-pick|rm|mv|clean|am|revert|tag)\b/;

function deny(msg) {
  process.stderr.write(msg);
  process.exit(2);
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
  const agent = input.agent_type;
  if (!agent) process.exit(0);

  // 디자인 채택 기록은 사용자의 결정이다. cto를 포함한 모든 서브에이전트의 쓰기를 막는다
  const SELECTION_MSG = "selection.json(디자인 채택 기록)은 사용자의 답을 받은 메인 세션만 쓸 수 있다. 채택이 필요하면 작업을 멈추고 상위에 보고하라.";
  const requested = input.tool_input || {};
  if (input.tool_name === "Bash") {
    const c = cleanCmd(String(requested.command || "").replace(/\\/g, "/"));
    if (/selection\.json/i.test(c) && (FILE_WRITE.test(c) || /\d*>>?\s*["']?[^\s;&|)<>]*selection\.json/i.test(c))) {
      deny(SELECTION_MSG);
    }
  } else {
    const file = require("path").posix.normalize(String(requested.file_path || requested.notebook_path || "").replace(/\\/g, "/"));
    if (/(^|\/)docs\/artifacts\/design\/[^/]+\/selection\.json$/i.test(file)) deny(SELECTION_MSG);
  }

  if (agent === "cto") process.exit(0);

  const root = String(input.cwd || process.env.CLAUDE_PROJECT_DIR || "").replace(/\\/g, "/");
  const rel = (target) => {
    // `.`, `..`, `//` 같은 우회 표기를 먼저 정규화한다
    let p = require("path").posix.normalize(String(target).replace(/\\/g, "/"));
    // worktree 경로(.claude/worktrees/<name>/)와 프로젝트 루트를 벗겨 상대 경로로 만든다
    p = p.replace(/^.*?\.claude\/worktrees\/[^/]+\//i, "");
    if (root && p.toLowerCase().startsWith(root.toLowerCase() + "/")) p = p.slice(root.length + 1);
    return p.replace(/^\.\//, "");
  };
  const isProtected = (p) => PROTECTED_CI.some((re) => re.test(p));
  const protectedMsg = (p) =>
    `'${p}'는 CTO만 수정할 수 있다. 수정이 필요하면 PL을 통해 CTO에게 요청하라. 보고서/산출물은 docs/reports/, docs/artifacts/ 에 작성한다.`;
  const READONLY_MSG = "Reviewer는 읽기 전용이다. 코드를 수정하지 말고 지적만 하라. 보고서는 docs/reports/review/ 에만 쓸 수 있다.";

  const tool = input.tool_name;
  const ti = input.tool_input || {};

  if (tool === "Bash") {
    const cmd = cleanCmd(String(ti.command || "").replace(/\\/g, "/"));
    const targets = [];
    const re = /\d*>>?\s*([^\s;&|)<>]+)/g;
    let m;
    while ((m = re.exec(cmd))) {
      const t = m[1].replace(/^["']|["']$/g, "");
      if (t !== "/dev/null") targets.push(t);
    }
    if (agent === "reviewer" && (targets.length || FILE_WRITE.test(cmd) || GIT_WRITE.test(cmd))) {
      deny(READONLY_MSG);
    }
    const hit = targets.map(rel).find(isProtected);
    if (hit) deny(protectedMsg(hit));
    if (FILE_WRITE.test(cmd) && PROTECTED_IN_CMD_CI.some((r) => r.test(cmd))) {
      deny("보호 경로(docs/project, docs/ai-process, docs/ai-feedback, 각 CLAUDE.md, 각 영역 docs, .claude)를 변경하는 명령으로 보여 차단했다. CTO만 수정할 수 있다. 읽기 목적이면 쓰기 명령 없이 다시 실행하라.");
    }
    process.exit(0);
  }

  const target = ti.file_path || ti.notebook_path;
  if (!target) process.exit(0);
  const p = rel(target);
  if (agent === "reviewer" && !p.startsWith("docs/reports/review/")) deny(READONLY_MSG);
  if (isProtected(p)) deny(protectedMsg(p));
  process.exit(0);
});
