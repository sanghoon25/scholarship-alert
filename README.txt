[장학공지 키워드 탐색 비교 실험]  Brute Force / KMP / Rabin-Karp / Boyer-Moore2 / Aho-Corasick

1. 준비물: JDK 11 이상(IntelliJ를 쓰고 있다면 이미 있습니다). 그 외 다운로드는 필요 없습니다(Gson 불필요, 데이터 포함).
2. zip을 풀고 아래 파일을 더블클릭(또는 터미널에서 실행)하면 됩니다.

   run_experiment.bat  (Mac/Linux: ./run_experiment.sh)
     → 실험 1(글의 개수 변화) + 실험 2(선택 사항 하나씩 늘리기)를 예열 2회 + 측정 5회로 자동 실행합니다.
     → 약 10분 걸립니다. 실험 중 다른 작업을 할 경우 시간 측정 결과에 영향이 갈 수 있습니다. 결과: 화면 출력 + scholarship_exp1.xlsx, scholarship_exp2.xlsx (이 폴더에 생성)
     → 일부만 빠르게 확인: run_experiment.bat dataset-B.json 2 5 2 2026-11   (실험2만, 2026-11 데이터)
        인자 순서: 데이터경로 예열횟수 측정횟수 실험(1/2/all) 실험2데이터(연도/월/all)

   run_cli.bat  (Mac/Linux: ./run_cli.sh)
     → 한 학생의 정보를 직접 입력해서 후보 글 제목을 보는 CLI입니다.
       5개 알고리즘 결과가 한 번에 나오고 scholarship_result_날짜_시간.xlsx 로도 저장됩니다.

3. 실행 중에는 결과 엑셀 파일을 열어 두지 마세요(저장이 안 됩니다).
4. IntelliJ에서 열려면: 이 폴더를 열고 src 폴더를 우클릭 → Mark Directory as → Sources Root.
   실행할 클래스: alor.ScholarshipExperiment (실험) / alor.Main (CLI). 작업 폴더는 이 폴더(dataset-B.json이 있는 곳)여야 합니다.
5. 고정 학생(실험용)은 StudentProfile.java 위쪽 상수(3학년, 이수학점 18, 직전 학기 3.8, 평균 3.6, 소득분위 5)에서 바꿀 수 있습니다.
