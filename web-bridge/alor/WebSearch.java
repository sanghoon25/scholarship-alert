package alor;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

public final class WebSearch {
    public static void main(String[] args) throws Exception {
        BufferedReader input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        Map<?, ?> request = (Map<?, ?>) MiniJson.parse(input.readLine());
        StudentProfile student = readStudent(request);
        Dataset dataset = Dataset.load(args[0]);
        String period = (String) request.get("period");
        if (period.length() == 4) dataset = dataset.byYear(Integer.parseInt(period));
        if (period.length() == 7) dataset = dataset.byMonth(period);

        KeywordPlan plan = KeywordPlan.build(student);
        Searchers.Searcher searcher = new Searchers.AhoCorasickSearcher();
        ExperimentRunner.RunResult result = ExperimentRunner.runOnce(searcher, plan, dataset);
        ScholarshipMatcher matcher = new ScholarshipMatcher(plan);
        int[] positions = new int[plan.keywords.length];
        boolean hasOptions = student.selectedCount() > 0;

        PrintWriter output = new PrintWriter(System.out, false, StandardCharsets.UTF_8);
        output.println(dataset.size());
        for (int index : result.candidateIdx) {
            Dataset.Notice notice = dataset.notices.get(index);
            output.print(notice.id);
            if (hasOptions) {
                searcher.firstIndexes(notice.text, positions);
                for (String label : matcher.mentionedOptions(notice.text, positions)) output.print("\t" + label);
            }
            output.println();
        }
        output.flush();
    }

    private static StudentProfile readStudent(Map<?, ?> request) {
        StudentProfile student = new StudentProfile();
        student.year = ((Number) request.get("year")).intValue();
        student.credits = ((Number) request.get("credits")).intValue();
        student.lastGpa = ((Number) request.get("lastGpa")).doubleValue();
        student.avgGpa = ((Number) request.get("avgGpa")).doubleValue();
        student.income = ((Number) request.get("income")).intValue();
        List<?> options = (List<?>) request.get("options");
        if (options.size() != StudentProfile.OPTION_COUNT) throw new IllegalArgumentException("Unknown option count");
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i) instanceof List<?>) {
                List<?> details = (List<?>) options.get(i);
                student.selected[i] = true;
                student.detail[i] = details.toArray(new String[0]);
            }
        }
        return student;
    }
}
