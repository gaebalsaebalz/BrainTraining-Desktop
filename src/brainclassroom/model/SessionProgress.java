package brainclassroom.model;
//현재 몇번째 문제, 몇문제 풀었는지 확인


public final class SessionProgress {
    private final String sessionId;
    private final SessionStatus status;
    private final int totalQuestions;
    private final int answeredQuestions;
    private final long remainingSeconds;
    private final boolean timedOut;

    /** 지식 문제 수 또는 인지 측정의 단계 수를 이용한 읽기 전용 진행 정보. */
    public SessionProgress(String sessionId, SessionStatus status, int totalQuestions,
                    int answeredQuestions, long remainingSeconds, boolean timedOut) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new IllegalArgumentException("회차 ID가 필요합니다.");
        }
        if (status == null) {
            throw new IllegalArgumentException("진행 상태가 필요합니다.");
        }
        if (totalQuestions <= 0 || answeredQuestions < 0 || answeredQuestions > totalQuestions) {
            throw new IllegalArgumentException("진행 단계 수가 올바르지 않습니다.");
        }
        if (timedOut && status != SessionStatus.COMPLETED) {
            throw new IllegalArgumentException("시간 초과 상태는 COMPLETED로 표시해야 합니다.");
        }
        if (remainingSeconds < -1) {
            throw new IllegalArgumentException("남은 시간은 -1(무제한) 이상이어야 합니다.");
        }
        this.sessionId = sessionId.trim();
        this.status = status;
        this.totalQuestions = totalQuestions;
        this.answeredQuestions = answeredQuestions;
        this.remainingSeconds = remainingSeconds;
        this.timedOut = timedOut;
    }

    public String getSessionId() { return sessionId; }
    public SessionStatus getStatus() { return status; }
    public boolean isTimedOut() { return timedOut; }
    public int getTotalQuestions() { return totalQuestions; }
    public int getAnsweredQuestions() { return answeredQuestions; }
    public int getCurrentQuestionNumber() {
        return status == SessionStatus.IN_PROGRESS ? answeredQuestions + 1 : answeredQuestions;
    }
    public int getRemainingQuestions() { return totalQuestions - answeredQuestions; }
    // 공통 측정 진행 계약에서는 문제 대신 단계(step)로 해석한다.
    public int getTotalSteps() { return totalQuestions; }
    public int getCompletedSteps() { return answeredQuestions; }
    /** 0초 제한(무제한)일 때는 -1. */
    public long getRemainingSeconds() { return remainingSeconds; }
    public double getCompletionPercent() { return 100.0 * answeredQuestions / totalQuestions; }
}
