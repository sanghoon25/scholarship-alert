package alor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class KeywordPlan { // 학생 정보 → 탐색 키워드 전개(정규표현식의 {a,b} 선택 구문을 글자 그대로의 키워드로 펼친다)

    public static class Cond { // 조건 하나(예: 학년, 소득분위, 장애인 ...)
        public String label; // 조건 이름
        public boolean required; // 필수 조건인지(false면 선택 사항)
        public int[] topicIdx; // 글이 이 조건을 "언급했다"고 볼 수 있는 키워드 번호들
        public int[] matchIdx; // 언급된 내용이 "이 학생에게 맞다"고 볼 수 있는 키워드 번호들
        public int[] matchSelIdx; // selector 키워드가 글에 있을 때 대신 쓰는 matchIdx(성적 조건 전용, 없으면 null)
        public int selectorIdx = -1; // selector 키워드 번호(없으면 -1)
        public int addedKeywords; // 이 조건이 새로 늘린 고유 키워드 수
    }

    // 0이면 끈다(기본). 양수 n이면 선택 사항 하나가 항상 정확히 n개의 새 키워드를 늘리도록 같은 뜻의 표현을 더 채운다(실험 2의 등간격 모드)
    public static int EQUAL_STEP = 0;

    public String[] keywords; // 전체 키워드(중복 없음). 탐색 알고리즘에는 이 배열을 그대로 넘긴다
    public int[] lengths; // 키워드별 길이
    public final List<Cond> conds = new ArrayList<>(); // 조건 목록(필수 먼저, 선택 사항은 번호 순서대로)
    public int requiredKeywordCount; // 필수 조건만으로 만들어진 키워드 수
    public int optionalKeywordCount; // 선택 사항이 추가로 늘린 키워드 수

    private final LinkedHashMap<String, Integer> index = new LinkedHashMap<>(); // 키워드 → 번호(중복 제거용)

    public int totalKeywordCount() { return keywords.length; } // 전체 키워드 수

    // ----- 정규표현식 전개 -----

    public static List<String> expand(String template) { // "#{1,2}학년{이상,이하}" → 가능한 모든 글자 그대로의 문자열(빈 선택지도 허용)
        List<String> out = new ArrayList<>(); // 전개 결과
        out.add(""); // 빈 문자열에서 시작
        int i = 0; // 템플릿 위치
        while (i < template.length()) { // 끝까지
            if (template.charAt(i) == '{') { // 선택 구문 {a,b,c}를 만나면
                int j = template.indexOf('}', i); // 닫는 괄호 위치
                String[] alts = template.substring(i + 1, j).split(",", -1); // 선택지들(빈 칸도 하나의 선택지)
                List<String> next = new ArrayList<>(); // 새 결과
                for (String o : out) for (String a : alts) next.add(o + a); // 지금까지 결과 × 선택지
                out = next; // 교체
                i = j + 1; // 괄호 뒤로
            } else { // 일반 글자 구간이면
                int j = i; // 구간 끝 찾기
                while (j < template.length() && template.charAt(j) != '{') j++; // 다음 '{' 전까지
                String lit = template.substring(i, j); // 그대로 붙일 글자
                for (int k = 0; k < out.size(); k++) out.set(k, out.get(k) + lit); // 모든 결과 뒤에 붙인다
                i = j; // 구간 뒤로
            }
        }
        return out; // 완성된 키워드들
    }

    static String nums(int a, int b) { // a부터 b까지를 "a,a+1,...,b"로 만든다(선택지 목록용)
        StringBuilder sb = new StringBuilder(); // 결과
        for (int v = a; v <= b; v++) { // a..b
            if (sb.length() > 0) sb.append(','); // 쉼표로 구분
            sb.append(v); // 숫자 추가
        }
        return sb.toString(); // 반환
    }

    // ----- 키워드 등록 -----

    private int[] reg(Collection<String> words) { // 키워드를 등록하고(중복이면 기존 번호 사용) 번호 배열을 돌려준다
        List<Integer> ids = new ArrayList<>(); // 번호 모음
        for (String w : words) { // 키워드마다
            Integer id = index.get(w); // 이미 등록되어 있는지 확인
            if (id == null) { id = index.size(); index.put(w, id); } // 새 키워드면 다음 번호를 준다
            if (!ids.contains(id)) ids.add(id); // 같은 조건 안에서도 중복 제거
        }
        int[] arr = new int[ids.size()]; // 배열로 변환
        for (int i = 0; i < arr.length; i++) arr[i] = ids.get(i); // 복사
        return arr; // 반환
    }

    private Cond addCond(String label, boolean required, Collection<String> topic, Collection<String> match) { // 조건을 만들어 등록한다
        int before = index.size(); // 등록 전 키워드 수
        Cond c = new Cond(); // 새 조건
        c.label = label; // 이름
        c.required = required; // 필수 여부
        c.topicIdx = reg(topic); // 언급 키워드 등록
        c.matchIdx = reg(match); // 일치 키워드 등록
        c.addedKeywords = index.size() - before; // 새로 늘어난 키워드 수
        conds.add(c); // 목록에 추가
        return c; // 반환
    }

    // ----- 필수 조건 -----

    private void yearCond(StudentProfile p) { // 학년: 글이 "N학년"을 말했는데 내 학년이 거기에 속하지 않으면 탈락
        int y = p.year; // 내 학년
        List<String> topic = new ArrayList<>(expand("#{1,2,3,4}학년")); // 어떤 학년이든 언급되면 "조건이 있는 글"
        List<String> free = List.of("전학년", "모든학년", "학년제한없음", "학년무관", "학년관계없이"); // 학년 제한이 없다는 표현
        topic.addAll(free); // 이것도 언급으로 본다
        List<String> match = new ArrayList<>(); // 내 학년이 속하는 표현들
        match.add("#" + y + "학년"); // 정확히 내 학년
        match.addAll(expand("#{" + nums(1, y) + "}학년{이상,부터}")); // 내 학년 이하부터 시작하는 "이상/부터"
        match.addAll(expand("#{" + nums(y, 4) + "}학년{이하,까지}")); // 내 학년 이상까지인 "이하/까지"
        match.addAll(expand("#{" + nums(1, y) + "}{학년,}{~,부터}#{" + nums(y, 4) + "}학년")); // 범위 표현(내 학년을 포함하는 것만)
        match.addAll(free); // 제한 없음 표현
        addCond("학년", true, topic, match); // 조건 등록
    }

    private void creditCond(StudentProfile p) { // 이수학점: "N학점 이상"에서 N이 내 이수학점 이하면 통과
        List<String> topic = List.of("학점이상"); // "학점 이상"이 있으면 학점 조건이 있는 글
        List<String> match = expand("#{" + nums(1, p.credits) + "}학점이상"); // 내가 만족하는 N학점 이상
        addCond("이수학점", true, topic, match); // 조건 등록
    }

    private static String tenths(int t10) { return (t10 / 10) + "." + (t10 % 10); } // 32 → "3.2"

    private void gradeCond(StudentProfile p) { // 성적: "N.N 이상"의 N.N이 내 성적 이하면 통과(글에 "직전학기"가 있으면 직전 학기 성적, 없으면 전체 평균으로 비교)
        int gLast = (int) Math.round(p.lastGpa * 10); // 직전 학기 성적(0.1 단위 정수)
        int gAvg = (int) Math.round(p.avgGpa * 10); // 전체 평균 성적(0.1 단위 정수)
        List<String> topic = new ArrayList<>(); // 2.0 ~ 4.5 모든 기준값
        List<String> matchAvg = new ArrayList<>(); // 전체 평균으로 비교할 때 통과하는 기준값
        List<String> matchLast = new ArrayList<>(); // 직전 학기로 비교할 때 통과하는 기준값
        for (int t = 20; t <= 45; t++) { // 2.0 ~ 4.5를 0.1씩
            List<String> forms = new ArrayList<>(); // 이 기준값이 글에 적히는 모양들
            String s = tenths(t); // 예: 3.0
            forms.add("#" + s + "이상"); // 3.0이상
            forms.add("#" + s + "점이상"); // 3.0점이상
            forms.add("#" + s + "0이상"); // 3.00이상
            if (t % 10 == 0) { forms.add("#" + (t / 10) + "이상"); forms.add("#" + (t / 10) + "점이상"); } // 정수 기준값은 3이상, 3점이상도
            topic.addAll(forms); // 언급 키워드
            if (t <= gAvg) matchAvg.addAll(forms); // 전체 평균이 기준 이상이면 통과
            if (t <= gLast) matchLast.addAll(forms); // 직전 학기 성적이 기준 이상이면 통과
        }
        int before = index.size(); // 등록 전 키워드 수(이 조건이 늘린 개수를 세기 위해)
        Cond c = addCond("성적", true, topic, matchAvg); // 기본은 전체 평균으로 비교
        c.matchSelIdx = reg(matchLast); // "직전학기"가 있을 때 쓰는 일치 목록
        c.selectorIdx = reg(List.of("직전학기"))[0]; // "직전학기" 키워드
        c.addedKeywords = index.size() - before; // 이 조건이 새로 늘린 고유 키워드 수
    }

    private void incomeCond(StudentProfile p) { // 소득분위: 글이 "N분위"를 말했는데 내 분위가 거기에 속하지 않으면 탈락
        int I = p.income; // 내 소득분위
        List<String> topic = new ArrayList<>(expand("#{" + nums(0, 10) + "}{분위,구간}")); // 어떤 분위든 언급되면 "조건이 있는 글"
        List<String> match = new ArrayList<>(); // 내 분위가 속하는 표현들
        match.addAll(expand("#" + I + "{분위,구간}")); // 정확히 내 분위
        match.addAll(expand("#{" + nums(I, 10) + "}{분위,구간}{이내,이하}")); // 내 분위 이상 N분위 "이내/이하"
        match.addAll(expand("#{" + nums(0, I) + "}{분위,}~#{" + nums(I, 10) + "}분위")); // 분위 범위(내 분위를 포함하는 것만)
        match.addAll(expand("#{" + nums(0, I) + "}~#{" + nums(I, 10) + "}구간")); // 구간 범위
        match.addAll(expand("{기초,기초생활}~#{" + nums(I, 10) + "}분위")); // "기초~8분위" 같은 표현
        addCond("소득분위", true, topic, match); // 조건 등록
    }

    // ----- 선택 사항 -----

    static List<String> nameVariants(String name) { // 이름과 줄임말(공과대학 → 공과대, 컴퓨터공학과 → 컴퓨터공학)
        List<String> v = new ArrayList<>(); // 결과
        String n = name.replaceAll("\\s+", ""); // 공백 제거(본문도 공백이 없다)
        if (n.isEmpty()) return v; // 빈 이름이면 없음
        v.add(n); // 이름 그대로
        if (n.length() > 2 && (n.endsWith("대학") || n.endsWith("학과") || n.endsWith("학부"))) {
            v.add(n.substring(0, n.length() - 1)); // 마지막 글자를 뗀 줄임말
        }
        return v; // 반환
    }

    private void optionalCond(int i, StudentProfile p) { // 선택 사항 i번을 키워드로 전개해 등록한다(언급 = 일치: 글이 말하지 않으면 영향 없고, 말하면 내 것이므로 통과)
        String[] d = p.detail[i] == null ? new String[0] : p.detail[i]; // 추가 정보
        List<String> topic = new ArrayList<>(); // 언급 키워드
        List<String> match = new ArrayList<>(); // 일치 키워드
        switch (i) {
            case 0: { // 재학 상태
                String s = d.length > 0 && !d[0].isEmpty() ? d[0] : "재학생"; // 내 상태
                topic.addAll(List.of("재학생", "휴학생", "졸업예정자", "졸업생")); // 어떤 상태든 언급되면 조건이 있는 글
                if (s.startsWith("휴학")) match.addAll(List.of("휴학생", "휴학중", "휴학자")); // 휴학생이면
                else if (s.startsWith("졸업")) match.addAll(List.of("졸업예정자", "졸업예정", "졸업예정학기")); // 졸업예정자이면
                else match.addAll(List.of("재학생", "재학중", "재학자")); // 재학생이면
                break;
            }
            case 1: // 소속(단과대학, 학과, 학부)
                for (String n : d) match.addAll(nameVariants(n)); // 입력한 이름과 줄임말
                break;
            case 2: match.addAll(List.of("봉사활동", "봉사시간", "자원봉사")); break; // 봉사활동
            case 3: match.addAll(List.of("국가유공자", "국가유공자자녀", "국가유공자가족")); break; // 국가유공자
            case 4: match.addAll(List.of("보훈대상자", "보훈대상", "보훈가족", "보훈보상")); break; // 보훈대상자
            case 5: match.addAll(List.of("장애인", "장애학생", "장애대학생", "장애등록")); break; // 장애인
            case 6: { // 국적
                String nat = d.length > 0 && !d[0].isEmpty() ? d[0] : "대한민국"; // 내 국적
                boolean korean = nat.equals("대한민국") || nat.equals("한국") || nat.equals("한국인") || nat.equals("내국인"); // 내국인인지
                if (korean) match.addAll(List.of("대한민국", "내국인", "한국국적", "한국인")); // 내국인 표현
                else match.addAll(List.of(nat, nat + "국적", "외국인", "외국국적", "유학생")); // 외국인 표현
                topic.addAll(List.of("대한민국", "내국인", "외국인", "유학생")); // 국적 언급
                break;
            }
            case 7: { // 출신 학교
                match.addAll(List.of("출신학교", "출신고교", "출신고", "고등학교출신")); // 일반 표현
                if (d.length > 0 && !d[0].isEmpty()) { match.add(d[0]); match.add(d[0] + "출신"); } // 입력한 학교(유형)
                break;
            }
            case 8: { // 출신 지역
                match.addAll(List.of("출신지역", "거주지", "출신지")); // 일반 표현
                if (d.length > 0 && !d[0].isEmpty()) match.addAll(expand(d[0] + "{,출신,지역,거주}")); // 입력한 지역 + 출신/지역/거주
                break;
            }
            case 9: match.addAll(List.of("기초생활수급자", "기초생활수급", "기초생활보장", "기초수급자", "생계급여")); break; // 기초생활수급
            case 10: match.addAll(List.of("차상위계층", "차상위", "차상위가구", "차상위자")); break; // 차상위
            case 11: match.addAll(List.of("다자녀", "다자녀가정", "다자녀가구", "#3자녀이상")); break; // 다자녀
            case 12: match.addAll(List.of("다문화", "다문화가정", "다문화가족")); break; // 다문화
            case 13: match.addAll(List.of("한부모", "한부모가정", "한부모가족")); break; // 한부모
            default: break;
        }
        if (topic.isEmpty()) topic.addAll(match); // 따로 정하지 않으면 언급 = 일치
        if (EQUAL_STEP > 0) padToStep(i, d, topic, match); // 등간격 모드: 새 키워드 수를 EQUAL_STEP개로 맞춘다
        addCond(StudentProfile.OPTION_NAMES[i], false, topic, match); // 조건 등록
    }

    private static String[] suffixed(String base, String... tails) { // base에 꼬리말을 각각 붙인다(꼬리말이 없으면 base 그대로)
        String[] r = new String[tails.length]; // 결과
        for (int k = 0; k < tails.length; k++) r[k] = base + tails[k]; // 붙이기
        return r; // 반환
    }

    private void padToStep(int i, String[] d, List<String> topic, List<String> match) { // 같은 뜻의 다른 표현을 더해, 이 선택 사항이 새로 늘리는 키워드를 정확히 EQUAL_STEP개로 만든다
        Set<String> now = new LinkedHashSet<>(topic); // 이 조건의 키워드(중복 제거)
        now.addAll(match); // 일치 키워드도 포함
        int fresh = 0; // 새로 늘어나는 키워드 수(앞 조건과 겹치는 것은 제외)
        for (String w : now) if (!index.containsKey(w)) fresh++; // 아직 없는 것만 센다
        for (String w : extraWords(i, d)) { // 같은 뜻의 다른 표현 후보를 차례로 본다
            if (fresh >= EQUAL_STEP) break; // 충분하면 멈춘다
            if (now.contains(w) || index.containsKey(w)) continue; // 이미 있으면 건너뛴다
            topic.add(w); match.add(w); now.add(w); fresh++; // 언급과 일치 양쪽에 추가(같은 뜻의 표현이므로)
        }
        if (fresh != EQUAL_STEP) throw new IllegalStateException("선택 사항 " + StudentProfile.OPTION_NAMES[i] + ": 새 키워드 " + fresh + "개(목표 " + EQUAL_STEP + "개) - 후보 표현이 부족합니다");
    }

    private static List<String> extraWords(int i, String[] d) { // 선택 사항 i번과 같은 뜻으로 공지에 쓰일 수 있는 표현 후보(자연스러운 순서)
        List<String> w = new ArrayList<>(); // 결과
        String d0 = d.length > 0 ? d[0] : ""; // 첫 추가 정보
        switch (i) {
            case 0: w.addAll(List.of("재학", "재학생여부", "재학중인학생", "재학중인자", "재적생", "재적학생", "재학학생", "재학상태", "학적상태", "정규학기재학", "재학확인", "재학증명서", "재학증명", "재학기간", "재학학기", "재학생대상", "재학중인", "현재재학", "현재재학생", "학부재학생", "학부생", "재학및휴학", "재학여부", "재학자격")); break;
            case 1:
                for (String n : d) { String nn = n.replaceAll("\\s+", ""); if (!nn.isEmpty()) w.addAll(List.of(suffixed(nn, "학생", "재학생", "소속", "추천"))); } // 입력한 소속 + 꼬리말
                w.addAll(List.of("소속학과", "소속대학", "소속단과대학", "소속학부", "단과대학", "학과장추천", "학부장추천", "해당학과", "해당학부", "해당단과대학", "전공", "전공별", "학과별", "학부별", "단과대학별", "학과추천", "학부추천", "학과소속", "학부소속", "대학별")); break;
            case 2: w.addAll(List.of("봉사활동실적", "봉사활동시간", "봉사활동증명서", "봉사활동확인서", "봉사확인서", "봉사실적", "봉사점수", "봉사학점", "봉사활동경력", "봉사활동참여", "봉사참여", "봉사참여실적", "봉사활동우수", "봉사활동이수", "봉사동아리", "사회봉사", "교내봉사", "교외봉사", "봉사인증", "봉사활동인증", "봉사정신", "봉사활동내역", "봉사활동기록", "봉사경력")); break;
            case 3: w.addAll(List.of("국가유공자본인", "국가유공자유족", "국가유공자의자녀", "국가유공자의가족", "국가유공자녀", "유공자", "유공자자녀", "유공자가족", "유공자유족", "유공자본인", "국가유공자등", "국가유공자증", "국가유공자확인서", "국가유공자등록", "국가유공자예우", "국가유공자교육지원", "독립유공자", "독립유공자후손", "독립유공자자녀", "민주유공자", "특수임무유공자", "참전유공자", "유공자녀", "유공자예우")); break;
            case 4: w.addAll(List.of("보훈", "보훈청", "보훈처", "보훈대상자녀", "보훈대상자자녀", "보훈대상자가족", "보훈대상자본인", "보훈자녀", "보훈유족", "보훈교육지원", "보훈장학", "보훈장학금", "보훈보상대상자", "보훈보상자", "보훈보상금", "보훈증", "보훈등록", "보훈확인서", "보훈대상확인", "보훈혜택", "보훈지원", "보훈가족증", "보훈대상자증", "보훈대상등록")); break;
            case 5: w.addAll(List.of("장애", "장애인학생", "장애인등록", "장애인등록증", "장애인증명서", "장애인복지카드", "복지카드", "장애유형", "장애정도", "장애등급", "장애학생지원", "장애학생지원센터", "장애인대상", "장애인전형", "장애인재학생", "장애재학생", "장애인복지법", "장애인복지", "중증장애", "경증장애", "등록장애인", "등록장애학생", "장애인가족", "장애인자녀")); break;
            case 6:
                if (!d0.isEmpty()) w.addAll(List.of(suffixed(d0, "국적", "국민", "국적자", "국적을", "인"))); // 입력한 국적 + 꼬리말
                w.addAll(List.of("한국국민", "한국국적자", "국내국적", "국적", "국적요건", "국적제한", "국적무관", "국적불문", "내국인학생", "내국인재학생", "외국국적", "외국인학생", "외국인유학생", "외국인재학생", "재외국민", "재외동포", "교포", "귀화자", "대한민국국민", "대한민국국적자")); break;
            case 7:
                if (!d0.isEmpty()) w.addAll(List.of(suffixed(d0, "졸업", "졸업자", "재학", "출신자"))); // 입력한 학교 유형 + 꼬리말
                w.addAll(List.of("졸업고교", "졸업고등학교", "출신고등학교", "출신학교명", "고교졸업", "고등학교졸업", "고등학교졸업자", "고교졸업자", "고교출신", "고교소재", "고교소재지", "출신고교소재지", "졸업학교", "졸업학교명", "일반고등학교", "일반계고", "일반계고등학교", "특성화고", "특목고", "자사고", "마이스터고")); break;
            case 8:
                if (!d0.isEmpty()) w.addAll(List.of(suffixed(d0, "특별시", "시", "시민", "거주자", "출신자", "소재", "소재지", "주소", "주민"))); // 입력한 지역 + 꼬리말
                w.addAll(List.of("지역인재", "지역출신", "지역학생", "지역장학", "지역장학금", "거주지역", "거주지소재", "거주지주소", "주소지", "주소지기준", "주민등록", "주민등록상", "주민등록주소", "본적", "출생지", "거주요건", "지역요건", "지역제한", "시도")); break;
            case 9: w.addAll(List.of("기초생활보장수급자", "기초생활보장수급권자", "수급권자", "수급자", "수급자증명서", "수급자확인서", "수급자증명", "기초수급", "기초수급권자", "기초생활수급권자", "기초생활수급자증명", "기초생활보장대상자", "의료급여", "의료급여수급자", "의료급여수급권자", "주거급여", "교육급여", "생계급여수급자", "생계급여수급자격", "생활보호", "국민기초생활", "국민기초생활보장", "국민기초생활수급자", "법정수급자")); break;
            case 10: w.addAll(List.of("차상위계층확인서", "차상위계층증명서", "차상위계층증명", "차상위계층확인", "차상위대상자", "차상위가정", "차상위본인", "차상위수급", "차상위수급자", "차상위자격", "차상위장학금", "차상위지원", "차상위교육", "차상위교육급여", "차상위장애", "차상위한부모", "차상위본인부담경감", "차상위계층학생", "차상위계층대상", "차상위계층가구", "차상위계층가정", "차상위계층자녀", "차상위자녀", "저소득층", "저소득", "저소득가정", "저소득가구", "저소득계층")); break;
            case 11: w.addAll(List.of("다자녀가족", "다자녀장학", "다자녀장학금", "다자녀대상", "다자녀학생", "다자녀출신", "다자녀혜택", "다자녀지원", "다자녀양육", "다자녀증명서", "다자녀확인서", "다자녀기준", "다자녀요건", "다자녀자격", "셋째", "셋째자녀", "셋째이상", "셋째이상자녀", "세자녀", "세자녀이상", "#3자녀", "#3자녀가정", "#3자녀가구", "#3남매", "자녀#3명이상", "자녀#3인이상", "#4자녀이상")); break;
            case 12: w.addAll(List.of("다문화가정자녀", "다문화가족자녀", "다문화학생", "다문화대학생", "다문화출신", "다문화청소년", "다문화장학", "다문화장학금", "다문화대상", "다문화지원", "다문화지원센터", "다문화증명서", "다문화확인서", "다문화가정학생", "다문화가정대상", "다문화가정지원", "다문화배경", "다문화배경학생", "결혼이민자", "결혼이민자자녀", "결혼이민가정", "이주배경", "이주배경학생", "이주배경청소년", "중도입국", "중도입국학생")); break;
            case 13: w.addAll(List.of("한부모가정자녀", "한부모가족자녀", "한부모학생", "한부모가정학생", "한부모가정대상", "한부모대상", "한부모지원", "한부모증명서", "한부모확인서", "한부모가족증명서", "한부모가족복지", "한부모가족지원법", "한부모가족지원", "한부모가정지원", "한부모가정장학", "한부모장학금", "한부모자녀", "한부모출신", "한부모양육", "조손가정", "조손가족", "모자가정", "부자가정", "모부자가정", "미혼부", "미혼모", "미혼부모")); break;
            default: break;
        }
        return w; // 반환
    }

    // ----- 전체 만들기 -----

    public static KeywordPlan build(StudentProfile p) { // 학생 정보로 키워드 계획을 만든다
        KeywordPlan k = new KeywordPlan(); // 새 계획
        k.yearCond(p); // 학년
        k.creditCond(p); // 이수학점
        k.gradeCond(p); // 성적(직전 학기 + 전체 평균)
        k.incomeCond(p); // 소득분위
        k.requiredKeywordCount = k.index.size(); // 필수 조건만으로 만들어진 키워드 수
        for (int i = 0; i < StudentProfile.OPTION_COUNT; i++) { // 선택 사항마다
            if (p.selected[i]) k.optionalCond(i, p); // O로 체크한 것만 키워드를 늘린다
        }
        k.optionalKeywordCount = k.index.size() - k.requiredKeywordCount; // 선택 사항이 늘린 키워드 수
        k.keywords = k.index.keySet().toArray(new String[0]); // 번호 순서대로 배열화
        k.lengths = new int[k.keywords.length]; // 길이 배열
        for (int i = 0; i < k.keywords.length; i++) k.lengths[i] = k.keywords[i].length(); // 길이 기록
        return k; // 완성
    }
}
