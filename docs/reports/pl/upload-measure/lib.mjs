export const BASE = process.env.BASE || 'http://127.0.0.1:18090';
const C = 'measure-token', PW = 'Abcd1234!@#x';
const access = l => l.cookies.find(c => c.startsWith('access_token='))?.split(';')[0].slice(13);
const login = email => api(null, 'POST', '/api/auth/login', { email, password: PW });
export async function api(s, method, path, body, form) {
  const headers = { Cookie: `XSRF-TOKEN=${C}${s?.access ? `; access_token=${s.access}` : ''}`, 'X-XSRF-TOKEN': C };
  if (body !== undefined && !form) headers['Content-Type'] = 'application/json';
  const r = await fetch(BASE + path, { method, headers, body: form ?? (body === undefined ? undefined : JSON.stringify(body)) });
  if (r.status === 401 && s?.email && !form) { s.access = access(await login(s.email)); return api({ access: s.access }, method, path, body); }
  const t = await r.text(); let j; try { j = JSON.parse(t); } catch { j = t; }
  return { status: r.status, body: j, cookies: r.headers.getSetCookie() };
}
export async function member() {
  const email = `m${Date.now()}${Math.floor(Math.random() * 1e6)}@example.com`;
  const a = await api(null, 'POST', '/api/auth/signup', { email, password: PW });
  const l = await login(email);
  if (!access(l)) throw new Error(`login ${a.status} ${l.status} ${JSON.stringify(a.body)}`);
  return { email, access: access(l) };
}
export async function upload(s, name, content) {
  await api(s, 'GET', '/api/uploads'); // 만료된 토큰이면 여기서 다시 로그인
  const f = new FormData(); f.append('file', new Blob([content]), name);
  const t0 = Date.now(); const r = await api(s, 'POST', '/api/uploads', undefined, f);
  return { ...r, ms: Date.now() - t0 };
}
export async function wait(s, id, every = 500) {
  for (;;) {
    const r = await api(s, 'GET', '/api/uploads'); const u = r.body.data?.find(x => x.id === id);
    if (!u) return null;
    if (u.status === 'READY' || u.status === 'FAILED') return u;
    await new Promise(z => setTimeout(z, every));
  }
}
export const secs = u => (new Date(u.finishedAt) - new Date(u.createdAt)) / 1000;
export const usage = async s => (await api(s, 'GET', '/api/ai/usages')).body.data;
export async function categories(s) { return (await api(s, 'GET', '/api/categories')).body.data; }
export const H = '날짜,유형,금액,카테고리,메모,결제수단';
