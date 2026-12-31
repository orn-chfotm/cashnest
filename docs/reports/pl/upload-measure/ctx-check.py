# 컨텍스트 초과 거절과 형식 강제 확인. 사용: python3 -I ctx-check.py <줄 수>. 가상 메모만 보낸다

import json,sys,urllib.request,time
n=int(sys.argv[1])
lines="\n".join(f"{i+1}. 가상메모 김밥{i} 4500원 버스 1500원 세제 8900원 커피 3000원" for i in range(n))
body={"model":"qwen3.5:4b","reasoning_effort":"none","messages":[{"role":"user","content":"다음 메모를 분류해 JSON으로 답하라.\n"+lines}],
 "response_format":{"type":"json_schema","json_schema":{"name":"r","strict":True,"schema":{"type":"object","properties":{"n":{"type":"integer"}},"required":["n"],"additionalProperties":False}}}}
data=json.dumps(body,ensure_ascii=False).encode()
req=urllib.request.Request("http://127.0.0.1:11434/v1/chat/completions",data=data,headers={"Content-Type":"application/json","Authorization":"Bearer ollama"})
t=time.time()
try:
  r=urllib.request.urlopen(req,timeout=600); s=r.status; out=r.read().decode()
except urllib.error.HTTPError as e:
  s=e.code; out=e.read().decode()
print("lines",n,"bytes",len(data),"status",s,"sec",round(time.time()-t,1))
j=json.loads(out) if s==200 else None
print(out[:300] if not j else (j["usage"], j["choices"][0]["finish_reason"], len(j["choices"][0]["message"]["content"]), j["choices"][0]["message"]["content"][:120]))
