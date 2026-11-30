#!/usr/bin/env node
// PL 단계 콜백: 통합 결과와 사용자가 검수할 브랜치를 확인한다.
const { runStep, git, checkResult } = require("../lib/step-common");

const branchExists = (ctx, name) => git(ctx, ["rev-parse", "--verify", "--quiet", `refs/heads/${name}`]) !== null;

runStep({
  step: "pl",
  checks: ["task-split", "merge", "build", "test", "protected-diff"],
  validate(block, ctx) {
    if (checkResult(block, "merge") === "pass" && (!block.branch || !branchExists(ctx, block.branch))) {
      return [`branch에 적은 통합 브랜치가 없다: ${block.branch || "(비어 있음)"}`];
    }
    return [];
  },
  feedback(block, ctx) {
    if (!block.branch || !branchExists(ctx, block.branch)) return {};
    const sections = [`**검수할 브랜치:** \`${block.branch}\``];
    const files = git(ctx, ["diff", "--name-only", `develop...${block.branch}`]);
    if (files) sections.push("**develop 대비 변경 파일:**\n" + files.split("\n").map((f) => `- ${f}`).join("\n"));
    return { sections };
  },
});
