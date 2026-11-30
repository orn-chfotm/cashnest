#!/usr/bin/env node
// PreToolUse hook (Agent): 사용자가 채택하지 않은 디자인 시안이 있으면 PL·PA 호출을 막는다.
const fs = require("fs");
const path = require("path");

const GATED = ["pl", "pa"];

function findProblems(designRoot) {
  if (!fs.existsSync(designRoot)) return [];
  const problems = [];
  for (const entry of fs.readdirSync(designRoot, { withFileTypes: true })) {
    if (!entry.isDirectory()) continue;
    const dir = path.join(designRoot, entry.name);
    if (!fs.existsSync(path.join(dir, "variants.json"))) continue;
    const selectionFile = path.join(dir, "selection.json");
    if (!fs.existsSync(selectionFile)) {
      problems.push(`${entry.name}: 채택 대기`);
      continue;
    }
    try {
      const selection = JSON.parse(fs.readFileSync(selectionFile, "utf8"));
      // selected: null 은 사용자가 폐기한 라운드
      if (selection.selected === null) continue;
      const manifest = JSON.parse(fs.readFileSync(path.join(dir, "variants.json"), "utf8"));
      if (!manifest.variants.some((v) => v.id === selection.selected)) {
        problems.push(`${entry.name}: selection.json의 selected가 시안에 없는 값이다`);
      }
    } catch (e) {
      problems.push(`${entry.name}: 채택 정보를 읽을 수 없다 (${e.message})`);
    }
  }
  return problems;
}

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
  if (!GATED.includes(input.tool_input?.subagent_type)) process.exit(0);
  const dir = process.env.CLAUDE_PROJECT_DIR || input.cwd || process.cwd();
  const root = dir.replace(/[\\/]\.claude[\\/]worktrees[\\/].*$/i, "");
  let problems;
  try {
    problems = findProblems(path.join(root, "docs/artifacts/design"));
  } catch (e) {
    deny(`디자인 채택 상태를 확인할 수 없어 차단했다: ${e.message}`);
  }
  if (problems.length) {
    deny(
      `디자인 시안이 채택되지 않아 ${input.tool_input.subagent_type} 호출을 차단했다.\n- ${problems.join("\n- ")}\n` +
        "시안(docs/artifacts/design/<topic>/compare.html)을 사용자에게 보여주고 채택을 받는다. " +
        "selection.json은 사용자의 답을 받은 메인 세션만 기록한다. 서브에이전트는 작업을 멈추고 상위에 보고한다.",
    );
  }
  process.exit(0);
});
