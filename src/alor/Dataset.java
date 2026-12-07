package alor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class Dataset { // 데이터셋 준비 단계: JSON 읽기 + 본문 정리 + 글의 개수 조절(월 / 연도 / 전체)

    public static class Notice { // 공지 한 건
        public final String id; // 공지 번호
        public final String title; // 제목
        public final String date; // 게시일(yyyy-MM-dd)
        public final String text; // 탐색용으로 정리한 본문

        Notice(String id, String title, String date, String text) {
            this.id = id; // 번호 저장
            this.title = title; // 제목 저장
            this.date = date; // 날짜 저장
            this.text = text; // 본문 저장
        }
    }

    public final List<Notice> notices; // 공지 목록

    public Dataset(List<Notice> notices) { this.notices = notices; } // 목록으로 만든다

    public int size() { return notices.size(); } // 글의 개수

    public long totalChars() { // 전체 글자 수
        long c = 0; // 합
        for (Notice n : notices) c += n.text.length(); // 더하기
        return c; // 반환
    }

    public Dataset filterByDate(String fromMonth, String toMonth) { // 게시 월이 fromMonth ~ toMonth(포함, yyyy-MM)인 글만 골라 새 데이터셋을 만든다
        List<Notice> out = new ArrayList<>(); // 결과
        for (Notice n : notices) { // 글마다
            if (n.date.length() < 7) continue; // 날짜가 없으면 제외
            String ym = n.date.substring(0, 7); // yyyy-MM
            if (ym.compareTo(fromMonth) >= 0 && ym.compareTo(toMonth) <= 0) out.add(n); // 범위 안이면 포함
        }
        return new Dataset(out); // 반환
    }

    public Dataset byMonth(String yearMonth) { return filterByDate(yearMonth, yearMonth); } // 한 달: "2026-11"
    public Dataset byYear(int year) { return filterByDate(year + "-01", year + "-12"); } // 한 해: 2026

    // ----- 본문 정리(탐색 전에 한 번만 한다. 모든 알고리즘이 똑같이 정리된 글을 탐색한다) -----

    static String normalize(String body) { // 키워드 탐색이 쉽도록 본문을 정리한다
        String s = body.replaceAll("[\\s\\u00a0\\u3000\\u200b\\u200c\\u200d\\ufeff]+", ""); // 공백·줄바꿈·제로폭 문자를 모두 없앤다("3학년 이상" = "3학년이상")
        s = s.replaceAll("[∼～〜]", "~"); // 물결표 모양을 ~ 하나로 통일
        s = s.replaceAll("(?<=\\d)-(?=\\d)", "~"); // 숫자 사이의 하이픈(1-6분위)도 ~로 통일
        s = s.replaceAll("(?<![\\d.])(?=\\d)", "#"); // 숫자가 시작되는 자리마다 # 표시: "12학점"과 "2학점", "2024학년도"와 "4학년"이 섞이지 않게 한다
        return s; // 정리된 본문
    }

    static String str(Map<?, ?> o, String key) { // JSON 객체에서 문자열 값을 안전하게 읽는다(없으면 빈 문자열)
        Object v = o.get(key); // 값
        return v == null ? "" : v.toString(); // 없거나 null이면 빈 문자열
    }

    public static Dataset load(String path) throws IOException { // JSON 파일을 읽어 데이터셋을 만든다(외부 라이브러리 없이 MiniJson 사용)
        List<Notice> list = new ArrayList<>(); // 공지 목록
        String json = new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8); // 파일 전체를 UTF-8로 읽기
        List<?> arr = (List<?>) MiniJson.parse(json); // 최상위 배열
        for (Object e : arr) { // 공지마다
            Map<?, ?> o = (Map<?, ?>) e; // 객체로 변환
            String body = str(o, "body"); // 본문
            if (body.trim().isEmpty()) continue; // 본문이 비어 있으면 제외
            list.add(new Notice(str(o, "id"), str(o, "title"), str(o, "publishedDate"), normalize(body))); // 정리해서 저장
        }
        return new Dataset(list); // 반환
    }
}
