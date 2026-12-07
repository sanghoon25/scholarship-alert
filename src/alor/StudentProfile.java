package alor;

public class StudentProfile { // 학생 한 명의 정보: 필수 5개 + 선택 14개(O/X와 추가 정보)

    // ===== 필수 입력 사항 =====
    public int year; // 학년(1~4)
    public int credits; // 이수학점(직전 학기에 이수한 학점)
    public double lastGpa; // 직전 학기 성적(4.5 만점)
    public double avgGpa; // 전체 평균 성적(4.5 만점)
    public int income; // 소득분위(0~10)

    // ===== 선택 사항(CLI에서 O/X로 체크하고, O이면 추가 정보 입력) =====
    public static final String[] OPTION_NAMES = { // 선택 사항 이름(번호 0~13, 실험2에서 이 순서대로 하나씩 늘린다)
            "재학 상태", "소속", "봉사활동", "국가유공자", "보훈대상자", "장애인", "국적",
            "출신 학교", "출신 지역", "기초생활수급", "차상위", "다자녀", "다문화", "한부모"
    };
    public static final int OPTION_COUNT = OPTION_NAMES.length; // 선택 사항 개수(14)

    public final boolean[] selected = new boolean[OPTION_COUNT]; // 항목별 O(true) / X(false)
    public final String[][] detail = new String[OPTION_COUNT][]; // 항목별 추가 정보(재학 상태: {상태}, 소속: {단과대학, 학과, 학부}, 국적/출신 학교/출신 지역: {값} ...)

    public int selectedCount() { // O로 체크한 선택 사항 개수
        int c = 0; // 개수
        for (boolean b : selected) if (b) c++; // O이면 1 증가
        return c; // 반환
    }

    // ===== 실험용으로 고정해 둔 학생 1명 =====
    // 모든 실험은 이 학생의 필수 정보로 고정한다(값을 바꾸면 모든 실험이 그 값으로 바뀐다)
    static final int FIXED_YEAR = 3; // 3학년
    static final int FIXED_CREDITS = 18; // 직전 학기 이수학점 18
    static final double FIXED_LAST_GPA = 3.8; // 직전 학기 성적 3.8 / 4.5
    static final double FIXED_AVG_GPA = 3.6; // 전체 평균 성적 3.6 / 4.5
    static final int FIXED_INCOME = 5; // 소득분위 5분위

    public static StudentProfile fixedStudent(int optionCount) { // 필수 정보는 고정, 선택 사항은 앞에서부터 optionCount개만 O로 체크
        StudentProfile p = new StudentProfile(); // 새 학생
        p.year = FIXED_YEAR; // 학년
        p.credits = FIXED_CREDITS; // 이수학점
        p.lastGpa = FIXED_LAST_GPA; // 직전 학기 성적
        p.avgGpa = FIXED_AVG_GPA; // 전체 평균 성적
        p.income = FIXED_INCOME; // 소득분위
        String[][] fixedDetail = { // 선택 사항별 고정 추가 정보(순서는 OPTION_NAMES와 같다)
                {"재학생"}, {"공과대학", "컴퓨터공학과", "컴퓨터공학부"}, {"20"}, {}, {}, {}, {"대한민국"},
                {"일반고"}, {"서울"}, {}, {}, {}, {}, {}
        };
        for (int i = 0; i < OPTION_COUNT; i++) { // 선택 사항마다
            p.detail[i] = fixedDetail[i]; // 추가 정보 저장
            p.selected[i] = i < optionCount; // 앞에서부터 optionCount개만 O
        }
        return p; // 완성된 학생
    }
}
