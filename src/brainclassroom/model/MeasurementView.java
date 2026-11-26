package brainclassroom.model;

/** GUI로 전달하는 인지 측정의 읽기 전용 화면·진행 데이터. 정답은 포함하지 않는다. */
public final class MeasurementView {
    private final String sessionId;
    private final String gameId;
    private final SessionStatus status;
    private final RotationProblemView currentProblem;
    private final long remainingMillis;
    private final long elapsedMillis;
    private final int completedQuestions;
    private final int correctCount;
    private final int incorrectCount;
    private final Difficulty currentDifficulty;
    private final Difficulty highestDifficulty;
    private final int correctStreak;
    private final int incorrectStreak;
    private final String endReason;

    public MeasurementView(String sessionId, String gameId, SessionStatus status,
            RotationProblemView currentProblem, long remainingMillis, long elapsedMillis,
            int completedQuestions, int correctCount, int incorrectCount,
            Difficulty currentDifficulty, Difficulty highestDifficulty,
            int correctStreak, int incorrectStreak, String endReason) {
        if (sessionId == null || sessionId.isBlank() || gameId == null || gameId.isBlank()
                || status == null || currentDifficulty == null || highestDifficulty == null
                || remainingMillis < 0 || elapsedMillis < 0 || completedQuestions < 0
                || correctCount < 0 || incorrectCount < 0 || correctStreak < 0 || incorrectStreak < 0
                || completedQuestions != correctCount + incorrectCount) {
            throw new IllegalArgumentException("측정 화면 데이터가 올바르지 않습니다.");
        }
        if (status == SessionStatus.IN_PROGRESS && (currentProblem == null || endReason != null)) {
            throw new IllegalArgumentException("진행 중인 회차에는 문제와 정상 상태가 필요합니다.");
        }
        if (status != SessionStatus.IN_PROGRESS && (currentProblem != null || endReason == null)) {
            throw new IllegalArgumentException("종료된 회차에는 현재 문제가 없어야 합니다.");
        }
        this.sessionId = sessionId;
        this.gameId = gameId;
        this.status = status;
        this.currentProblem = currentProblem;
        this.remainingMillis = remainingMillis;
        this.elapsedMillis = elapsedMillis;
        this.completedQuestions = completedQuestions;
        this.correctCount = correctCount;
        this.incorrectCount = incorrectCount;
        this.currentDifficulty = currentDifficulty;
        this.highestDifficulty = highestDifficulty;
        this.correctStreak = correctStreak;
        this.incorrectStreak = incorrectStreak;
        this.endReason = endReason;
    }

    public String getSessionId() { return sessionId; }
    public String getGameId() { return gameId; }
    public SessionStatus getStatus() { return status; }
    /** 종료·취소 상태에서는 null. */
    public RotationProblemView getCurrentProblem() { return currentProblem; }
    /** 보너스 반영 잔여 시간과 전체 제한 잔여 시간 중 작은 값(ms, 올림). 완료·취소 시 0. */
    public long getRemainingMillis() { return remainingMillis; }
    public long getElapsedMillis() { return elapsedMillis; }
    public int getCompletedQuestions() { return completedQuestions; }
    public int getCorrectCount() { return correctCount; }
    public int getIncorrectCount() { return incorrectCount; }
    public Difficulty getCurrentDifficulty() { return currentDifficulty; }
    public Difficulty getHighestDifficulty() { return highestDifficulty; }
    public int getCorrectStreak() { return correctStreak; }
    public int getIncorrectStreak() { return incorrectStreak; }
    /** 진행 중에는 null, 종료 후에는 TIME_EXPIRED/TOTAL_TIME_LIMIT/QUESTION_LIMIT/CANCELLED. */
    public String getEndReason() { return endReason; }
}
