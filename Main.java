package alor;
import java.util.ArrayList;
import java.util.List;

import java.io.FileReader;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class Main {
	static volatile long benchmarkSink = 0;

	public static void benchmark(JsonArray data, int userYear,
	                             double userGpa, int userIncome) {

	    int repetitions = 20;
	    int warmup = 3;

	    String[] algorithmNames = {
	        "Brute Force", "KMP", "Rabin-Karp"
	    };

	    // JSON에서 공고 본문을 미리 추출
	    List<String> bodies = new ArrayList<>();

	    for (JsonElement element : data) {
	        JsonObject obj = element.getAsJsonObject();
	        bodies.add(obj.get("body").getAsString());
	    }

	    System.out.println("\n========== 알고리즘 실행 시간 비교 ==========");
	    System.out.println("데이터 개수: " + bodies.size());
	    System.out.println("반복 횟수: " + repetitions);

	    for (int algorithm = 1; algorithm <= 3; algorithm++) {

	        long[] times = new long[repetitions];

	        // 자바의 초기 실행 및 최적화 영향을 줄이기 위한 준비 실행
	        for (int w = 0; w < warmup; w++) {
	            long checksum = 0;

	            for (String body : bodies) {
	                checksum += checkEligibility(
	                    body, userYear, userGpa, userIncome, algorithm
	                );
	            }

	            benchmarkSink = checksum;
	        }

	        // 실제 실행 시간 측정
	        for (int r = 0; r < repetitions; r++) {

	            long start = System.nanoTime();
	            long checksum = 0;

	            for (String body : bodies) {
	                checksum += checkEligibility(
	                    body, userYear, userGpa, userIncome, algorithm
	                );
	            }

	            long end = System.nanoTime();

	            times[r] = end - start;
	            benchmarkSink = checksum;
	        }

	        long total = 0;
	        long min = Long.MAX_VALUE;
	        long max = Long.MIN_VALUE;

	        for (long time : times) {
	            total += time;

	            if (time < min) {
	                min = time;
	            }

	            if (time > max) {
	                max = time;
	            }
	        }

	        double average = (double) total / repetitions;

	        System.out.println("\n[" + algorithmNames[algorithm - 1] + "]");
	        System.out.printf("평균 실행 시간: %.3f ms%n", average / 1_000_000);
	        System.out.printf("최소 실행 시간: %.3f ms%n", min / 1_000_000);
	        System.out.printf("최대 실행 시간: %.3f ms%n", max / 1_000_000);
	    }

	    System.out.println("\n============================================");
	}

    private static final String FILE_PATH =
        "C:/Users/jihye/OneDrive/바탕 화면/새 폴더/dataset-B.json";

    // 검색 알고리즘 선택
    public static int search(String text, String pattern, int algorithm) {
        if (algorithm == 1)
            return BruteForce.search(text, pattern);
        else if (algorithm == 2)
            return KMP.search(text, pattern);
        else
            return RabinKarp.search(text, pattern);
    }

    // 여러 키워드 중 하나라도 존재하는지 확인
    public static boolean containsAny(
        String text, String[] keywords, int algorithm) {

        for (String keyword : keywords) {
            if (search(text, keyword, algorithm) != -1)
                return true;
        }

        return false;
    }

    // 1. 성적 조건 검사
    // 1: 충족, 0: 확인 필요, -1: 미충족
    public static int checkGrade(
        String body, double userGpa, int algorithm) {

        String[] noLimit = {
            "성적 제한 없음", "성적제한없음",
            "평점 제한 없음", "성적 무관",
            "성적에 관계없이"
        };

        if (containsAny(body, noLimit, algorithm))
            return 1;

        String regex =
            "(직전학기|전체학기|총\\s*평점|평점\\s*평균|" +
            "평균\\s*평점|평점|성적\\s*평균|학점\\s*평균)" +
            "[^\\n]{0,40}?" +
            "(\\d(?:\\.\\d{1,2})?)\\s*(?:점\\s*)?" +
            "(?:/\\s*(4\\.5|4\\.3))?\\s*이상";

        Matcher matcher = Pattern.compile(regex).matcher(body);

        double requiredGpa = 0;
        boolean found = false;

        while (matcher.find()) {
            double value = Double.parseDouble(matcher.group(2));

            // 4.3 만점 기준을 4.5 만점으로 환산
            if ("4.3".equals(matcher.group(3)))
                value = value * 4.5 / 4.3;

            boolean hasOr = body.contains("또는")
                || body.contains("혹은")
                || body.contains(" or ");

            if (!found) {
                requiredGpa = value;
                found = true;
            }
            else if (hasOr) {
                requiredGpa = Math.min(requiredGpa, value);
            }
            else {
                requiredGpa = Math.max(requiredGpa, value);
            }
        }

        if (!found)
            return 0;

        return userGpa >= requiredGpa ? 1 : -1;
    }

    // 2. 학년 조건 검사
    public static int checkYear(
        String body, int userYear, int algorithm) {

        String compact = body.replaceAll("\\s+", "");

        String[] noLimit = {
            "전학년", "모든학년", "학년제한없음",
            "학년무관", "학년관계없이"
        };

        if (containsAny(body, noLimit, algorithm))
            return 1;

        // 2학년부터 4학년
        Pattern fromToPattern = Pattern.compile(
            "([1-4])학년부터([1-4])학년"
        );

        Matcher fromToMatcher = fromToPattern.matcher(compact);

        if (fromToMatcher.find()) {
            int min = Integer.parseInt(fromToMatcher.group(1));
            int max = Integer.parseInt(fromToMatcher.group(2));

            return userYear >= min && userYear <= max ? 1 : -1;
        }

        // 1학년~4학년 또는 1~4학년
        Pattern rangePattern = Pattern.compile(
            "([1-4])(?:학년)?(?:부터)?(?:~|∼|-)([1-4])학년"
        );

        Matcher rangeMatcher = rangePattern.matcher(compact);

        if (rangeMatcher.find()) {
            int min = Integer.parseInt(rangeMatcher.group(1));
            int max = Integer.parseInt(rangeMatcher.group(2));

            return userYear >= min && userYear <= max ? 1 : -1;
        }

        // N학년 이상 또는 N학년부터
        Pattern minPattern = Pattern.compile(
            "([1-4])학년(?:이상|부터)"
        );

        Matcher minMatcher = minPattern.matcher(compact);

        if (minMatcher.find()) {
            int min = Integer.parseInt(minMatcher.group(1));
            return userYear >= min ? 1 : -1;
        }

        // N학년 이하
        Pattern maxPattern = Pattern.compile(
            "([1-4])학년이하"
        );

        Matcher maxMatcher = maxPattern.matcher(compact);

        if (maxMatcher.find()) {
            int max = Integer.parseInt(maxMatcher.group(1));
            return userYear <= max ? 1 : -1;
        }

        // 특정 학년만 지정된 경우
        Pattern exactPattern = Pattern.compile("([1-4])학년");
        Matcher exactMatcher = exactPattern.matcher(compact);

        int foundYear = -1;

        while (exactMatcher.find()) {
            int value = Integer.parseInt(exactMatcher.group(1));

            if (foundYear == -1)
                foundYear = value;
            else if (foundYear != value)
                return 0;
        }

        if (foundYear != -1)
            return userYear == foundYear ? 1 : -1;

        return 0;
    }

    // 3. 소득분위 조건 검사
    public static int checkIncome(
        String body, int userIncome, int algorithm) {

        String compact = body.replaceAll("\\s+", "");

        String[] noLimit = {
            "소득분위제한없음", "소득구간제한없음",
            "소득제한없음", "소득무관",
            "소득분위무관", "소득구간무관"
        };

        if (containsAny(body, noLimit, algorithm))
            return 1;

        // 1~6분위 또는 1~6구간
        Pattern rangePattern = Pattern.compile(
            "([0-9]{1,2})(?:분위|구간)?(?:~|∼|-)" +
            "([0-9]{1,2})(분위|구간)"
        );

        Matcher rangeMatcher = rangePattern.matcher(compact);

        if (rangeMatcher.find()) {
            int min = Integer.parseInt(rangeMatcher.group(1));
            int max = Integer.parseInt(rangeMatcher.group(2));

            return userIncome >= min && userIncome <= max ? 1 : -1;
        }

        // N분위 이내, N구간 이하
        Pattern limitPattern = Pattern.compile(
            "([0-9]{1,2})(분위|구간)(이내|이하|까지)"
        );

        Matcher limitMatcher = limitPattern.matcher(compact);

        if (limitMatcher.find()) {
            int max = Integer.parseInt(limitMatcher.group(1));
            return userIncome <= max ? 1 : -1;
        }

        // 특정 소득분위 또는 소득구간 지정
        Pattern exactPattern = Pattern.compile(
            "(?:소득분위|소득구간|학자금지원구간)" +
            "[^\\n]{0,20}?([0-9]{1,2})(분위|구간)"
        );

        Matcher exactMatcher = exactPattern.matcher(compact);

        if (exactMatcher.find()) {
            int required = Integer.parseInt(exactMatcher.group(1));
            return userIncome == required ? 1 : -1;
        }

        // 소득 관련 문구가 있지만 기준을 해석하지 못한 경우
        if (containsAny(body,
            new String[]{"소득", "분위", "구간", "학자금지원"},
            algorithm)) {
            return 0;
        }

        return 0;
    }

    public static int checkEligibility(
            String body, int userYear, double userGpa,
            int userIncome, int algorithm) {

        // 본문이 비어 있으면 지원 불가
        if (body == null || body.trim().isEmpty()) {
            return -1;
        }

        int gradeResult = checkGrade(body, userGpa, algorithm);
        int yearResult = checkYear(body, userYear, algorithm);
        int incomeResult = checkIncome(body, userIncome, algorithm);

        // 성적이 불충족하거나 불분명하면 지원 불가
        if (gradeResult != 1) {
            return -1;
        }

        // 학년 또는 소득분위가 명확하게 불충족하면 지원 불가
        if (yearResult == -1 || incomeResult == -1) {
            return -1;
        }

        // 성적 충족 + 학년과 소득분위가 충족 또는 불분명하면 지원 가능
        return 1;
    }
    public static void main(String[] args) {

        Scanner sc = new Scanner(System.in);

        try {
            System.out.println("===== 장학금 검색 시스템 =====");

            System.out.print("학년 입력 (1~4): ");
            int userYear = sc.nextInt();

            System.out.print("평점 입력 (4.5 만점): ");
            double userGpa = sc.nextDouble();

            System.out.print("소득분위 입력 (1~10): ");
            int userIncome = sc.nextInt();

            if (userYear < 1 || userYear > 4 ||
                userGpa < 0 || userGpa > 4.5 ||
                userIncome < 1 || userIncome > 10) {

                System.out.println("입력값을 확인하세요.");
                return;
            }

            System.out.println("\n검색 알고리즘 선택");
            System.out.println("1. Brute Force");
            System.out.println("2. KMP");
            System.out.println("3. Rabin-Karp");
            System.out.print("선택: ");

            int algorithm = sc.nextInt();

            if (algorithm < 1 || algorithm > 3) {
                System.out.println("잘못된 알고리즘 선택입니다.");
                return;
            }

            // JSON 파일 읽기
            JsonArray jsonArray = JsonParser
                .parseReader(new FileReader(FILE_PATH))
                .getAsJsonArray();
           
            int possibleCount = 0;
            int impossibleCount = 0;

            System.out.println("\n===== 검색 결과 =====");

            for (JsonElement element : jsonArray) {

                JsonObject obj = element.getAsJsonObject();

                String title = obj.has("title")
                    ? obj.get("title").getAsString()
                    : "제목 없음";

                String body = obj.has("body")
                    ? obj.get("body").getAsString()
                    : "";

                // 세 가지 조건을 종합하여 판정
                int result = checkEligibility(
                    body, userYear, userGpa, userIncome, algorithm
                );

                if (result == 1) {
                    possibleCount++;
                    System.out.println("[지원 가능 후보] " + title);
                }
                else if (result == -1) {
                    impossibleCount++;
                }
            }

            // 검색 통계
            System.out.println("\n===== 검색 통계 =====");
            System.out.println("지원 가능 공고: " + possibleCount + "개");
            System.out.println("지원 불가 공고: " + impossibleCount + "개");
            
            System.out.println("전체 검색 공고: " +
                (possibleCount + impossibleCount ) + "개");

            benchmark(jsonArray, userYear, userGpa, userIncome);
        }
        catch (Exception e) {
            System.out.println("파일을 읽는 중 오류가 발생했습니다.");
            e.printStackTrace();
        }

        sc.close();
    }
}
