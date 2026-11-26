package brainclassroom.model;
//문제 내용, 정답, 해설가지고 있는 클래스
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class Question {
    
    private final String id;
    private final String area;
    private final int difficulty;
    private final String prompt;
    private final QuestionType questionType;
    private final List<String> options;
    private final String correctAnswer;
    private final String explanation;

    /**
     * CHOICE 정답: 1부터 시작하는 선택지 번호("1", "2", ...).
     * SEQUENCE 정답: 숫자로 된 순서(예: "38164"). 입력 시 공백과 쉼표 허용.
     * SHORT_ANSWER 정답: 앞뒤 공백과 대소문자를 무시하며 내부 연속 공백은 한 칸으로 정리.
     */
    public Question(String id, String area, int difficulty, String prompt,
                    QuestionType questionType, List<String> options,
                    String correctAnswer, String explanation) {
        this.id = requireText(id, "문제 ID");
        this.area = requireText(area, "영역");
        if (difficulty < 1 || difficulty > 5) {
            throw new IllegalArgumentException("난이도는 1~5여야 합니다.");
        }
        this.difficulty = difficulty;
        this.prompt = requireText(prompt, "문제 설명");
        this.questionType = Objects.requireNonNull(questionType, "답안 형식");
        Objects.requireNonNull(options, "선택지");
        for (String option : options) {
            requireText(option, "선택지 내용");
        }
        this.options = Collections.unmodifiableList(new ArrayList<String>(options));
        this.correctAnswer = requireText(correctAnswer, "정답");
        this.explanation = explanation == null ? "" : explanation;

        if (questionType == QuestionType.CHOICE) {
            if (this.options.size() < 2) {
                throw new IllegalArgumentException("선택형 문제는 선택지가 2개 이상 필요합니다.");
            }
            int answerNo;
            try {
                answerNo = Integer.parseInt(this.correctAnswer);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("선택형 정답은 선택지 번호여야 합니다.");
            }
            if (answerNo < 1 || answerNo > this.options.size()) {
                throw new IllegalArgumentException("정답 번호가 선택지 범위를 벗어났습니다.");
            }
        } else if (!this.options.isEmpty()) {
            throw new IllegalArgumentException("SHORT_ANSWER/SEQUENCE 문제에는 선택지를 넣지 않습니다.");
        }
        if (questionType == QuestionType.SEQUENCE && !this.correctAnswer.matches("[0-9]+")) {
            throw new IllegalArgumentException("순서형 정답은 연속된 숫자여야 합니다.");
        }
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + "은(는) 비어 있을 수 없습니다.");
        }
        return value.trim();
    }

    public boolean isValidAnswer(String answer) {
        if (answer == null || answer.trim().isEmpty() || answer.length() > 200) {
            return false;
        }
        if (questionType == QuestionType.CHOICE) {
            try {
                int no = Integer.parseInt(answer.trim());
                return no >= 1 && no <= options.size();
            } catch (NumberFormatException e) {
                return false;
            }
        }
        if (questionType == QuestionType.SEQUENCE) {
            String trimmed = answer.trim();
            if (!trimmed.matches("[0-9,\\s]+") || trimmed.startsWith(",")
                    || trimmed.endsWith(",") || trimmed.contains(",,")) {
                return false;
            }
            String digits = trimmed.replaceAll("[,\\s]", "");
            if (digits.length() != correctAnswer.length()) {
                return false;
            }
            // 순서형은 정답과 동일한 숫자를 빠짐없이 한 번씩 사용해야 한다.
            char[] expected = correctAnswer.toCharArray();
            char[] actual = digits.toCharArray();
            java.util.Arrays.sort(expected);
            java.util.Arrays.sort(actual);
            return java.util.Arrays.equals(expected, actual);
        }
        return true;
    }

    public boolean isCorrect(String answer) {
        if (!isValidAnswer(answer)) {
            return false;
        }
        if (questionType == QuestionType.SEQUENCE) {
            return answer.replaceAll("[,\\s]", "").equals(correctAnswer);
        }
        if (questionType == QuestionType.CHOICE) {
            return Integer.parseInt(answer.trim()) == Integer.parseInt(correctAnswer);
        }
        return normalizeText(answer).equals(normalizeText(correctAnswer));
    }

    private static String normalizeText(String value) {
        return value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public QuestionView toView() {
        return new QuestionView(id, area, difficulty, prompt, questionType, options);
    }

    public String getId() { return id; }
    public String getArea() { return area; }
    public int getDifficulty() { return difficulty; }
    public QuestionType getQuestionType() { return questionType; }
    public String getExplanation() { return explanation; }
    public String getPrompt() { return prompt; }
    public List<String> getOptions() { return options; }
    // 정답은 프론트로 전달하는 QuestionView에 포함하지 않는다.
}
