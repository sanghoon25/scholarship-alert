package alor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class ScholarshipExperiment { // 비교 실험: (1) 글의 개수를 바꾸기, (2) 선택 사항을 하나씩 늘려 키워드 개수를 바꾸기. 학생은 항상 같은 1명(필수 정보 고정)

    static final String DEFAULT_PATH = "dataset-B.json"; // 기본 데이터 경로(실행 인자로 바꿀 수 있다)
    static int warmup = ExperimentRunner.DEFAULT_WARMUP; // 예열 2회(결과에 넣지 않는다)
    static int repeat = ExperimentRunner.DEFAULT_REPEAT; // 실제 측정 5회(중앙값·평균·최악을 낸다)

    static class DataCase { // 실험 1의 데이터 조건
        final String name; final Dataset ds; // 이름, 데이터셋
        DataCase(String name, Dataset ds) { this.name = name; this.ds = ds; }
    }

    static class Report { // 실험 하나의 엑셀 결과 모음(조건을 하나 끝낼 때마다 파일을 다시 저장한다)
        final String file; // 저장할 파일 이름
        final XlsxWriter x = new XlsxWriter(); // 엑셀 도구
        final XlsxWriter.Sheet summary, raw, pivot; // 시트 3개
        final List<Object[]> pivotRows = new ArrayList<>(); // 피벗 행 보관

        Report(String file) {
            this.file = file; // 파일 이름
            summary = x.addSheet("요약"); // 시트 1: 조건 × 알고리즘
            summary.header("조건", "글 수", "글자 수", "키워드 수", "필수 키워드", "선택 항목 수", "선택으로 늘어난 키워드", "키워드 전개 ms",
                    "알고리즘", "준비 ms(중앙값)", "준비 ms(평균)", "준비 ms(최악)", "탐색 ms(중앙값)", "탐색 ms(평균)", "탐색 ms(최악)", "전체 ms(중앙값)", "비교 횟수", "후보 글 수", "참고", "결과 일치");
            raw = x.addSheet("회차별"); // 시트 2: 측정 회차별 원자료
            raw.header("조건", "알고리즘", "회차", "준비 ms", "탐색 ms", "전체 ms");
            pivot = x.addSheet("탐색시간 비교"); // 시트 3: 조건 × 알고리즘 탐색 시간(중앙값) — 그래프 만들기 쉬운 표
            pivot.header("조건", "글 수", "키워드 수", "Brute Force", "KMP", "Rabin-Karp", "Boyer-Moore2", "Aho-Corasick");
        }

        void add(String condition, Dataset ds, KeywordPlan plan, int selected, double buildMs, ExperimentRunner.AlgResult[] res) throws IOException {
            boolean same = ExperimentRunner.allSame(res); // 알고리즘끼리 결과가 같은지
            Object[] p = new Object[8]; // 피벗 행
            p[0] = condition; p[1] = ds.size(); p[2] = plan.totalKeywordCount(); // 조건, 글 수, 키워드 수
            for (int a = 0; a < res.length; a++) { // 알고리즘마다
                ExperimentRunner.AlgResult r = res[a]; // 결과
                summary.row(condition, ds.size(), ds.totalChars(), plan.totalKeywordCount(), plan.requiredKeywordCount, selected, plan.optionalKeywordCount, buildMs,
                        r.name, ExperimentRunner.median(r.prepNs), ExperimentRunner.mean(r.prepNs), ExperimentRunner.worst(r.prepNs),
                        ExperimentRunner.median(r.searchNs), ExperimentRunner.mean(r.searchNs), ExperimentRunner.worst(r.searchNs),
                        ExperimentRunner.median(r.totalNs), r.comparisons, r.candidates, r.extra, same ? "일치" : "불일치");
                for (int i = 0; i < r.searchNs.length; i++) raw.row(condition, r.name, i + 1, r.prepNs[i] / 1e6, r.searchNs[i] / 1e6, r.totalNs[i] / 1e6);
                p[3 + a] = ExperimentRunner.median(r.searchNs); // 피벗 칸
            }
            pivot.row(p); // 피벗 행 추가
            x.save(file); // 조건 하나가 끝날 때마다 저장(중간에 멈춰도 결과가 남는다)
        }
    }

    // 조건 하나(데이터셋 + 학생)에서 5개 알고리즘을 모두 돌리고 CLI 출력 + 엑셀 기록
    static void runCase(Report report, String experiment, String condition, Dataset ds, StudentProfile profile) throws IOException {
        long[] buildNs = new long[5]; // 키워드 전개 시간(5회 측정)
        KeywordPlan plan = null; // 키워드 계획
        for (int i = 0; i < 5; i++) { // 전개를 여러 번 재서 중앙값을 쓴다
            long b0 = System.nanoTime(); // 시작
            plan = KeywordPlan.build(profile); // 키워드 전개
            buildNs[i] = System.nanoTime() - b0; // 시간
        }
        int selected = profile.selectedCount(); // 선택한 선택 사항 개수
        double buildMs = ExperimentRunner.median(buildNs); // 전개 시간(ms)

        System.out.println("=================================================================================================");
        System.out.printf("[%s] %s%n", experiment, condition);
        System.out.printf("글 %,d건 / %,d글자 | 키워드 %d개 (필수 %d + 선택 %d개 항목으로 +%d) | 키워드 전개 %.3f ms%n",
                ds.size(), ds.totalChars(), plan.totalKeywordCount(), plan.requiredKeywordCount, selected, plan.optionalKeywordCount, buildMs);
        System.out.println("=================================================================================================");

        ExperimentRunner.AlgResult[] res = ExperimentRunner.runAll(plan, ds, warmup, repeat); // 5개 알고리즘 모두 실행
        ExperimentRunner.printTable(res); // CLI 표
        System.out.println();
        report.add(condition, ds, plan, selected, buildMs, res); // 엑셀에 기록
    }

    public static void main(String[] args) throws IOException {
        String path = args.length > 0 ? args[0] : DEFAULT_PATH; // 데이터 경로
        if (!new java.io.File(path).exists()) { // 파일이 없으면 이유를 알려 주고 끝낸다
            System.out.println("데이터 파일을 찾을 수 없습니다: " + new java.io.File(path).getAbsolutePath());
            System.out.println("→ dataset-B.json을 위 폴더에 넣거나, ScholarshipExperiment.DEFAULT_PATH를 파일 경로로 바꾸세요.");
            return;
        }
        if (args.length > 1) warmup = Integer.parseInt(args[1]); // 예열 횟수(기본 2)
        if (args.length > 2) repeat = Integer.parseInt(args[2]); // 측정 횟수(기본 5)
        String which = args.length > 3 ? args[3] : "all"; // 실행할 실험: 1, 2, all
        String exp2Data = args.length > 4 ? args[4] : "2026"; // 실험 2에서 쓸 데이터: 연도(2026), 월(2026-11), all
        int equalStep = args.length > 5 ? Integer.parseInt(args[5]) : 0; // 실험 2 등간격 모드: 선택 사항 하나가 늘리는 키워드 수(0이면 끔, 23이면 선택 14개에서 313개 → 635개)

        Dataset all = Dataset.load(path); // 데이터셋 준비
        System.out.printf("데이터: %s (글 %,d건, %,d글자) | 예열 %d회 + 측정 %d회%n%n", path, all.size(), all.totalChars(), warmup, repeat);
        StudentProfile fixed0 = StudentProfile.fixedStudent(0); // 필수 정보만 있는 고정 학생

        if (which.equals("1") || which.equals("all")) { // 실험 1: 글의 개수 변화
            Report report = new Report("scholarship_exp1.xlsx"); // 엑셀 결과
            DataCase[] cases = {
                    new DataCase("월(2026-11)", all.byMonth("2026-11")),
                    new DataCase("6개월(2026-06~11)", all.filterByDate("2026-06", "2026-11")),
                    new DataCase("연도(2026)", all.byYear(2026)),
                    new DataCase("3년(2024~2026)", all.filterByDate("2024-01", "2026-12")),
                    new DataCase("전체", all)
            };
            for (DataCase c : cases) runCase(report, "실험1_글의개수", c.name, c.ds, fixed0); // 조건마다 실행
            System.out.println("엑셀 저장: " + new java.io.File(report.file).getAbsolutePath() + "\n");
        }

        if (which.equals("2") || which.equals("all")) { // 실험 2: 선택 사항을 하나씩 늘려 키워드 개수 변화
            Dataset ds = exp2Data.equals("all") ? all : exp2Data.contains("-") ? all.byMonth(exp2Data) : all.byYear(Integer.parseInt(exp2Data)); // 실험 2의 데이터셋
            KeywordPlan.EQUAL_STEP = equalStep; // 등간격 모드 설정(0이면 기존 방식)
            Report report = new Report(equalStep > 0 ? "scholarship_exp2_equal" + equalStep + ".xlsx" : "scholarship_exp2.xlsx"); // 엑셀 결과(등간격이면 파일 이름을 구분)
            for (int k = 0; k <= StudentProfile.OPTION_COUNT; k++) { // 선택 사항을 0개 ~ 14개까지 하나씩 늘린다
                String label = k == 0 ? "선택 0개(필수만)" : "선택 " + k + "개(+" + StudentProfile.OPTION_NAMES[k - 1] + ")"; // 조건 이름
                runCase(report, "실험2_키워드수", label, ds, StudentProfile.fixedStudent(k)); // 실행
            }
            KeywordPlan.EQUAL_STEP = 0; // 원래대로
            System.out.println("엑셀 저장: " + new java.io.File(report.file).getAbsolutePath());
        }
    }
}
