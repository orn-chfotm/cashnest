// Next.js 프록시(rewrites)를 거친 파일 전송 크기 확인. BASE는 next start 주소다.
import { member, upload, wait } from './lib.mjs';
import { deflateSync, crc32 } from 'node:zlib';
import { randomBytes } from 'node:crypto';

function chunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type), data]);
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td) >>> 0);
  return Buffer.concat([len, td, crc]);
}
// 잡음 PNG에 tEXt 채움 조각을 더해 정확한 바이트 수를 맞춘다
function png(total) {
  const w = 1200, h = 1200;
  const raw = randomBytes((w * 3 + 1) * h);
  for (let y = 0; y < h; y++) raw[y * (w * 3 + 1)] = 0;
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 2;
  const head = Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', deflateSync(raw, { level: 0 }))]);
  const end = chunk('IEND', Buffer.alloc(0));
  const text = Buffer.alloc(total - head.length - end.length - 12, 0x61); text.write('Comment\0', 0);
  const out = Buffer.concat([head, chunk('tEXt', text), end]);
  if (out.length !== total) throw new Error(`size ${out.length}`);
  return out;
}
const sheet = n => { const b = Buffer.alloc(n, 0x20); b.write('날짜,금액,메모\n2026-12-01,1000,가상\n'); return b; };

const s = await member();
const cases = [
  ['photo-10MB.png', png(10 * 1024 * 1024)],
  ['photo-11MB.png', png(11 * 1024 * 1024)],
  ['sheet-5MB-plus-1.csv', sheet(5 * 1024 * 1024 + 1)],
  ['sheet-5MB-plus-1.xlsx', sheet(5 * 1024 * 1024 + 1)],
];
for (const [name, content] of cases) {
  const r = await upload(s, name, content);
  console.log(`${name}\tbytes=${content.length}\tstatus=${r.status}\tcode=${r.body?.code ?? '-'}\tms=${r.ms}\tmessage=${r.body?.message ?? '-'}`);
  if (r.status === 201 || r.status === 200) {
    const done = await wait(s, r.body.data.id);
    console.log(`  accepted id=${r.body.data.id} final=${done?.status} failureCode=${done?.failureCode ?? '-'}`);
  }
}
