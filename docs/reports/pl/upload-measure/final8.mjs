import fs from 'fs'; import { api, member, upload, wait, usage, secs } from './lib.mjs';
const NUM = /220-456-778899|330-12-987654|110-123-456789|5521-33|1234-5678|02-555-0199/;
const amounts = { 'bank.xlsx': 8, 'bank2.xlsx': 6, 'bank3.xlsx': 7, 'card1.xlsx': 5, 'card2.xlsx': 5 };
const want = { 'bank.xlsx': 'I1000 E2000 E3000 E4000 I5000 E6000 E7000 E8000', 'bank2.xlsx': 'I2500000 E9500 E43200 E4000 E15800 I30000', 'bank3.xlsx': 'E55000 I120000 E6100 E4000 E27000 I310 E18900', 'card1.xlsx': 'E4500 E38200 E4000 E15000 E240000', 'card2.xlsx': 'E7000 E3200 E4000 E28000 E5100' };
const kindOf = i => { const q = read(i, 'req').messages.at(-1).content, s = typeof q === 'string' ? q : JSON.stringify(q); return /"rows"/.test(s) ? '열' : /"merchants"/.test(s) ? '카테고리' : '중복'; };
const seen = () => fs.existsSync('cap8') ? fs.readdirSync('cap8').filter(n => n.endsWith('res.json')).length : 0;
const read = (i, k) => JSON.parse(fs.readFileSync(`cap8/${i}.${k}.json`, 'utf8')), tally = {};
for (let round = 1; round <= 6; round++) for (const n of Object.keys(amounts)) { if (round > 3 && n !== 'bank.xlsx') continue;
  const b = await member(), E = (await api(b, 'GET', '/api/categories?type=EXPENSE')).body.data[0].id;
  await api(b, 'POST', '/api/ledgers', { type: 'EXPENSE', categoryId: E, amount: 4000, ledgerDate: '2026-12-04', memo: '가상이체 110-123-456789', paymentMethod: '신한 1234-5678' });
  const from = seen(), u = await upload(b, n, fs.readFileSync('files/' + n)), id = u.body.data.id, r = await wait(b, id, 1000), to = seen();
  let c = {}, content = ''; if (to > from && kindOf(from + 1) === '열') { content = read(from + 1, 'res').choices?.[0].message.content ?? ''; try { c = JSON.parse(content); } catch {} }
  const isNull = v => v == null || /^\s*(null)?\s*$/i.test(v);
  const kind = r.status === 'READY' ? '성공' : r.failureCode === 'COLUMNS_NOT_RECOGNIZED' && isNull(c.dateColumn) ? '날짜 열 없음' : '그 밖의 실패 ' + r.failureCode;
  const text = Object.entries(c).filter(([, v]) => typeof v === 'string' && /^\s*null\s*$/i.test(v)).map(([k]) => k);
  (tally[n] ??= {})[kind] = (tally[n][kind] ?? 0) + 1; if (text.length) tally[n]['글자 null이 든 답'] = (tally[n]['글자 null이 든 답'] ?? 0) + 1;
  console.log(new Date().toTimeString().slice(0, 8), round, n, kind, secs(r) + 's', '호출', to - from, Array.from({ length: to - from }, (_, i) => kindOf(from + 1 + i)).join('+') || '없음', '사용', (await usage(b)).items[0].used, '글자null', text.join(',') || '-', '| 머리글', c.headerRow, c.typeRule, !Object.keys(c).length ? '열을 묻지 않음' : ['date', 'amount', 'type', 'memo', 'paymentMethod', 'withdrawal', 'deposit'].map(k => k + '=' + JSON.stringify(c[k + 'Column'])).join(' '));
  if (r.status !== 'READY') continue;
  const cs = (await api(b, 'GET', `/api/uploads/${id}`)).body.data.candidates;
  const got = cs.map(x => (x.type?.[0] ?? '-') + x.amount).join(' ');
  const verdict = got === want[n] ? '모두 맞음' : got.replace(/[-EI](?=\d)/g, '') === want[n].replace(/[EI]/g, '') ? (cs.some(x => x.type) ? '금액 맞음, 유형 다름' : '금액 맞음, 유형 빔') : '금액 틀림';
  tally[n][verdict] = (tally[n][verdict] ?? 0) + 1; (tally[n].초 ??= []).push(secs(r)); (tally[n].호출 ??= []).push(to - from);
  console.log('   판정', verdict, '|', got, '| 결제수단', [...new Set(cs.map(x => x.paymentMethod))].join(','), '| 메모', cs.map(x => x.memo).join(','), '| 카테고리', cs.map(x => x.categoryRecommended ? 1 : 0).join(''));
  console.log('   후보', cs.length + '/' + amounts[n], '오류', r.errorCount, '중복', r.duplicateCount, r.duplicateCheck, '유형', cs.map(x => x.type?.[0] ?? '-').join(''), JSON.stringify(cs.find(x => x.amount === 4000)));
  for (let i = from + 1; i <= to; i++) { const q = read(i, 'req').messages.at(-1).content, s = typeof q === 'string' ? q : JSON.stringify(q); const dup = !/"rows"|"merchants"/.test(s); console.log('   요청', i - from, dup ? '중복 확인' : /"rows"/.test(s) ? '열 찾기' : '카테고리', '원래 번호', NUM.test(s) ? '있음!!' : '없음', dup ? s.slice(0, 500) : ''); } }
console.log(JSON.stringify(tally, null, 1));
