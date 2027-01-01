// 없는 업로드 id의 화면이 안내 문구를 그리는지 본다.
import { member } from './lib.mjs';
const s = await member();
const r = await fetch(process.env.BASE + '/uploads/999999', { headers: { Cookie: `access_token=${s.access}` } });
const h = await r.text();
console.log(`GET /uploads/999999 ${r.status} 안내:${h.includes('이미 저장했거나 보관 기간이 지난 결과입니다') ? 'O' : 'X'} noindex:${h.includes('noindex') ? 'O' : 'X'}`);
