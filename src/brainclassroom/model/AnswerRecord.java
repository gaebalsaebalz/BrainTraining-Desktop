package brainclassroom.model;

// 사용자가 제출한 답안, 정답 여부와 시각을 보관한다. (점수 산정은 회차 결과에서 담당)
import java.time.Instant;
import java.util.Objects;

public final class AnswerRecord {
    private final String questionId;
    private final String area;
    private final int difficulty;
    private final String submittedAnswer;
    private final boolean correct;
    private final Instant submittedAt;

    public AnswerRecord(String questionId, String area, int difficulty,
                        String submittedAnswer, boolean correct, Instant submittedAt) {
        if (questionId == null || questionId.trim().isEmpty()) {
            throw new IllegalArgumentException("문제 ID가 필요합니다.");
        }
        if (area == null || area.trim().isEmpty()) {
            throw new IllegalArgumentException("영역이 필요합니다.");
        }
        if (difficulty < 1 || difficulty > 5) {
            throw new IllegalArgumentException("난이도는 1~5여야 합니다.");
        }
        this.questionId = questionId.trim();
        this.area = area.trim();
        this.difficulty = difficulty;
        if (submittedAnswer == null || submittedAnswer.trim().isEmpty()) {
            throw new IllegalArgumentException("제출한 답안이 필요합니다.");
        }
        this.submittedAnswer = submittedAnswer;
        this.correct = correct;
        this.submittedAt = Objects.requireNonNull(submittedAt, "제출 시각");
    }

    public String getQuestionId() { return questionId; }
    public String getArea() { return area; }
    public int getDifficulty() { return difficulty; }
    public String getSubmittedAnswer() { return submittedAnswer; }
    public boolean isCorrect() { return correct; }
    public Instant getSubmittedAt() { return submittedAt; }
}
