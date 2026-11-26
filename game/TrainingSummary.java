package brainclassroom.game;

/** 게임이 계산한 실제 종료 값. 점수가 없는 게임은 null로 전달한다. */
public record TrainingSummary(int correctCount, String endReason, Integer score) {
    public static final String PROPERTY = "trainingSummary";

    public TrainingSummary {
        if (correctCount < 0 || endReason == null || endReason.isBlank() || (score != null && score < 0)) {
            throw new IllegalArgumentException("정답 수와 종료 이유가 필요합니다.");
        }
    }

    public TrainingSummary(int correctCount, String endReason) { this(correctCount, endReason, null); }
}
