#!/usr/bin/env node
// Codex(codex)나 Gemini(agy)를 부르기 전에 남은 사용 한도를 확인한다. 조회에는 토큰을 쓰지 않는다.
// 사용: node .claude/scripts/ai-quota.js codex|gemini
// 출력 첫 단어와 종료 코드: available(0) 호출한다, exhausted(10) Claude가 이어받는다, unknown(2) 확인하지 못했다
const { spawn } = require("child_process");

const TIMEOUT_MS = 90000; // agy 조회는 평소에도 20초 넘게 걸릴 수 있다
const EXIT = { available: 0, unknown: 2, exhausted: 10 };

const localTime = (ms) => (Number.isFinite(ms) ? new Date(ms).toLocaleString("ko-KR") : "알 수 없음");

/** 한도 구간 목록으로 상태를 정한다. 한 구간이라도 남은 양이 없으면 소진이다. */
function judge(windows, blocked = false) {
  if (blocked || windows.some((w) => w.remaining <= 0)) return { status: "exhausted", windows };
  const known = windows.length > 0 && windows.every((w) => Number.isFinite(w.remaining));
  return { status: known ? "available" : "unknown", windows };
}

function judgeCodex(result) {
  const limits = result?.rateLimits || {};
  const windows = [limits.primary, limits.secondary].filter(Boolean).map((w) => ({
    name: `${w.windowDurationMins / 60}시간`,
    remaining: 100 - w.usedPercent,
    resetsAt: w.resetsAt * 1000,
  }));
  // 구간을 다 써도 크레딧이 있으면 계속 쓸 수 있다. 지출 제한까지 걸렸으면 쓸 수 있는지 알 수 없다
  if (limits.credits?.unlimited || limits.credits?.hasCredits) {
    return { status: limits.spendControlReached ? "unknown" : "available", windows };
  }
  const blocked = result?.ordinaryUsageAllowed === false || !!limits.rateLimitReachedType || !!limits.spendControlReached;
  return judge(windows, blocked);
}

function judgeGemini(output) {
  const groups = output?.command?.data?.groups || [];
  const buckets = groups.filter((g) => /gemini/i.test(g.name)).flatMap((g) => g.buckets || []);
  return judge(
    buckets.map((b) => ({ name: b.window, remaining: typeof b.remaining_fraction === "number" ? b.remaining_fraction * 100 : NaN, resetsAt: Date.parse(b.reset_time) })),
  );
}

/** 명령을 실행하고, onLine이 값을 돌려주면 그 값으로 끝낸다. 결과를 내고 종료하지 않는 경우가 있어 종료를 기다리지 않는다. */
function run(command, args, options, onLine, first) {
  return new Promise((resolve, reject) => {
    const child = spawn(command, args, { stdio: ["pipe", "pipe", "ignore"], ...options });
    const send = (message) => child.stdin.write(`${JSON.stringify(message)}\n`);
    const finish = (settle, value) => {
      clearTimeout(timer);
      child.stdin.end();
      if (!options.shell) child.kill();
      settle(value);
    };
    const timer = setTimeout(() => finish(reject, new Error("응답 시간 초과")), TIMEOUT_MS);
    let buffer = "";
    child.stdin.on("error", () => {});
    child.on("error", (e) => finish(reject, e));
    child.on("close", (code) => finish(reject, new Error(`결과 없이 종료됨(종료 코드 ${code})`)));
    child.stdout.on("data", (chunk) => {
      buffer += chunk;
      const lines = buffer.split("\n");
      buffer = lines.pop();
      for (const line of lines) {
        let message;
        try {
          message = JSON.parse(line);
        } catch {
          continue;
        }
        let value;
        try {
          value = onLine(message, send);
        } catch {
          return finish(reject, new Error("응답 형식이 예상과 다름"));
        }
        if (value) return finish(resolve, value);
      }
    });
    if (first) send(first);
  });
}

const readers = {
  // Windows의 codex는 .cmd 파일이라 shell로 실행한다. 표준 입력을 닫으면 스스로 끝난다
  codex: () =>
    run(
      "codex app-server",
      [],
      { shell: true },
      (message, send) => {
        if (message.error) return { status: "unknown", reason: message.error.message, windows: [] };
        if (message.id === 1) {
          send({ method: "initialized" });
          send({ id: 2, method: "account/rateLimits/read" });
        }
        return message.id === 2 ? judgeCodex(message.result) : null;
      },
      { id: 1, method: "initialize", params: { clientInfo: { name: "ai-quota", version: "1.0.0" } } },
    ),
  gemini: () => run("agy", ["usage", "--json"], {}, judgeGemini),
};

async function main() {
  const target = process.argv[2];
  if (!readers[target]) {
    console.error("사용: node .claude/scripts/ai-quota.js codex|gemini");
    process.exit(1);
  }
  const result = await readers[target]().catch((e) => ({ status: "unknown", reason: e.message, windows: [] }));
  const detail = result.windows.map(
    (w) => `${w.name} 한도 ${Number.isFinite(w.remaining) ? `${Math.floor(w.remaining)}% 남음` : "확인 못 함"}, 초기화 ${localTime(w.resetsAt)}`,
  );
  console.log([result.status, target, ...detail, result.reason].filter(Boolean).join(" | "));
  process.exit(EXIT[result.status]);
}

if (require.main === module) main();
module.exports = { judgeCodex, judgeGemini };
