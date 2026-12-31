#!/bin/bash
# usage: server.sh <provider> <log> [추가 인자]   (JAVA, JAR 환경 변수 필요)
cd "$(dirname "$0")"
P=$1; L=$2; shift 2
export JWT_SECRET="$(cat secret.txt)" SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:55433/measure SPRING_DATASOURCE_USERNAME=measure SPRING_DATASOURCE_PASSWORD="$(cat dbpw.txt)"
"$JAVA" -Xmx512m $JOPT -jar "$JAR" --server.port=18090 --server.address=127.0.0.1 --cashnest.ai.provider=$P "$@" > "$L" 2>&1 &
wait $!; echo "exit=$?" >> "$L"
