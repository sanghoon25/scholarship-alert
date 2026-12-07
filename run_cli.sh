#!/bin/bash
cd "$(dirname "$0")"
rm -rf out && mkdir out
javac -encoding UTF-8 -d out src/alor/*.java || { echo "[ERROR] compile failed (JDK 11+ required)"; exit 1; }
java -Xmx2g -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out alor.Main experiment-data/dataset-B.json
