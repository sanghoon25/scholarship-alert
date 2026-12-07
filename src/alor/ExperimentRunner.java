package alor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ExperimentRunner { // 실험 한 번 = 5개 알고리즘 모두에 대해 "준비 → 모든 글 탐색 → 판정"을 (예열 + 측정) 반복하고 시간을 잰다

    public static final int DEFAULT_WARMUP = 2; // 예열 횟수(결과에 넣지 않는다)
    public static final int DEFAULT_REPEAT = 5; // 실제 측정 횟수

    public static class RunResult { // 한 번 실행한 결과
        public long prepNs; // 준비 시간(키워드 → LPS / LastPos / Trie 등)
        public long searchNs; // 탐색 시간(알고리즘이 글에서 키워드를 찾는 시간만)
        public long totalNs; // 준비 + 탐색 + 판정 전체 시간
        public long comparisons; // 비교 횟수
        public int candidates; // 지원 가능 후보 글 수
        public long checksum; // 후보 글 번호의 합(알고리즘끼리 후보가 같은지 확인용)
        public String extra; // 참고 정보
        public List<Integer> candidateIdx = new ArrayList<>(); // 후보 글의 데이터셋 내 번호
    }

    public static class AlgResult { // 알고리즘 하나의 (측정 횟수만큼의) 결과 모음
        public String name; // 알고리즘 이름
        public long[] prepNs, searchNs, totalNs; // 회차별 시간
        public long comparisons; // 비교 횟수
        public int candidates; // 후보 글 수
        public long checksum; // 확인용 합
        public String extra; // 참고 정보
        public List<Integer> candidateIdx; // 후보 글 번호
    }

    public static RunResult runOnce(Searchers.Searcher s, KeywordPlan plan, Dataset ds) { // 알고리즘 하나를 한 번 실행
        ScholarshipMatcher matcher = new ScholarshipMatcher(plan); // 판정기(모든 알고리즘이 같은 판정기를 쓴다)
        RunResult r = new RunResult(); // 결과 상자
        long t0 = System.nanoTime(); // 준비 시작
        s.prepare(plan.keywords); // 준비 단계(시간 측정 대상)
        long t1 = System.nanoTime(); // 준비 끝
        s.resetCounters(); // 비교 횟수 초기화
        int[] first = new int[plan.keywords.length]; // 키워드별 처음 위치를 담을 배열(글마다 재사용)
        long searchNs = 0; // 탐색 시간 누적
        for (int i = 0; i < ds.notices.size(); i++) { // 글마다
            String text = ds.notices.get(i).text; // 정리된 본문
            long a = System.nanoTime(); // 탐색 시작
            s.firstIndexes(text, first); // 알고리즘이 키워드를 찾는다
            searchNs += System.nanoTime() - a; // 탐색 시간 누적
            if (matcher.judge(text, first)) { // 판정(알고리즘과 무관한 공통 계산)
                r.candidates++; // 후보 수 증가
                r.checksum += i + 1; // 확인용 합
                r.candidateIdx.add(i); // 후보 목록에 추가
            }
        }
        long t2 = System.nanoTime(); // 전체 끝
        r.prepNs = t1 - t0; // 준비 시간
        r.searchNs = searchNs; // 탐색 시간
        r.totalNs = t2 - t0; // 전체 시간
        r.comparisons = s.comparisons(); // 비교 횟수
        r.extra = s.extraInfo(); // 참고 정보
        return r; // 반환
    }

    public static AlgResult[] runAll(KeywordPlan plan, Dataset ds, int warmup, int repeat) { // 실험 한 번: 5개 알고리즘을 모두 (예열 + 측정)한다
        Searchers.Searcher[] algs = Searchers.all(); // 알고리즘 5개
        AlgResult[] out = new AlgResult[algs.length]; // 결과
        for (int a = 0; a < algs.length; a++) { // 알고리즘마다
            AlgResult ar = new AlgResult(); // 결과 상자
            ar.name = algs[a].name(); // 이름
            ar.prepNs = new long[repeat]; ar.searchNs = new long[repeat]; ar.totalNs = new long[repeat]; // 회차별 자리
            for (int rep = -warmup; rep < repeat; rep++) { // 음수 회차는 예열
                RunResult r = runOnce(algs[a], plan, ds); // 한 번 실행
                if (rep < 0) continue; // 예열은 기록하지 않는다
                ar.prepNs[rep] = r.prepNs; ar.searchNs[rep] = r.searchNs; ar.totalNs[rep] = r.totalNs; // 시간 기록
                ar.comparisons = r.comparisons; ar.candidates = r.candidates; ar.checksum = r.checksum; // 마지막 회차의 값
                ar.extra = r.extra; ar.candidateIdx = r.candidateIdx; // 참고 정보와 후보 목록
            }
            out[a] = ar; // 저장
        }
        return out; // 반환
    }

    public static boolean allSame(AlgResult[] res) { // 5개 알고리즘의 후보 글이 모두 같은지
        for (int i = 1; i < res.length; i++) { // 첫 알고리즘과 비교
            if (res[i].checksum != res[0].checksum || res[i].candidates != res[0].candidates) return false; // 다르면 false
        }
        return true; // 모두 같음
    }

    // ----- 통계(ms 단위) -----

    public static double median(long[] a) { long[] c = a.clone(); Arrays.sort(c); return c[c.length / 2] / 1e6; } // 중앙값
    public static double mean(long[] a) { long s = 0; for (long v : a) s += v; return s / (double) a.length / 1e6; } // 평균
    public static double worst(long[] a) { long m = 0; for (long v : a) m = Math.max(m, v); return m / 1e6; } // 최악(최댓값)

    public static void printTable(AlgResult[] res) { // CLI 표 출력
        System.out.printf("%-14s | %9s | %-27s | %10s | %16s | %7s | %s%n", "알고리즘", "준비 ms", "탐색 ms (중앙/평균/최악)", "전체 ms", "비교 횟수", "후보 글", "참고"); // 머리글
        for (AlgResult r : res) { // 알고리즘마다 한 줄
            System.out.printf("%-14s | %9.3f | %8.1f /%8.1f /%8.1f | %10.1f | %,16d | %,7d | %s%n",
                    r.name, median(r.prepNs), median(r.searchNs), mean(r.searchNs), worst(r.searchNs), median(r.totalNs), r.comparisons, r.candidates, r.extra);
        }
        System.out.println("→ 5개 알고리즘 후보 글 일치 여부: " + (allSame(res) ? "일치(정상)" : "불일치(코드 점검 필요!)")); // 검증
    }
}
