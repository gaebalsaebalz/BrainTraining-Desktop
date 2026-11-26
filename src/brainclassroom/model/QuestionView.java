package brainclassroom.model;

//사용자에게 보여줄 문제와 선택지 전달하는 클래스
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** 화면에 넘기는 문제 표시용 데이터: 정답·해설이 포함되지 않는다. */
public final class QuestionView {
    private final String id;
    private final String area;
    private final int difficulty;
    private final String prompt;
    private final QuestionType questionType;
    private final List<String> options;

    public QuestionView(String id, String area, int difficulty, String prompt,
                 QuestionType questionType, List<String> options) {
        this.id = requireText(id, "문제 ID");
        this.area = requireText(area, "영역");
        if (difficulty < 1 || difficulty > 5) {
            throw new IllegalArgumentException("난이도는 1~5여야 합니다.");
        }
        this.difficulty = difficulty;
        this.prompt = requireText(prompt, "문제 설명");
        this.questionType = Objects.requireNonNull(questionType, "문제 유형");
        Objects.requireNonNull(options, "선택지");
        for (String option : options) {
            requireText(option, "선택지 내용");
        }
        this.options = Collections.unmodifiableList(new ArrayList<String>(options));
    }

    private static String requireText(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + "은(는) 비어 있을 수 없습니다.");
        }
        return value.trim();
    }

    public String getId() { return id; }
    public String getArea() { return area; }
    public int getDifficulty() { return difficulty; }
    public String getPrompt() { return prompt; }
    public QuestionType getQuestionType() { return questionType; }
    public List<String> getOptions() { return options; }
}
