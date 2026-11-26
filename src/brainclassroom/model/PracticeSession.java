package brainclassroom.model;
//문제 10개 풀때 진행, 재점, 종료 결과 계산 담당
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** 테스트·학습·복습의 한 회차 상태와 답안 처리.
 * <p>시간 초과는 공통 SessionStatus.COMPLETED + isTimedOut()==true 로 표시한다.
 */
public final class PracticeSession {
    /** 학습/복습에서만 제공되는 즉시 피드백. 테스트에서 반환하지 않는다. */
    public static final class Feedback {
        private final boolean correct;
        private final String explanation;

        private Feedback(boolean correct, String explanation) {
            this.correct = correct;
            this.explanation = explanation;
        }
        public boolean isCorrect() { return correct; }
        public String getExplanation() { return explanation; }
    }

    /** 저장 담당자의 영역별 점수 데이터에 매핑할 회차별 통계. */
    public static final class AreaBreakdown {
        private final String area;
        private final int assignedCount;
        private final int answeredCount;
        private final int correctCount;

        private AreaBreakdown(String area, int assignedCount, int answeredCount, int correctCount) {
            this.area = area;
            this.assignedCount = assignedCount;
            this.answeredCount = answeredCount;
            this.correctCount = correctCount;
        }
        public String getArea() { return area; }
        public int getAssignedCount() { return assignedCount; }
        public int getAnsweredCount() { return answeredCount; }
        public int getCorrectCount() { return correctCount; }
        /** 시간 초과·조기 종료 시 미응답은 오답으로 포함한다. */
        public double getAccuracyPercent() { return 100.0 * correctCount / assignedCount; }
    }

    /** 저장 담당자의 회차 결과에 매핑할 최종 데이터. 저장 기능은 없다. */
    public static final class ResultSnapshot {
        private final String sessionId;
        private final String userId;
        private final ActivityType mode;
        private final SessionStatus status;
        private final boolean timedOut;
        private final Instant startedAt;
        private final Instant endedAt;
        private final int totalQuestions;
        private final int answeredQuestions;
        private final int correctCount;
        private final Map<String, AreaBreakdown> areaBreakdowns;
        private final List<AnswerRecord> answerRecords;

        private ResultSnapshot(String sessionId, String userId, ActivityType mode, SessionStatus status, boolean timedOut,
                               Instant startedAt, Instant endedAt, int totalQuestions, int answeredQuestions, int correctCount,
                               Map<String, AreaBreakdown> areaBreakdowns, List<AnswerRecord> answerRecords) {
            this.sessionId = sessionId;
            this.userId = userId;
            this.mode = mode;
            this.status = status;
            this.timedOut = timedOut;
            this.startedAt = startedAt;
            this.endedAt = endedAt;
            this.totalQuestions = totalQuestions;
            this.answeredQuestions = answeredQuestions;
            this.correctCount = correctCount;
            this.areaBreakdowns = Collections.unmodifiableMap(
                    new LinkedHashMap<String, AreaBreakdown>(areaBreakdowns));
            this.answerRecords = Collections.unmodifiableList(new ArrayList<AnswerRecord>(answerRecords));
        }

        public String getSessionId() { return sessionId; }
        public String getUserId() { return userId; }
        public ActivityType getMode() { return mode; }
        public SessionStatus getStatus() { return status; }
        public boolean isTimedOut() { return timedOut; }
        public Instant getStartedAt() { return startedAt; }
        public Instant getEndedAt() { return endedAt; }
        public int getTotalQuestions() { return totalQuestions; }
        public int getAnsweredQuestions() { return answeredQuestions; }
        public int getCorrectCount() { return correctCount; }
        public int getUnansweredCount() { return totalQuestions - answeredQuestions; }
        public double getAccuracyPercent() { return 100.0 * correctCount / totalQuestions; }
        public Map<String, AreaBreakdown> getAreaBreakdowns() { return areaBreakdowns; }
        public List<AnswerRecord> getAnswerRecords() { return answerRecords; }
    }

    private final String id;
    private final String userId;
    private final ActivityType mode;
    private final List<Question> questions;
    private final List<AnswerRecord> answers = new ArrayList<AnswerRecord>();
    private final Clock clock;
    private final Instant startedAt;
    private final Instant deadline;
    private final int timeLimitSeconds;
    private SessionStatus status = SessionStatus.IN_PROGRESS;
    private boolean timedOut;
    private Instant endedAt;

    public PracticeSession(String userId, ActivityType mode, List<Question> questions, int timeLimitSeconds, Clock clock) {
        this.id = UUID.randomUUID().toString();

        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("사용자 ID가 필요합니다.");
        }
        this.userId = userId.trim();
        this.mode = Objects.requireNonNull(mode, "회차 유형");
        if (questions == null || questions.isEmpty()) {
            throw new IllegalArgumentException("회차에는 문제가 최소 1개 있어야 합니다.");
        }
        if (timeLimitSeconds < 0) {
            throw new IllegalArgumentException("제한 시간은 0초 이상이어야 합니다.");
        }
        for (Question question : questions) {
            Objects.requireNonNull(question, "회차의 문제");
        }
        this.questions = Collections.unmodifiableList(new ArrayList<Question>(questions));
        this.timeLimitSeconds = timeLimitSeconds;
        this.clock = Objects.requireNonNull(clock, "시계");
        this.startedAt = Instant.now(clock);
        this.deadline = timeLimitSeconds == 0 ? null : startedAt.plusSeconds(timeLimitSeconds);
    }

    private void refreshExpiration() {
        if (status == SessionStatus.IN_PROGRESS && deadline != null && !Instant.now(clock).isBefore(deadline)) {
            status = SessionStatus.COMPLETED;
            timedOut = true;
            endedAt = deadline;
        }
    }

    public synchronized String getId() { return id; }
    public synchronized String getUserId() { return userId; }
    public synchronized ActivityType getMode() { return mode; }
    public synchronized SessionStatus getStatus() { refreshExpiration(); return status; }
    public synchronized boolean isTimedOut() { refreshExpiration(); return timedOut; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getDeadline() { return deadline; } // 시간 제한이 없으면 null
    public int getTimeLimitSeconds() { return timeLimitSeconds; }

    /** 마지막 문제가 제출되거나 종료되면 null을 반환한다. */
    public synchronized QuestionView getCurrentQuestion() {
        refreshExpiration();
        return status == SessionStatus.IN_PROGRESS ? questions.get(answers.size()).toView() : null;
    }

    public synchronized SessionProgress getProgress() {
        refreshExpiration();
        long remaining = timeLimitSeconds == 0 ? -1 : (status == SessionStatus.IN_PROGRESS
                ? Math.max(0, ChronoUnit.SECONDS.between(Instant.now(clock), deadline)) : 0);
        return new SessionProgress(id, status, questions.size(), answers.size(), remaining, timedOut);
    }

    /** 제출 성공 후 학습/복습은 Feedback 반환; 테스트는 null 반환. */
    public synchronized Feedback submitAnswer(String questionId, String submittedAnswer) {
        refreshExpiration();
        if (status != SessionStatus.IN_PROGRESS) {
            throw new IllegalStateException("진행 중인 회차에만 답안을 제출할 수 있습니다: " + status);
        }
        Question current = questions.get(answers.size());
        if (!current.getId().equals(questionId)) {
            throw new IllegalArgumentException("현재 문제 ID와 제출한 문제 ID가 다릅니다.");
        }
        if (!current.isValidAnswer(submittedAnswer)) {
            throw new IllegalArgumentException("답안 형식이 올바르지 않습니다.");
        }
        boolean correct = current.isCorrect(submittedAnswer);
        answers.add(new AnswerRecord(current.getId(), current.getArea(), current.getDifficulty(),
                submittedAnswer, correct, Instant.now(clock)));
        if (answers.size() == questions.size()) {
            status = SessionStatus.COMPLETED;
            endedAt = Instant.now(clock);
        }
        return mode == ActivityType.TEST ? null : new Feedback(correct, current.getExplanation());
    }

    /** 전체 문제를 다 풀지 않아도 제출한 답까지 반영해 회차를 완료할 수 있다. */
    public synchronized void finishEarly() {
        refreshExpiration();
        if (status != SessionStatus.IN_PROGRESS) {
            throw new IllegalStateException("진행 중인 회차만 종료할 수 있습니다.");
        }
        status = SessionStatus.COMPLETED;
        endedAt = Instant.now(clock);
    }

    /** 취소된 회차는 결과 저장 대상에서 제외한다. */
    public synchronized void cancel() {
        refreshExpiration();
        if (status != SessionStatus.IN_PROGRESS) {
            throw new IllegalStateException("진행 중인 회차만 취소할 수 있습니다.");
        }
        status = SessionStatus.CANCELLED;
        endedAt = Instant.now(clock);
    }

    /** 회차가 완료/시간 초과된 뒤에만 결과를 계산한다. */
    public synchronized ResultSnapshot getResultSnapshot() {
        refreshExpiration();
        if (status != SessionStatus.COMPLETED) {
            throw new IllegalStateException("완료 또는 시간 초과 회차만 결과를 가져올 수 있습니다.");
        }

        Map<String, int[]> sums = new LinkedHashMap<String, int[]>();
        for (Question q : questions) {
            int[] counts = sums.get(q.getArea());
            if (counts == null) {
                counts = new int[3]; // 지정 수, 제출 수, 정답 수
                sums.put(q.getArea(), counts);
            }
            counts[0]++;
        }
        int correctCount = 0;
        for (AnswerRecord record : answers) {
            int[] counts = sums.get(record.getArea());
            counts[1]++;
            if (record.isCorrect()) {
                counts[2]++;
                correctCount++;
            }
        }
        Map<String, AreaBreakdown> areas = new LinkedHashMap<String, AreaBreakdown>();
        for (Map.Entry<String, int[]> entry : sums.entrySet()) {
            int[] counts = entry.getValue();
            areas.put(entry.getKey(), new AreaBreakdown(entry.getKey(), counts[0], counts[1], counts[2]));
        }
        return new ResultSnapshot(id, userId, mode, status, timedOut, startedAt, endedAt, questions.size(),
                answers.size(), correctCount, areas, answers);
    }
}
