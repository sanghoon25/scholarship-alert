package alor;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main { // 장학공지 검색 CLI: 데이터셋 준비 → 학생 정보 입력 → 키워드 전개 → 탐색 알고리즘 실행 → 후보 글 출력

    private static final String FILE_PATH = "experiment-data/dataset-B.json"; // 수집 데이터 파일 경로(프로젝트 폴더에 넣거나 절대경로로 바꾼다)

    private static final Scanner SC = new Scanner(System.in); // 입력 도구

    // ----- 입력 도우미 -----

    static String readLine(String prompt) { // 한 줄 입력
        System.out.print(prompt); // 안내문
        return SC.nextLine().trim(); // 앞뒤 공백 제거
    }

    static int readInt(String prompt, int min, int max) { // min~max 사이 정수를 입력받는다(틀리면 다시)
        while (true) { // 올바른 값이 나올 때까지
            try {
                int v = Integer.parseInt(readLine(prompt)); // 정수로 변환
                if (v >= min && v <= max) return v; // 범위 안이면 반환
            } catch (NumberFormatException e) { /* 아래 안내문으로 */ }
            System.out.println("  ※ " + min + "~" + max + " 사이의 정수를 입력하세요."); // 다시 안내
        }
    }

    static double readDouble(String prompt, double min, double max) { // min~max 사이 실수를 입력받는다
        while (true) { // 올바른 값이 나올 때까지
            try {
                double v = Double.parseDouble(readLine(prompt)); // 실수로 변환
                if (v >= min && v <= max) return v; // 범위 안이면 반환
            } catch (NumberFormatException e) { /* 아래 안내문으로 */ }
            System.out.println("  ※ " + min + "~" + max + " 사이의 숫자를 입력하세요."); // 다시 안내
        }
    }

    static boolean readOX(String prompt) { // O / X를 입력받는다
        while (true) { // 올바른 값이 나올 때까지
            String s = readLine(prompt + " (O/X): ").toUpperCase(); // 대문자로
            if (s.equals("O")) return true; // 해당함
            if (s.equals("X")) return false; // 해당하지 않음
            System.out.println("  ※ O 또는 X를 입력하세요."); // 다시 안내
        }
    }

    // ----- 단계 1: 데이터셋 준비(글의 개수 조절) -----

    static String dataLabel = "전체"; // 선택한 데이터 범위 이름(엑셀에 기록)

    static Dataset chooseDataset(Dataset all) {
        System.out.println("\n[1단계] 데이터셋 범위(글의 개수)"); // 단계 제목
        System.out.println("  1. 전체   2. 연도   3. 월"); // 선택지
        int c = readInt("선택: ", 1, 3); // 선택
        Dataset ds = all; // 기본은 전체
        if (c == 2) { int y = readInt("연도 (예: 2026): ", 2000, 2100); ds = all.byYear(y); dataLabel = y + "년"; } // 연도
        else if (c == 3) { String m = readLine("월 (예: 2026-11): "); ds = all.byMonth(m); dataLabel = m; } // 월
        else dataLabel = "전체"; // 전체
        System.out.printf("→ 글 %,d건, %,d글자%n", ds.size(), ds.totalChars()); // 규모 출력
        return ds; // 반환
    }

    // ----- 단계 2: 필수 정보 + 선택 사항 입력 -----

    static StudentProfile inputProfile() {
        StudentProfile p = new StudentProfile(); // 새 학생
        System.out.println("\n[2단계] 필수 정보 입력"); // 단계 제목
        p.year = readInt("학년 (1~4): ", 1, 4); // 학년
        p.credits = readInt("이수학점 (직전 학기에 이수한 학점): ", 0, 40); // 이수학점
        p.lastGpa = readDouble("직전 학기 성적 (4.5 만점): ", 0, 4.5); // 직전 학기 성적
        p.avgGpa = readDouble("전체 평균 성적 (4.5 만점): ", 0, 4.5); // 전체 평균 성적
        p.income = readInt("소득분위 (0~10): ", 0, 10); // 소득분위

        if (!readOX("\n선택 사항(추가 정보)을 입력하시겠습니까?")) return p; // X이면 필수 정보만으로 진행

        System.out.println("해당하는 항목은 O, 아니면 X를 입력하세요. O이면 추가 정보를 묻습니다."); // 안내
        for (int i = 0; i < StudentProfile.OPTION_COUNT; i++) { // 선택 사항마다
            p.selected[i] = readOX("- " + StudentProfile.OPTION_NAMES[i]); // O/X
            if (!p.selected[i]) { p.detail[i] = new String[0]; continue; } // X이면 다음 항목
            switch (i) {
                case 0: { // 재학 상태
                    int s = readInt("    재학 상태 (1 재학생, 2 휴학생, 3 졸업예정자): ", 1, 3); // 선택
                    p.detail[i] = new String[]{s == 1 ? "재학생" : s == 2 ? "휴학생" : "졸업예정자"}; // 저장
                    break;
                }
                case 1: // 소속
                    p.detail[i] = new String[]{ // 비워도 된다
                            readLine("    단과대학 (없으면 Enter): "),
                            readLine("    학과 (없으면 Enter): "),
                            readLine("    학부 (없으면 Enter): ")};
                    break;
                case 2: p.detail[i] = new String[]{readLine("    봉사활동 시간(참고용, 없으면 Enter): ")}; break; // 봉사활동
                case 6: p.detail[i] = new String[]{readLine("    국적 (예: 대한민국): ")}; break; // 국적
                case 7: p.detail[i] = new String[]{readLine("    출신 학교 (예: 일반고, 특성화고): ")}; break; // 출신 학교
                case 8: p.detail[i] = new String[]{readLine("    출신 지역 (예: 서울): ")}; break; // 출신 지역
                default: p.detail[i] = new String[0]; break; // 나머지는 O/X만
            }
        }
        return p; // 완성된 학생
    }

    // ----- 단계 3~5: 키워드 준비, 탐색, 결과 출력 -----

    static void printPlan(KeywordPlan plan, long buildNs) {
        System.out.println("\n[3단계] 탐색 키워드 준비(정규표현식 전개)"); // 단계 제목
        System.out.printf("전개 시간 %.3f ms%n", buildNs / 1_000_000.0); // 전개 시간
        System.out.printf("필수 조건 키워드 %d개 + 선택 사항으로 늘어난 키워드 %d개 = 총 %d개%n",
                plan.requiredKeywordCount, plan.optionalKeywordCount, plan.totalKeywordCount()); // 개수
        for (KeywordPlan.Cond c : plan.conds) { // 조건마다
            System.out.printf("  - %-8s %s%d개%n", c.label, c.required ? "" : "+", c.addedKeywords); // 조건별로 늘어난 키워드 수
        }
    }

    static List<String[]> printCandidates(Dataset ds, KeywordPlan plan, List<Integer> idx) { // 후보 글 제목과 개수 출력(엑셀용 행도 돌려준다)
        System.out.println("\n===== 지원 가능 후보 글 ====="); // 제목
        List<String[]> rows = new ArrayList<>(); // 엑셀용 행: {제목, 게시일, 언급한 선택 사항}
        ScholarshipMatcher matcher = new ScholarshipMatcher(plan); // 선택 사항 언급 표시용
        Searchers.Searcher ac = new Searchers.AhoCorasickSearcher(); // 출력용 탐색기(후보 글에서만 쓴다)
        ac.prepare(plan.keywords); // 준비
        int[] first = new int[plan.keywords.length]; // 위치 배열
        for (int i : idx) { // 후보 글마다
            Dataset.Notice n = ds.notices.get(i); // 공지
            ac.firstIndexes(n.text, first); // 키워드 위치 찾기
            String opts = String.join(", ", matcher.mentionedOptions(n.text, first)); // 언급한 선택 사항
            System.out.println("[후보] " + n.title + " (" + n.date + ")" + (opts.isEmpty() ? "" : "  ← 선택 사항 언급: " + opts)); // 출력
            rows.add(new String[]{n.title, n.date, opts}); // 엑셀용 행
        }
        System.out.println("\n지원 가능 후보 글: " + idx.size() + "건 / 검색한 글 " + ds.size() + "건"); // 개수
        return rows; // 반환
    }

    // ----- 엑셀 저장 -----

    static String saveExcel(Dataset ds, String dataLabel, StudentProfile p, KeywordPlan plan, long buildNs,
                            ExperimentRunner.AlgResult[] res, List<String[]> candidates) throws java.io.IOException {
        XlsxWriter x = new XlsxWriter(); // 새 엑셀 파일
        String now = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date()); // 실행 시각

        XlsxWriter.Sheet s1 = x.addSheet("요약"); // 시트 1: 이번 실행의 조건과 요약
        s1.header("항목", "값");
        s1.row("실행 시각", now);
        s1.row("데이터 범위", dataLabel);
        s1.row("글 개수", ds.size());
        s1.row("전체 글자 수", ds.totalChars());
        s1.row("학년", p.year);
        s1.row("이수학점", p.credits);
        s1.row("직전 학기 성적", p.lastGpa);
        s1.row("전체 평균 성적", p.avgGpa);
        s1.row("소득분위", p.income);
        StringBuilder opt = new StringBuilder(); // O로 체크한 선택 사항
        for (int i = 0; i < StudentProfile.OPTION_COUNT; i++) if (p.selected[i]) opt.append(opt.length() > 0 ? ", " : "").append(StudentProfile.OPTION_NAMES[i]);
        s1.row("선택 사항(O)", opt.length() == 0 ? "없음" : opt.toString());
        s1.row("필수 조건 키워드 수", plan.requiredKeywordCount);
        s1.row("선택 사항으로 늘어난 키워드 수", plan.optionalKeywordCount);
        s1.row("총 키워드 수", plan.totalKeywordCount());
        s1.row("키워드 전개 시간(ms)", buildNs / 1e6);
        s1.row("예열 / 측정 횟수", ExperimentRunner.DEFAULT_WARMUP + " / " + ExperimentRunner.DEFAULT_REPEAT);
        s1.row("후보 글 수", res[0].candidates);
        s1.row("5개 알고리즘 결과 일치", ExperimentRunner.allSame(res) ? "일치(정상)" : "불일치(코드 점검 필요)");

        XlsxWriter.Sheet s2 = x.addSheet("알고리즘 비교"); // 시트 2: 알고리즘별 결과
        s2.header("알고리즘", "준비 ms(중앙값)", "준비 ms(평균)", "준비 ms(최악)", "탐색 ms(중앙값)", "탐색 ms(평균)", "탐색 ms(최악)", "전체 ms(중앙값)", "비교 횟수", "후보 글 수", "참고");
        for (ExperimentRunner.AlgResult r : res) {
            s2.row(r.name, ExperimentRunner.median(r.prepNs), ExperimentRunner.mean(r.prepNs), ExperimentRunner.worst(r.prepNs),
                    ExperimentRunner.median(r.searchNs), ExperimentRunner.mean(r.searchNs), ExperimentRunner.worst(r.searchNs),
                    ExperimentRunner.median(r.totalNs), r.comparisons, r.candidates, r.extra);
        }

        XlsxWriter.Sheet s3 = x.addSheet("회차별"); // 시트 3: 측정 회차별 원자료
        s3.header("알고리즘", "회차", "준비 ms", "탐색 ms", "전체 ms");
        for (ExperimentRunner.AlgResult r : res) {
            for (int i = 0; i < r.searchNs.length; i++) s3.row(r.name, i + 1, r.prepNs[i] / 1e6, r.searchNs[i] / 1e6, r.totalNs[i] / 1e6);
        }

        XlsxWriter.Sheet s4 = x.addSheet("키워드"); // 시트 4: 전개된 키워드 목록
        s4.header("조건", "구분", "역할", "키워드");
        for (KeywordPlan.Cond c : plan.conds) {
            for (int k : c.topicIdx) s4.row(c.label, c.required ? "필수" : "선택", "언급", plan.keywords[k]);
            for (int k : c.matchIdx) s4.row(c.label, c.required ? "필수" : "선택", "일치", plan.keywords[k]);
            if (c.matchSelIdx != null) for (int k : c.matchSelIdx) s4.row(c.label, "필수", "일치(직전학기 있을 때)", plan.keywords[k]);
            if (c.selectorIdx >= 0) s4.row(c.label, "필수", "선택자", plan.keywords[c.selectorIdx]);
        }

        XlsxWriter.Sheet s5 = x.addSheet("후보 글"); // 시트 5: 후보 글 목록
        s5.header("번호", "제목", "게시일", "언급한 선택 사항");
        for (int i = 0; i < candidates.size(); i++) s5.row(i + 1, candidates.get(i)[0], candidates.get(i)[1], candidates.get(i)[2]);

        String file = "scholarship_result_" + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss").format(new java.util.Date()) + ".xlsx"; // 파일 이름
        x.save(file); // 저장
        return file; // 파일 이름 반환
    }

    public static void main(String[] args) {
        try {
            System.out.println("===== 장학금 검색 시스템 ====="); // 제목
            Dataset all = Dataset.load(args.length > 0 ? args[0] : FILE_PATH); // 데이터 읽기(인자로 경로를 줄 수 있다)
            System.out.printf("전체 데이터: 글 %,d건%n", all.size()); // 규모

            Dataset ds = chooseDataset(all); // 1단계
            StudentProfile profile = inputProfile(); // 2단계

            long b0 = System.nanoTime(); // 전개 시작
            KeywordPlan plan = KeywordPlan.build(profile); // 3단계: 키워드 전개
            long buildNs = System.nanoTime() - b0; // 전개 시간
            printPlan(plan, buildNs); // 결과 출력

            System.out.printf("%n[4단계] 5개 알고리즘 탐색 및 시간 측정 (예열 %d회 + 측정 %d회, 잠시 걸립니다)%n",
                    ExperimentRunner.DEFAULT_WARMUP, ExperimentRunner.DEFAULT_REPEAT); // 단계 제목
            ExperimentRunner.AlgResult[] res = ExperimentRunner.runAll(plan, ds, ExperimentRunner.DEFAULT_WARMUP, ExperimentRunner.DEFAULT_REPEAT); // 한 번 실행하면 5개 알고리즘 결과가 모두 나온다
            ExperimentRunner.printTable(res); // CLI 표

            List<String[]> rows = printCandidates(ds, plan, res[0].candidateIdx); // 후보 글 출력

            String file = saveExcel(ds, dataLabel, profile, plan, buildNs, res, rows); // 엑셀 저장
            System.out.println("\n엑셀 저장 완료: " + new java.io.File(file).getAbsolutePath()); // 위치 안내
        } catch (Exception e) {
            System.out.println("오류가 발생했습니다. (데이터 파일 경로: Main.FILE_PATH 또는 실행 인자를 확인하세요)"); // 안내
            e.printStackTrace(); // 자세한 오류
        }
    }
}
