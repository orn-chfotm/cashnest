#!/bin/bash
# Next.js 프록시를 거친 파일 전송 크기 확인. usage: JAVA=.. JAR=.. FE=<cashnest-frontend 절대 경로> proxy-size.sh
cd "$(dirname "$0")"
node -e "const c=require('crypto'),f=require('fs');f.writeFileSync('secret.txt',c.randomBytes(48).toString('base64'));f.writeFileSync('dbpw.txt',c.randomBytes(12).toString('hex'))"
docker run -d --name cashnest-upload-measure -p 127.0.0.1:55433:5432 -e POSTGRES_USER=measure -e POSTGRES_DB=measure -e POSTGRES_PASSWORD="$(cat dbpw.txt)" postgres:16-alpine | cut -c1-12; sleep 8
rm -f proxy-size-be.log proxy-size-fe.log
./server.sh mock proxy-size-be.log &
for i in $(seq 90); do grep -q "Started Cashnest\|FAILED TO\|^exit=" proxy-size-be.log 2>/dev/null && break; sleep 1; done
(cd "$FE" && BE_INTERNAL_URL=http://127.0.0.1:18090 exec node_modules/.bin/next start -H 127.0.0.1 -p 18092) > proxy-size-fe.log 2>&1 & FP=$!
for i in $(seq 30); do curl -s -o /dev/null http://127.0.0.1:18092/login && break; sleep 1; done
date +%T; BASE=http://127.0.0.1:18092 node "${SCRIPT:-proxy-size.mjs}"; date +%T
echo "--- next 로그의 오류"; grep -iE "error|body|exceed" proxy-size-fe.log | cut -c1-200
kill $FP; kill $(grep -o 'with PID [0-9]*' proxy-size-be.log | awk '{print $3}')
sleep 2; docker rm -f -v cashnest-upload-measure
rm -f secret.txt dbpw.txt
