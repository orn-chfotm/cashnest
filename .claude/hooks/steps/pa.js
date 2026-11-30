#!/usr/bin/env node
// PA 단계 콜백: 브랜치·커밋을 확인하고 변경 파일을 git에서 직접 뽑는다.
const { runStep, git, checkResult } = require("../lib/step-common");

runStep({
  step: "pa",
  checks: ["acceptance", "build", "test", "scope", "design-match", "commit"],
  validate(block, ctx) {
    if (checkResult(block, "commit") !== "pass") {
      return block.status === "success" ? ["success라면 commit 항목이 pass여야 한다"] : [];
    }
    if (!block.branch || !block.commit) return ["branch와 commit(해시)이 필요하다"];
    if (git(ctx, ["rev-parse", "--verify", "--quiet", `refs/heads/${block.branch}`]) === null) {
      return [`브랜치가 없다: ${block.branch}`];
    }
    if (git(ctx, ["merge-base", "--is-ancestor", block.commit, `refs/heads/${block.branch}`]) === null) {
      return [`커밋 ${block.commit}이 ${block.branch}에 없다`];
    }
    return [];
  },
  feedback(block, ctx) {
    if (checkResult(block, "commit") !== "pass") return {};
    const base = block.branch.replace(/-PA\d+$/, "");
    const files = base === block.branch ? null : git(ctx, ["diff", "--name-only", `${base}...${block.branch}`]);
    const sections = [`**브랜치:** \`${block.branch}\` (커밋 \`${block.commit}\`)`];
    sections.push(
      files
        ? `**변경 파일 (${base} 대비, git 기준):**\n` + files.split("\n").map((f) => `- ${f}`).join("\n")
        : `**변경 파일:** ${base} 대비 목록을 확인할 수 없다`,
    );
    return { sections };
  },
});
