#!/usr/bin/env node
// CTO 단계 콜백: 기술 결정(근거·대안)과 수정한 문서를 확인한다.
const { runStep, hasText, fileExists, checkResult } = require("../lib/step-common");

runStep({
  step: "cto",
  checks: ["decision", "docs"],
  validate(block, ctx) {
    const errors = [];
    if (checkResult(block, "decision") === "pass") {
      const decisions = Array.isArray(block.decisions) ? block.decisions : [];
      if (!decisions.length) errors.push("decisions에 결정 내용이 필요하다");
      if (decisions.some((d) => !hasText(d?.decision) || !hasText(d?.why) || !hasText(d?.alternatives))) {
        errors.push("decisions의 각 항목에는 decision, why, alternatives(대안과 트레이드오프)가 필요하다");
      }
    }
    if (checkResult(block, "docs") === "pass") {
      const files = Array.isArray(block.files) ? block.files : [];
      if (!files.length) errors.push("files에 수정한 문서 경로가 필요하다 (수정이 없으면 docs는 na)");
      for (const f of files) if (!fileExists(ctx, f)) errors.push(`수정했다고 적은 파일이 없다: ${f}`);
    }
    return errors;
  },
  feedback(block) {
    const sections = (block.decisions || []).map(
      (d) => `**결정:** ${d.decision}\n- 근거: ${d.why}\n- 대안·트레이드오프: ${d.alternatives}`,
    );
    if (block.files?.length) sections.push("**수정한 문서:**\n" + block.files.map((f) => `- ${f}`).join("\n"));
    return { sections };
  },
});
