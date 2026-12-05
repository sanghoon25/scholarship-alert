package alor;

public class Kasai {

    // LCP 배열 생성 메소드
    public static int[] buildLCP(String text, int[] sa) {

        int n = text.length();

        int[] lcp = new int[n];
        int[] rank = new int[n];

        // 접미사의 원래 위치에 정렬 순위 저장
        for (int i = 0; i < n; i++) {
            rank[sa[i]] = i;
        }

        int h = 0;

        // 원래 문자열의 각 위치를 순회
        for (int i = 0; i < n; i++) {

            // 사전순으로 마지막 접미사라면 건너뜀
            if (rank[i] == n - 1) {
                h = 0;
                continue;
            }

            // 현재 접미사 다음 순위의 접미사 확인
            int j = sa[rank[i] + 1];

            // 두 접미사의 공통 접두사 길이 계산
            while (i + h < n && j + h < n &&
                   text.charAt(i + h) == text.charAt(j + h)) {
                h++;
            }

            // LCP 배열에 공통 접두사 길이 저장
            lcp[rank[i]] = h;

            // 다음 비교에서 공통 접두사 길이를 하나 줄임
            if (h > 0)
                h--;
        }

        return lcp;
    }
}
