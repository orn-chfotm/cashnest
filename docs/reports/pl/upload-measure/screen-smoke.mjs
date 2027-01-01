// 통합본 로컬 실행 확인: Next.js(next start)를 거쳐 화면 HTML과 API 흐름을 본다. BASE는 next 주소다.
import { api, member, upload, wait } from './lib.mjs';

const page = async (s, path) => {
  const r = await fetch(process.env.BASE + path, { headers: { Cookie: `access_token=${s.access}` }, redirect: 'manual' });
  return { status: r.status, html: await r.text() };
};
const has = (html, words) => words.map(w => `${w}:${html.includes(w) ? 'O' : 'X'}`).join(' ');
const s = await member();

let p = await page(s, '/uploads');
console.log(`GET /uploads(빈 목록) ${p.status} ${has(p.html, ['템플릿', 'AI'])}`);
p = await page(s, '/calendar');
console.log(`GET /calendar(0건) ${p.status} ${has(p.html, ['가져오기', '확인할 업로드'])}`);

const csv = Buffer.from('날짜,금액,메모\n2026-12-01,1000,가상 메모\n');
const u = await upload(s, 'bank.csv', csv);
console.log(`POST /api/uploads ${u.status} status=${u.body.data?.status}`);
const done = await wait(s, u.body.data.id);
console.log(`처리 결과 ${done?.status} candidateCount=${done?.candidateCount ?? '-'} duplicateCheck=${done?.duplicateCheck ?? '-'}`);

p = await page(s, '/uploads');
console.log(`GET /uploads(1건) ${p.status} ${has(p.html, ['bank.csv', `/uploads/${u.body.data.id}`])}`);
p = await page(s, '/calendar');
console.log(`GET /calendar(확인 대기 1건) ${p.status} ${has(p.html, ['확인할 업로드 1건'])}`);
p = await page(s, `/uploads/${u.body.data.id}`);
console.log(`GET /uploads/{id} ${p.status} ${has(p.html, ['날짜순', '카테고리별', '저장'])}`);
p = await page(s, '/uploads/999999');
console.log(`GET /uploads/999999 ${p.status}`);

const d = await api(s, 'GET', `/api/uploads/${u.body.data.id}`);
const cands = d.body.data?.candidates ?? [];
console.log(`후보 ${cands.length}건`);
const items = cands.filter(c => c.type && c.categoryId && c.ledgerDate && c.amount).map(c => ({
  type: c.type, ledgerDate: c.ledgerDate, amount: c.amount, categoryId: c.categoryId, memo: c.memo, paymentMethod: c.paymentMethod,
}));
if (items.length) {
  const sv = await api(s, 'POST', `/api/uploads/${u.body.data.id}/ledgers`, { items });
  console.log(`저장 ${sv.status} savedCount=${sv.body.data?.savedCount}`);
  const again = await api(s, 'POST', `/api/uploads/${u.body.data.id}/ledgers`, { items });
  console.log(`다시 저장 ${again.status} code=${again.body.code}`);
} else {
  console.log(`저장할 후보 없음 keys=${Object.keys(cands[0] ?? {}).join(',')}`);
}
