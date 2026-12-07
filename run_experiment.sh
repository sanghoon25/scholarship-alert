#!/bin/bash
cd "$(dirname "$0")"
rm -rf out && mkdir out
javac -encoding UTF-8 -d out src/alor/*.java || { echo "[ERROR] compile failed (JDK 11+ required)"; exit 1; }
if [ $# -eq 0 ]; then set -- experiment-data/dataset-B.json; fi
java -Xmx2g -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out alor.ScholarshipExperiment "$@"
echo "Done. Result files: scholarship_exp1.xlsx, scholarship_exp2.xlsx"
