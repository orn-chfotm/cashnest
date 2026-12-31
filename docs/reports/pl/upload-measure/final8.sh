cd "$(dirname "$0")"; export JAVA="${JAVA:-java}" JAR="${JAR:?실행할 jar의 절대 경로를 JAR로 지정한다}"
node -e "const c=require('crypto'),f=require('fs');f.writeFileSync('secret.txt',c.randomBytes(48).toString('base64'));f.writeFileSync('dbpw.txt',c.randomBytes(12).toString('hex'))"
MSYS_NO_PATHCONV=1 docker run -d --name cashnest-upload-measure -p 127.0.0.1:55433:5432 -e POSTGRES_USER=measure -e POSTGRES_DB=measure -e POSTGRES_PASSWORD="$(cat dbpw.txt)" postgres:16-alpine | cut -c1-12; sleep 8
rm -rf cap8 final8.log; node proxy8.mjs > proxy8.log 2>&1 & PP=$!
./server.sh ollama final8.log --cashnest.ai.ollama.base-url=http://127.0.0.1:18091/v1 &
for i in $(seq 90); do grep -q "Started Cashnest\|FAILED TO\|^exit=" final8.log 2>/dev/null && break; sleep 1; done
date +%T; node final8.mjs; cat proxy8.log; date +%T
taskkill //F //PID $(grep -o 'with PID [0-9]*' final8.log | awk '{print $3}') | tail -1; kill $PP
docker rm -f -v cashnest-upload-measure
rm -f secret.txt dbpw.txt
echo "로그 속 내용 $(grep -cE 'PRIVATE|가상|110-123|220-456|330-12|1234-5678|5521-33|bank[23]?.xlsx|card[12].xlsx' final8.log)"; grep -E 'ERROR|processing failed' final8.log | cut -c1-200
