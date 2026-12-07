package alor;

import java.util.ArrayList;
import java.util.List;

public class ScholarshipMatcher { // 탐색 결과(키워드별 처음 위치)를 보고 "내가 지원할 수 있는 글인지" 판정한다

    static final String[] LIMIT_WORDS = {"중복수혜", "제외", "불가"}; // 제한 표현
    static final int LIMIT_WINDOW = 4; // 내 조건에 맞는 키워드 "바로 뒤 4글자 안"에 제한 표현이 있으면 탈락(예: "휴학생제외", "3학년불가")

    private final KeywordPlan plan; // 키워드 계획

    public ScholarshipMatcher(KeywordPlan plan) { this.plan = plan; } // 계획을 받는다

    private boolean limitedAfter(String text, int pos) { // pos 바로 뒤 4글자 안에 제한 표현이 있는지
        int end = Math.min(text.length(), pos + LIMIT_WINDOW); // 창의 끝
        if (pos >= end) return false; // 창이 비어 있으면 없음
        String window = text.substring(pos, end); // 키워드 바로 뒤 글자들
        for (String w : LIMIT_WORDS) if (window.contains(w)) return true; // 제한 표현이 있으면 true
        return false; // 없음
    }

    // 조건 하나의 판정: 0 = 글이 말하지 않음(영향 없음), 1 = 말했고 내게 맞음, -1 = 말했는데 내게 안 맞거나 제한됨
    private int judgeCond(KeywordPlan.Cond c, String text, int[] first) {
        boolean mentioned = false; // 글이 이 조건을 언급했는가
        boolean matched = false; // 언급한 내용이 내게 맞는가
        boolean limited = false; // 내게 맞는 표현 바로 뒤에 제한 표현이 붙었는가
        for (int t : c.topicIdx) { if (first[t] >= 0) { mentioned = true; break; } } // 언급 키워드가 하나라도 있으면 언급
        int[] matchIdx = c.matchIdx; // 일치 키워드 목록
        if (c.selectorIdx >= 0 && first[c.selectorIdx] >= 0 && c.matchSelIdx != null) matchIdx = c.matchSelIdx; // "직전학기"가 있으면 직전 학기 성적 기준 목록
        for (int m : matchIdx) { // 일치 키워드마다
            if (first[m] >= 0) { // 글에 있으면
                matched = true; // 맞음
                mentioned = true; // 언급이기도 하다
                if (limitedAfter(text, first[m] + plan.lengths[m])) limited = true; // 바로 뒤에 제한 표현이 있는지 확인
            }
        }
        if (!mentioned) return 0; // 글이 알려주지 않은 조건은 결과에 영향을 주지 않는다
        return (matched && !limited) ? 1 : -1; // 맞고 제한이 없으면 통과
    }

    public boolean judge(String text, int[] first) { // 지원 가능한 글이면 true
        for (KeywordPlan.Cond c : plan.conds) { // 필수 조건과 선택한 선택 사항을 모두 확인
            if (judgeCond(c, text, first) == -1) return false; // 하나라도 안 맞으면 탈락
        }
        return true; // 모두 통과(또는 언급 없음)
    }

    public List<String> mentionedOptions(String text, int[] first) { // 이 글이 언급한 선택 사항 이름들(CLI 출력용)
        List<String> out = new ArrayList<>(); // 결과
        for (KeywordPlan.Cond c : plan.conds) { // 조건마다
            if (!c.required && judgeCond(c, text, first) == 1) out.add(c.label); // 선택 사항이고 글이 언급했다면 기록
        }
        return out; // 반환
    }
}
