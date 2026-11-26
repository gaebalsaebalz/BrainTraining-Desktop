package brainclassroom.model;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Session lifecycle and, for the current seven-file constraint, nested storage contracts. */
public enum SessionStatus {
    IN_PROGRESS("IN_PROGRESS"),
    COMPLETED("COMPLETED"),
    CANCELLED("CANCELLED");

    private final String storageCode;

    SessionStatus(String storageCode) { this.storageCode = storageCode; }

    /** Stable textual value for persistence; never use ordinal(). */
    public String getStorageCode() { return storageCode; }

    public static SessionStatus fromStorageCode(String code) {
        for (SessionStatus value : values()) {
            if (value.storageCode.equals(code)) return value;
        }
        throw new IllegalArgumentException("알 수 없는 세션 상태 코드: " + code);
    }

    /** Persistence-facing immutable records and repository method contract. */
    public static final class Storage {
        private Storage() { }

        public enum ScoreStatus { NOT_CALCULATED, CALCULATED }
        public enum AnswerOutcome { CORRECT, INCORRECT, UNANSWERED }
        public enum RewardStatus { NOT_APPLICABLE, NOT_GRANTED, GRANTED }

        public static final class KnowledgeResult {
            private final String sessionId;
            private final String userId;
            private final ActivityType activityType;
            private final SessionStatus status;
            private final Instant startedAt;
            private final Instant endedAt;
            private final boolean timedOut;
            private final int assignedCount;
            private final int answeredCount;
            private final int correctCount;
            private final ScoreStatus scoreStatus;
            private final List<KnowledgeAreaAssignment> areaAssignments;

            public KnowledgeResult(String sessionId, String userId, ActivityType activityType,
                    SessionStatus status, Instant startedAt, Instant endedAt, boolean timedOut,
                    int assignedCount, int answeredCount, int correctCount, ScoreStatus scoreStatus,
                    List<KnowledgeAreaAssignment> areaAssignments) {
                required(sessionId, "sessionId"); required(userId, "userId");
                notNull(activityType, "activityType"); notNull(status, "status");
                notNull(startedAt, "startedAt"); notNull(endedAt, "endedAt");
                notNull(scoreStatus, "scoreStatus");
                if (status == SessionStatus.IN_PROGRESS || endedAt.isBefore(startedAt))
                    throw new IllegalArgumentException("결과는 종료 시각이 있는 종료 회차여야 합니다.");
                if (timedOut && status != SessionStatus.COMPLETED)
                    throw new IllegalArgumentException("시간 초과는 COMPLETED 상태여야 합니다.");
                if (assignedCount < 0 || answeredCount < 0 || correctCount < 0
                        || answeredCount > assignedCount || correctCount > answeredCount)
                    throw new IllegalArgumentException("문항 집계 범위가 올바르지 않습니다.");
                notNull(areaAssignments, "areaAssignments");
                int areaAssignedTotal = 0;
                java.util.Set<String> seenAreas = new java.util.HashSet<String>();
                for (KnowledgeAreaAssignment assignment : areaAssignments) {
                    notNull(assignment, "areaAssignment");
                    if (!seenAreas.add(assignment.getArea()))
                        throw new IllegalArgumentException("areaAssignments must have unique areas");
                    areaAssignedTotal += assignment.getAssignedCount();
                }
                if (areaAssignedTotal != assignedCount)
                    throw new IllegalArgumentException("area assignment total must equal assignedCount");
                this.sessionId = sessionId; this.userId = userId; this.activityType = activityType;
                this.status = status; this.startedAt = startedAt; this.endedAt = endedAt;
                this.timedOut = timedOut; this.assignedCount = assignedCount;
                this.answeredCount = answeredCount; this.correctCount = correctCount;
                this.scoreStatus = scoreStatus;
                this.areaAssignments = java.util.Collections.unmodifiableList(
                        new java.util.ArrayList<KnowledgeAreaAssignment>(areaAssignments));
            }

            public String getSessionId() { return sessionId; }
            public String getUserId() { return userId; }
            public ActivityType getActivityType() { return activityType; }
            public SessionStatus getStatus() { return status; }
            public Instant getStartedAt() { return startedAt; }
            public Instant getEndedAt() { return endedAt; }
            public boolean isTimedOut() { return timedOut; }
            public int getAssignedCount() { return assignedCount; }
            public int getAnsweredCount() { return answeredCount; }
            public int getCorrectCount() { return correctCount; }
            public ScoreStatus getScoreStatus() { return scoreStatus; }
            public List<KnowledgeAreaAssignment> getAreaAssignments() { return areaAssignments; }
        }

        /** Number of questions assigned in one knowledge area for a session. */
        public static final class KnowledgeAreaAssignment {
            private final String area;
            private final int assignedCount;

            public KnowledgeAreaAssignment(String area, int assignedCount) {
                required(area, "area");
                if (assignedCount < 1) throw new IllegalArgumentException("assignedCount must be positive");
                this.area = area;
                this.assignedCount = assignedCount;
            }

            public String getArea() { return area; }
            public int getAssignedCount() { return assignedCount; }
        }

        public static final class KnowledgeAnswer {
            private final String sessionId;
            private final String questionId;
            private final String area;
            private final int difficulty;
            private final String submittedAnswer;
            private final boolean correct;
            private final Instant submittedAt;

            public KnowledgeAnswer(String sessionId, String questionId, String area, int difficulty,
                    String submittedAnswer, boolean correct, Instant submittedAt) {
                required(sessionId, "sessionId"); required(questionId, "questionId");
                required(area, "area"); required(submittedAnswer, "submittedAnswer");
                notNull(submittedAt, "submittedAt");
                if (difficulty < 1 || difficulty > 5)
                    throw new IllegalArgumentException("지식 난이도는 1~5여야 합니다.");
                this.sessionId = sessionId; this.questionId = questionId; this.area = area;
                this.difficulty = difficulty; this.submittedAnswer = submittedAnswer;
                this.correct = correct; this.submittedAt = submittedAt;
            }

            public String getSessionId() { return sessionId; }
            public String getQuestionId() { return questionId; }
            public String getArea() { return area; }
            public int getDifficulty() { return difficulty; }
            public String getSubmittedAnswer() { return submittedAnswer; }
            public boolean isCorrect() { return correct; }
            public Instant getSubmittedAt() { return submittedAt; }
        }

        public static final class MeasurementResult {
            private final String sessionId, userId, gameId, endReason, policyVersion;
            private final CognitiveArea area;
            private final SessionStatus status;
            private final Instant startedAt, endedAt;
            private final Difficulty difficultyAtStart, highestDifficulty;
            private final int correctCount, incorrectCount, unansweredCount;
            private final ScoreStatus scoreStatus;
            private final Double scoreValue;
            private final String reassessmentOfSessionId;

            public MeasurementResult(String sessionId, String userId, String gameId,
                    CognitiveArea area, SessionStatus status, Instant startedAt, Instant endedAt,
                    String endReason, Difficulty difficultyAtStart, Difficulty highestDifficulty,
                    int correctCount, int incorrectCount, int unansweredCount,
                    ScoreStatus scoreStatus, Double scoreValue, String policyVersion,
                    String reassessmentOfSessionId) {
                required(sessionId, "sessionId"); required(userId, "userId");
                required(gameId, "gameId"); required(endReason, "endReason");
                notNull(area, "area"); notNull(status, "status"); notNull(startedAt, "startedAt");
                notNull(endedAt, "endedAt"); notNull(difficultyAtStart, "difficultyAtStart");
                notNull(highestDifficulty, "highestDifficulty"); notNull(scoreStatus, "scoreStatus");
                if (status == SessionStatus.IN_PROGRESS || endedAt.isBefore(startedAt)
                        || correctCount < 0 || incorrectCount < 0 || unansweredCount < 0)
                    throw new IllegalArgumentException("측정 결과 상태·시각·집계가 올바르지 않습니다.");
                if (scoreStatus == ScoreStatus.CALCULATED
                        && (scoreValue == null || !Double.isFinite(scoreValue)))
                    throw new IllegalArgumentException("산출 점수는 유한한 값이어야 합니다.");
                if (scoreStatus == ScoreStatus.NOT_CALCULATED && scoreValue != null)
                    throw new IllegalArgumentException("미산출 점수 값은 null이어야 합니다.");
                optionalRequired(policyVersion, "policyVersion");
                optionalRequired(reassessmentOfSessionId, "reassessmentOfSessionId");
                if (sessionId.equals(reassessmentOfSessionId))
                    throw new IllegalArgumentException("재평가 회차는 원본 회차와 달라야 합니다.");
                this.sessionId = sessionId; this.userId = userId; this.gameId = gameId;
                this.area = area; this.status = status; this.startedAt = startedAt;
                this.endedAt = endedAt; this.endReason = endReason;
                this.difficultyAtStart = difficultyAtStart; this.highestDifficulty = highestDifficulty;
                this.correctCount = correctCount; this.incorrectCount = incorrectCount;
                this.unansweredCount = unansweredCount; this.scoreStatus = scoreStatus;
                this.scoreValue = scoreValue; this.policyVersion = policyVersion;
                this.reassessmentOfSessionId = reassessmentOfSessionId;
            }

            public String getSessionId() { return sessionId; }
            public String getUserId() { return userId; }
            public String getGameId() { return gameId; }
            public CognitiveArea getArea() { return area; }
            public SessionStatus getStatus() { return status; }
            public Instant getStartedAt() { return startedAt; }
            public Instant getEndedAt() { return endedAt; }
            public String getEndReason() { return endReason; }
            public Difficulty getDifficultyAtStart() { return difficultyAtStart; }
            public Difficulty getHighestDifficulty() { return highestDifficulty; }
            public int getCorrectCount() { return correctCount; }
            public int getIncorrectCount() { return incorrectCount; }
            public int getUnansweredCount() { return unansweredCount; }
            public ScoreStatus getScoreStatus() { return scoreStatus; }
            public Double getScoreValue() { return scoreValue; }
            public String getPolicyVersion() { return policyVersion; }
            public String getReassessmentOfSessionId() { return reassessmentOfSessionId; }
        }

        public static final class MeasurementAnswer {
            private final String sessionId, problemId, gameId, submittedInput, errorType, ruleVersion;
            private final CognitiveArea area;
            private final Difficulty difficultyAtPresentation;
            private final AnswerOutcome outcome;
            private final Long responseMillis;

            public MeasurementAnswer(String sessionId, String problemId, String gameId,
                    CognitiveArea area, Difficulty difficultyAtPresentation, String submittedInput,
                    AnswerOutcome outcome, Long responseMillis, String errorType, String ruleVersion) {
                required(sessionId, "sessionId"); required(problemId, "problemId");
                required(gameId, "gameId"); notNull(area, "area");
                notNull(difficultyAtPresentation, "difficultyAtPresentation"); notNull(outcome, "outcome");
                if (outcome == AnswerOutcome.UNANSWERED && submittedInput != null)
                    throw new IllegalArgumentException("미응답에는 제출 입력이 없어야 합니다.");
                if (outcome != AnswerOutcome.UNANSWERED) required(submittedInput, "submittedInput");
                if (responseMillis != null && responseMillis.longValue() < 0)
                    throw new IllegalArgumentException("responseMillis는 음수일 수 없습니다.");
                optionalRequired(errorType, "errorType"); optionalRequired(ruleVersion, "ruleVersion");
                this.sessionId = sessionId; this.problemId = problemId; this.gameId = gameId;
                this.area = area; this.difficultyAtPresentation = difficultyAtPresentation;
                this.submittedInput = submittedInput; this.outcome = outcome;
                this.responseMillis = responseMillis; this.errorType = errorType;
                this.ruleVersion = ruleVersion;
            }

            public String getSessionId() { return sessionId; }
            public String getProblemId() { return problemId; }
            public String getGameId() { return gameId; }
            public CognitiveArea getArea() { return area; }
            public Difficulty getDifficultyAtPresentation() { return difficultyAtPresentation; }
            public String getSubmittedInput() { return submittedInput; }
            public AnswerOutcome getOutcome() { return outcome; }
            public Long getResponseMillis() { return responseMillis; }
            public String getErrorType() { return errorType; }
            public String getRuleVersion() { return ruleVersion; }
        }

        public static final class TrainingProgress {
            private final String userId, gameId, stageId;
            private final SessionStatus status;
            private final int attemptCount, hintCount;
            private final Instant completedAt;
            private final Double bestRecord;
            private final RewardStatus rewardStatus;

            public TrainingProgress(String userId, String gameId, String stageId,
                    SessionStatus status, int attemptCount, int hintCount, Instant completedAt,
                    Double bestRecord, RewardStatus rewardStatus) {
                required(userId, "userId"); required(gameId, "gameId"); required(stageId, "stageId");
                notNull(status, "status"); notNull(rewardStatus, "rewardStatus");
                if (status == SessionStatus.CANCELLED || attemptCount < 0 || hintCount < 0
                        || (status == SessionStatus.COMPLETED && completedAt == null)
                        || (bestRecord != null && !Double.isFinite(bestRecord)))
                    throw new IllegalArgumentException("훈련 진도 값이 올바르지 않습니다.");
                this.userId = userId; this.gameId = gameId; this.stageId = stageId;
                this.status = status; this.attemptCount = attemptCount; this.hintCount = hintCount;
                this.completedAt = completedAt; this.bestRecord = bestRecord;
                this.rewardStatus = rewardStatus;
            }

            public String getUserId() { return userId; }
            public String getGameId() { return gameId; }
            public String getStageId() { return stageId; }
            public SessionStatus getStatus() { return status; }
            public int getAttemptCount() { return attemptCount; }
            public int getHintCount() { return hintCount; }
            public Instant getCompletedAt() { return completedAt; }
            public Double getBestRecord() { return bestRecord; }
            public RewardStatus getRewardStatus() { return rewardStatus; }
        }

        public static final class TrainingResult {
            private final String sessionId, userId, gameId, stageId, rewardId;
            private final SessionStatus status;
            private final int attemptCount, hintCount;
            private final Instant completedAt;
            private final Double recordValue;
            private final RewardStatus rewardStatus;

            public TrainingResult(String sessionId, String userId, String gameId, String stageId,
                    SessionStatus status, int attemptCount, int hintCount, Instant completedAt,
                    Double recordValue, String rewardId, RewardStatus rewardStatus) {
                required(sessionId, "sessionId"); required(userId, "userId");
                required(gameId, "gameId"); required(stageId, "stageId");
                notNull(status, "status"); notNull(rewardStatus, "rewardStatus");
                if (attemptCount < 0 || hintCount < 0
                        || (status == SessionStatus.COMPLETED && completedAt == null)
                        || (status != SessionStatus.COMPLETED && rewardStatus == RewardStatus.GRANTED)
                        || (recordValue != null && !Double.isFinite(recordValue)))
                    throw new IllegalArgumentException("훈련 결과 값이 올바르지 않습니다.");
                if (rewardStatus == RewardStatus.GRANTED) required(rewardId, "rewardId");
                optionalRequired(rewardId, "rewardId");
                this.sessionId = sessionId; this.userId = userId; this.gameId = gameId;
                this.stageId = stageId; this.status = status; this.attemptCount = attemptCount;
                this.hintCount = hintCount; this.completedAt = completedAt;
                this.recordValue = recordValue; this.rewardId = rewardId;
                this.rewardStatus = rewardStatus;
            }

            public String getSessionId() { return sessionId; }
            public String getUserId() { return userId; }
            public String getGameId() { return gameId; }
            public String getStageId() { return stageId; }
            public SessionStatus getStatus() { return status; }
            public int getAttemptCount() { return attemptCount; }
            public int getHintCount() { return hintCount; }
            public Instant getCompletedAt() { return completedAt; }
            public Double getRecordValue() { return recordValue; }
            public String getRewardId() { return rewardId; }
            public RewardStatus getRewardStatus() { return rewardStatus; }
        }

        public static final class ReassessmentLink {
            private final String initialSessionId, reassessmentSessionId, gameId, policyVersion;
            private final Difficulty difficulty;
            private final boolean comparable;

            public ReassessmentLink(String initialSessionId, String reassessmentSessionId,
                    String gameId, Difficulty difficulty, String policyVersion, boolean comparable) {
                required(initialSessionId, "initialSessionId");
                required(reassessmentSessionId, "reassessmentSessionId");
                required(gameId, "gameId"); required(policyVersion, "policyVersion");
                notNull(difficulty, "difficulty");
                if (initialSessionId.equals(reassessmentSessionId))
                    throw new IllegalArgumentException("재평가 회차는 최초 회차와 달라야 합니다.");
                this.initialSessionId = initialSessionId; this.reassessmentSessionId = reassessmentSessionId;
                this.gameId = gameId; this.difficulty = difficulty;
                this.policyVersion = policyVersion; this.comparable = comparable;
            }

            public String getInitialSessionId() { return initialSessionId; }
            public String getReassessmentSessionId() { return reassessmentSessionId; }
            public String getGameId() { return gameId; }
            public Difficulty getDifficulty() { return difficulty; }
            public String getPolicyVersion() { return policyVersion; }
            public boolean isComparable() { return comparable; }
        }

        /** File API used by services. Implementations must preserve complete result/answer writes. */
        public interface FileRepository {
            List<User> loadUsers() throws IOException;
            void saveUser(User user) throws IOException;
            List<StudentCard> loadStudentCards() throws IOException;
            void saveStudentCard(StudentCard card) throws IOException;
            List<StarterAssessmentRecord> loadStarterAssessments(String userId) throws IOException;
            void saveStarterAssessment(StarterAssessmentRecord result) throws IOException;
            List<AreaGameRecord> loadAreaGameRecords(String userId) throws IOException;
            void saveAreaGameRecord(AreaGameRecord result) throws IOException;
            List<LocalTrainingRecord> loadLocalTrainingRecords(String userId) throws IOException;
            void saveLocalTrainingRecord(LocalTrainingRecord result) throws IOException;
            List<Question> loadQuestionBank(String userId) throws IOException;
            Optional<MeasurementConfig> loadMeasurementConfig(String gameId) throws IOException;
            void saveKnowledgeResult(KnowledgeResult result, List<KnowledgeAnswer> answers)
                    throws IOException;
            List<KnowledgeResult> loadKnowledgeResults(String userId) throws IOException;
            List<KnowledgeAnswer> loadKnowledgeAnswers(String sessionId) throws IOException;
            void saveMeasurementResult(MeasurementResult result, List<MeasurementAnswer> answers)
                    throws IOException;
            List<MeasurementResult> loadMeasurementResults(String userId) throws IOException;
            List<MeasurementAnswer> loadMeasurementAnswers(String sessionId) throws IOException;
            void saveTrainingResult(TrainingResult result) throws IOException;
            List<TrainingProgress> loadTrainingProgress(String userId) throws IOException;
            List<TrainingResult> loadTrainingResults(String userId, String gameId) throws IOException;
            void saveReassessmentLink(ReassessmentLink link) throws IOException;
            List<ReassessmentLink> loadReassessmentLinks(String initialSessionId) throws IOException;
        }

        /** UTF-8, versioned TSV repository. Related result files recover from an interrupted commit. */
        public static final class TextFileRepository implements FileRepository {
            private static final String JOURNAL = ".pending-write.txn";
            private final Path directory;

            public TextFileRepository(Path directory) {
                this.directory = Objects.requireNonNull(directory, "directory").toAbsolutePath().normalize();
            }

            @Override public synchronized List<User> loadUsers() throws IOException {
                recover();
                List<User> result = new ArrayList<User>();
                for (String[] f : rows("users.txt", "users", 3))
                    result.add(parse("users.txt", () -> new User(f[0], f[1], integer(f[2]))));
                unique(result.stream().map(User::getUserId).toList(), "users.txt", "userId");
                return List.copyOf(result);
            }

            @Override public synchronized void saveUser(User user) throws IOException {
                recover(); Objects.requireNonNull(user, "user");
                List<String[]> current = rows("users.txt", "users", 3);
                String[] candidate = fields(user.getUserId(), user.getName(), user.getGrade());
                for (String[] f : current) {
                    if (f[0].equals(user.getUserId())) {
                        if (same(f, candidate)) return;
                        throw failure("users.txt", "사용자 ID가 다른 데이터와 중복됩니다.");
                    }
                }
                current.add(candidate); writeRows("users.txt", "users", current);
            }

            @Override public synchronized List<StudentCard> loadStudentCards() throws IOException {
                recover();
                List<User> users = loadUsers();
                List<StudentCard> result = new ArrayList<>();
                for (String[] f : rows("student-cards.txt", "student-cards", 5, 6)) {
                    User user = users.stream().filter(u -> u.getUserId().equals(f[0])).findFirst()
                            .orElseThrow(() -> failure("student-cards.txt", "등록된 사용자를 찾을 수 없습니다."));
                    result.add(parse("student-cards.txt", () ->
                            new StudentCard(user, integer(f[1]), integer(f[2]), f[3], f[4],
                                    f.length == 6 && !f[5].isEmpty() ? java.time.LocalDate.parse(f[5]) : null)));
                }
                unique(result.stream().map(c -> c.user().getUserId()).toList(), "student-cards.txt", "userId");
                unique(result.stream().map(c -> Integer.toString(c.slot())).toList(), "student-cards.txt", "slot");
                return List.copyOf(result);
            }

            /** 사용자와 칸·아바타를 하나의 복구 가능한 트랜잭션으로 저장한다. */
            @Override public synchronized void saveStudentCard(StudentCard card) throws IOException {
                recover(); Objects.requireNonNull(card, "card");
                List<StudentCard> cards = loadStudentCards();
                User user = card.user();
                List<String[]> users = rows("users.txt", "users", 3);
                String[] userRow = fields(user.getUserId(), user.getName(), user.getGrade());
                int userIndex = find(users, user.getUserId(), 0);
                if (userIndex >= 0 && !same(users.get(userIndex), userRow)) {
                    throw failure("users.txt", "사용자 ID가 다른 데이터와 중복됩니다.");
                }
                for (StudentCard old : cards) {
                    if (old.slot() == card.slot() && !old.user().getUserId().equals(user.getUserId())) {
                        throw failure("student-cards.txt", "이미 등록된 칸입니다.");
                    }
                    if (old.user().getUserId().equals(user.getUserId()) && old.slot() != card.slot()) {
                        throw failure("student-cards.txt", "등록된 칸은 변경할 수 없습니다.");
                    }
                }
                List<String[]> profiles = rows("student-cards.txt", "student-cards", 5, 6);
                String[] profileRow = fields(user.getUserId(), card.slot(), card.age(), card.gender(), card.avatar(),
                        card.birthDate() == null ? "" : card.birthDate().toString());
                int profileIndex = find(profiles, user.getUserId(), 0);
                if (profileIndex >= 0 && same(profiles.get(profileIndex), profileRow)) return;
                if (userIndex < 0) users.add(userRow);
                if (profileIndex < 0) profiles.add(profileRow); else profiles.set(profileIndex, profileRow);
                var files = new java.util.LinkedHashMap<String, String>();
                files.put("users.txt", content("users", users));
                files.put("student-cards.txt", content("student-cards", profiles));
                commit(files);
            }

            @Override public synchronized List<StarterAssessmentRecord> loadStarterAssessments(String userId) throws IOException {
                recover(); requireUser(userId, "starter-assessments.txt");
                return starterRecords().stream().filter(result -> result.userId().equals(userId)).toList();
            }

            /** 6개 분야를 함께 저장하고 같은 완료 기록의 재시도는 중복 저장하지 않는다. */
            @Override public synchronized void saveStarterAssessment(StarterAssessmentRecord result) throws IOException {
                recover(); Objects.requireNonNull(result, "result");
                requireUser(result.userId(), "starter-assessments.txt");
                for (StarterAssessmentRecord old : starterRecords()) {
                    if (old.id().equals(result.id())) {
                        if (old.equals(result)) return;
                        throw failure("starter-assessments.txt", "같은 테스트 ID에 다른 결과가 있습니다.");
                    }
                }
                List<String[]> data = rows("starter-assessments.txt", "starter-assessments", 10, 11);
                for (StarterAssessmentRecord.Area area : result.areas()) {
                    data.add(fields(result.id(), result.userId(), result.completedAt(), area.areaId(), area.title(),
                            area.correctCount(), area.attemptedCount(), area.totalCorrectResponseMillis(),
                            area.reachedDifficulty(), area.score(), area.scoreMethod()));
                }
                writeRows("starter-assessments.txt", "starter-assessments", data);
            }

            private List<StarterAssessmentRecord> starterRecords() throws IOException {
                String file = "starter-assessments.txt";
                var groups = new java.util.LinkedHashMap<String, List<String[]>>();
                for (String[] row : rows(file, "starter-assessments", 10, 11)) {
                    groups.computeIfAbsent(row[0], key -> new ArrayList<>()).add(row);
                }
                var results = new ArrayList<StarterAssessmentRecord>();
                for (List<String[]> group : groups.values()) {
                    String[] first = group.getFirst();
                    var areas = new ArrayList<StarterAssessmentRecord.Area>();
                    for (String[] row : group) {
                        if (!first[1].equals(row[1]) || !first[2].equals(row[2])) {
                            throw failure(file, "테스트의 사용자 또는 완료 시각이 일치하지 않습니다.");
                        }
                        areas.add(parse(file, () -> new StarterAssessmentRecord.Area(row[3], row[4],
                                integer(row[5]), integer(row[6]), Long.parseLong(row[7]), integer(row[8]), integer(row[9]), scoreMethod(row))));
                    }
                    results.add(parse(file, () -> new StarterAssessmentRecord(first[0], first[1], Instant.parse(first[2]), areas)));
                }
                return List.copyOf(results);
            }

            @Override public synchronized List<AreaGameRecord> loadAreaGameRecords(String userId) throws IOException {
                recover(); requireUser(userId, "area-game-results.txt");
                return areaGameRecords().stream().filter(record -> record.userId().equals(userId)).toList();
            }

            @Override public synchronized void saveAreaGameRecord(AreaGameRecord result) throws IOException {
                recover(); requireUser(result.userId(), "area-game-results.txt");
                for (AreaGameRecord old : areaGameRecords()) {
                    if (old.id().equals(result.id())) {
                        if (old.equals(result)) return;
                        throw failure("area-game-results.txt", "같은 완료 ID에 다른 결과가 있습니다.");
                    }
                }
                var data = rows("area-game-results.txt", "area-game-results", 10, 11);
                var area = result.result();
                data.add(fields(result.id(), result.userId(), result.completedAt(), area.areaId(), area.title(),
                        area.correctCount(), area.attemptedCount(), area.totalCorrectResponseMillis(),
                        area.reachedDifficulty(), area.score(), area.scoreMethod()));
                writeRows("area-game-results.txt", "area-game-results", data);
            }

            private List<AreaGameRecord> areaGameRecords() throws IOException {
                var results = new ArrayList<AreaGameRecord>();
                String file = "area-game-results.txt";
                for (String[] f : rows(file, "area-game-results", 10, 11)) {
                    results.add(parse(file, () -> new AreaGameRecord(f[0], f[1], Instant.parse(f[2]),
                            new StarterAssessmentRecord.Area(f[3], f[4], integer(f[5]), integer(f[6]),
                                    Long.parseLong(f[7]), integer(f[8]), integer(f[9]), scoreMethod(f)))));
                }
                unique(results.stream().map(AreaGameRecord::id).toList(), file, "id");
                return List.copyOf(results);
            }

            @Override public synchronized List<LocalTrainingRecord> loadLocalTrainingRecords(String userId) throws IOException {
                recover(); requireUser(userId, "local-training-records.txt");
                return localTrainingRecords().stream().filter(record -> record.userId().equals(userId)).toList();
            }

            @Override public synchronized void saveLocalTrainingRecord(LocalTrainingRecord result) throws IOException {
                recover(); requireUser(result.userId(), "local-training-records.txt");
                for (LocalTrainingRecord old : localTrainingRecords()) {
                    if (old.id().equals(result.id())) {
                        if (old.equals(result)) return;
                        throw failure("local-training-records.txt", "같은 완료 ID에 다른 결과가 있습니다.");
                    }
                }
                List<String[]> data = rows("local-training-records.txt", "local-training-records", 7);
                data.add(fields(result.id(), result.userId(), result.areaId(), result.completedAt(), result.score(),
                        result.correctCount(), result.endReason()));
                writeRows("local-training-records.txt", "local-training-records", data);
            }

            private List<LocalTrainingRecord> localTrainingRecords() throws IOException {
                List<LocalTrainingRecord> results = new ArrayList<>();
                String file = "local-training-records.txt";
                for (String[] f : rows(file, "local-training-records", 7)) {
                    results.add(parse(file, () -> new LocalTrainingRecord(f[0], f[1], f[2], Instant.parse(f[3]),
                            f[4] == null ? null : integer(f[4]), integer(f[5]), f[6])));
                }
                unique(results.stream().map(LocalTrainingRecord::id).toList(), file, "id");
                return List.copyOf(results);
            }

            @Override public synchronized List<Question> loadQuestionBank(String userId) throws IOException {
                recover(); required(userId, "userId");
                if (loadUsers().stream().noneMatch(user -> user.getUserId().equals(userId)))
                    throw new IllegalArgumentException("등록되지 않은 사용자 ID입니다.");
                List<Question> out = new ArrayList<Question>();
                String file = "knowledge-questions.txt";
                List<String[]> questionRows;
                if (Files.notExists(directory.resolve(file))) {
                    try (var bundled = TextFileRepository.class.getResourceAsStream("/" + file)) {
                        questionRows = bundled == null ? List.of()
                                : parseRows(file, "knowledge-questions", 8,
                                        new String(bundled.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
                    }
                } else {
                    questionRows = rows(file, "knowledge-questions", 8);
                }
                for (String[] f : questionRows)
                    out.add(parse("knowledge-questions.txt", () -> new Question(f[0], f[1], integer(f[2]), f[3],
                            brainclassroom.model.QuestionType.valueOf(f[4]), decodeOptions(f[5]), f[6], f[7])));
                unique(out.stream().map(Question::getId).toList(), "knowledge-questions.txt", "questionId");
                return List.copyOf(out);
            }

            @Override public synchronized Optional<MeasurementConfig> loadMeasurementConfig(String gameId) throws IOException {
                recover(); required(gameId, "gameId");
                List<String[]> matches = forKey(rows("measurement-configs.txt", "measurement-configs", 8), gameId, 0);
                if (matches.size() > 1) throw failure("measurement-configs.txt", "게임 ID가 중복되었습니다.");
                if (matches.isEmpty()) return Optional.empty();
                String[] f = matches.get(0);
                return Optional.of(parse("measurement-configs.txt", () -> new MeasurementConfig(
                        Difficulty.fromStorageCode(f[1]), Long.parseLong(f[2]), Long.parseLong(f[3]),
                        Long.parseLong(f[4]), Long.parseLong(f[5]), integer(f[6]), f[7])));
            }

            @Override public synchronized void saveKnowledgeResult(KnowledgeResult result,
                    List<KnowledgeAnswer> answers) throws IOException {
                recover(); Objects.requireNonNull(result, "result");
                List<KnowledgeAnswer> safeAnswers = List.copyOf(Objects.requireNonNull(answers, "answers"));
                requireUser(result.getUserId(), "knowledge-results.txt");
                validateKnowledge(result, safeAnswers);
                List<String[]> results = rows("knowledge-results.txt", "knowledge-results", 11);
                List<String[]> assignments = rows("knowledge-area-assignments.txt", "knowledge-area-assignments", 3);
                List<String[]> answerRows = rows("knowledge-answers.txt", "knowledge-answers", 7);
                String[] resultRow = knowledgeResultRow(result);
                int existing = find(results, result.getSessionId(), 0);
                if (existing >= 0) {
                    List<String[]> oldAssignments = forKey(assignments, result.getSessionId(), 0);
                    List<String[]> oldAnswers = forKey(answerRows, result.getSessionId(), 0);
                    if (same(results.get(existing), resultRow)
                            && sameRows(oldAssignments, knowledgeAssignmentRows(result))
                            && sameRows(oldAnswers, safeAnswers.stream().map(TextFileRepository::knowledgeAnswerRow).toList())) return;
                    throw failure("knowledge-results.txt", "회차 ID가 다른 결과와 중복됩니다.");
                }
                results.add(resultRow); assignments.addAll(knowledgeAssignmentRows(result));
                answerRows.addAll(safeAnswers.stream().map(TextFileRepository::knowledgeAnswerRow).toList());
                commit(Map.of("knowledge-results.txt", content("knowledge-results", results),
                        "knowledge-area-assignments.txt", content("knowledge-area-assignments", assignments),
                        "knowledge-answers.txt", content("knowledge-answers", answerRows)));
            }

            @Override public synchronized List<KnowledgeResult> loadKnowledgeResults(String userId) throws IOException {
                recover(); required(userId, "userId");
                List<String[]> resultRows = rows("knowledge-results.txt", "knowledge-results", 11);
                List<String[]> assignmentRows = rows("knowledge-area-assignments.txt", "knowledge-area-assignments", 3);
                List<KnowledgeResult> result = new ArrayList<KnowledgeResult>();
                for (String[] f : resultRows) if (f[1].equals(userId)) {
                    List<KnowledgeAreaAssignment> areas = new ArrayList<KnowledgeAreaAssignment>();
                    for (String[] a : forKey(assignmentRows, f[0], 0))
                        areas.add(parse("knowledge-area-assignments.txt", () -> new KnowledgeAreaAssignment(a[1], integer(a[2]))));
                    result.add(parse("knowledge-results.txt", () -> new KnowledgeResult(f[0], f[1],
                            ActivityType.fromStorageCode(f[2]), fromCode(f[3]), Instant.parse(f[4]), Instant.parse(f[5]),
                            bool(f[6]), integer(f[7]), integer(f[8]), integer(f[9]), ScoreStatus.valueOf(f[10]), areas)));
                }
                unique(result.stream().map(KnowledgeResult::getSessionId).toList(), "knowledge-results.txt", "sessionId");
                return List.copyOf(result);
            }

            @Override public synchronized List<KnowledgeAnswer> loadKnowledgeAnswers(String sessionId) throws IOException {
                recover(); required(sessionId, "sessionId");
                List<KnowledgeAnswer> out = new ArrayList<KnowledgeAnswer>();
                for (String[] f : forKey(rows("knowledge-answers.txt", "knowledge-answers", 7), sessionId, 0))
                    out.add(parse("knowledge-answers.txt", () -> new KnowledgeAnswer(f[0], f[1], f[2], integer(f[3]), f[4], bool(f[5]), Instant.parse(f[6]))));
                unique(out.stream().map(KnowledgeAnswer::getQuestionId).toList(), "knowledge-answers.txt", "questionId");
                return List.copyOf(out);
            }

            @Override public synchronized void saveMeasurementResult(MeasurementResult result,
                    List<MeasurementAnswer> answers) throws IOException {
                recover(); Objects.requireNonNull(result, "result");
                List<MeasurementAnswer> safe = List.copyOf(Objects.requireNonNull(answers, "answers"));
                requireUser(result.getUserId(), "measurement-results.txt");
                validateMeasurement(result, safe);
                List<String[]> results = rows("measurement-results.txt", "measurement-results", 17);
                List<String[]> answersRows = rows("measurement-answers.txt", "measurement-answers", 10);
                String[] row = measurementResultRow(result); int index = find(results, result.getSessionId(), 0);
                List<String[]> newAnswers = safe.stream().map(TextFileRepository::measurementAnswerRow).toList();
                if (index >= 0) {
                    if (same(results.get(index), row) && sameRows(forKey(answersRows, result.getSessionId(), 0), newAnswers)) return;
                    throw failure("measurement-results.txt", "회차 ID가 다른 결과와 중복됩니다.");
                }
                results.add(row); answersRows.addAll(newAnswers);
                commit(Map.of("measurement-results.txt", content("measurement-results", results),
                        "measurement-answers.txt", content("measurement-answers", answersRows)));
            }

            @Override public synchronized List<MeasurementResult> loadMeasurementResults(String userId) throws IOException {
                recover(); required(userId, "userId"); List<MeasurementResult> out = new ArrayList<MeasurementResult>();
                for (String[] f : rows("measurement-results.txt", "measurement-results", 17)) if (f[1].equals(userId))
                    out.add(parse("measurement-results.txt", () -> new MeasurementResult(f[0], f[1], f[2],
                            CognitiveArea.fromStorageCode(f[3]), fromCode(f[4]), Instant.parse(f[5]), Instant.parse(f[6]), f[7],
                            Difficulty.fromStorageCode(f[8]), Difficulty.fromStorageCode(f[9]), integer(f[10]), integer(f[11]),
                            integer(f[12]), ScoreStatus.valueOf(f[13]), f[14] == null ? null : Double.valueOf(f[14]), f[15], f[16])));
                unique(out.stream().map(MeasurementResult::getSessionId).toList(), "measurement-results.txt", "sessionId");
                return List.copyOf(out);
            }

            @Override public synchronized List<MeasurementAnswer> loadMeasurementAnswers(String sessionId) throws IOException {
                recover(); required(sessionId, "sessionId"); List<MeasurementAnswer> out = new ArrayList<MeasurementAnswer>();
                for (String[] f : forKey(rows("measurement-answers.txt", "measurement-answers", 10), sessionId, 0))
                    out.add(parse("measurement-answers.txt", () -> new MeasurementAnswer(f[0], f[1], f[2],
                            CognitiveArea.fromStorageCode(f[3]), Difficulty.fromStorageCode(f[4]), f[5], AnswerOutcome.valueOf(f[6]),
                            f[7] == null ? null : Long.valueOf(f[7]), f[8], f[9])));
                unique(out.stream().map(MeasurementAnswer::getProblemId).toList(), "measurement-answers.txt", "problemId");
                return List.copyOf(out);
            }

            @Override public synchronized void saveTrainingResult(TrainingResult result) throws IOException {
                recover(); Objects.requireNonNull(result, "result");
                requireUser(result.getUserId(), "training-results.txt");
                List<String[]> results = rows("training-results.txt", "training-results", 11);
                List<String[]> progress = rows("training-progress.txt", "training-progress", 9);
                String[] row = trainingResultRow(result); int existing = find(results, result.getSessionId(), 0);
                if (existing >= 0) {
                    if (same(results.get(existing), row)) return;
                    throw failure("training-results.txt", "회차 ID가 다른 결과와 중복됩니다.");
                }
                results.add(row);
                String[] progressRow = fields(result.getUserId(), result.getGameId(), result.getStageId(),
                        result.getStatus().getStorageCode(), result.getAttemptCount(), result.getHintCount(),
                        result.getCompletedAt() == null ? null : result.getCompletedAt().toString(),
                        result.getRecordValue(), result.getRewardStatus().name());
                int pi = findComposite(progress, result.getUserId(), result.getGameId(), result.getStageId());
                if (pi < 0) progress.add(progressRow); else progress.set(pi, progressRow);
                commit(Map.of("training-results.txt", content("training-results", results),
                        "training-progress.txt", content("training-progress", progress)));
            }

            @Override public synchronized List<TrainingProgress> loadTrainingProgress(String userId) throws IOException {
                recover(); required(userId, "userId"); List<TrainingProgress> out = new ArrayList<TrainingProgress>();
                for (String[] f : rows("training-progress.txt", "training-progress", 9)) if (f[0].equals(userId))
                    out.add(parse("training-progress.txt", () -> new TrainingProgress(f[0], f[1], f[2], fromCode(f[3]),
                            integer(f[4]), integer(f[5]), instant(f[6]), decimal(f[7]), RewardStatus.valueOf(f[8]))));
                unique(out.stream().map(p -> p.getGameId() + "\u0000" + p.getStageId()).toList(), "training-progress.txt", "user/game/stage");
                return List.copyOf(out);
            }

            @Override public synchronized List<TrainingResult> loadTrainingResults(String userId, String gameId) throws IOException {
                recover(); required(userId, "userId"); required(gameId, "gameId"); List<TrainingResult> out = new ArrayList<TrainingResult>();
                for (String[] f : rows("training-results.txt", "training-results", 11)) if (f[1].equals(userId) && f[2].equals(gameId))
                    out.add(parse("training-results.txt", () -> new TrainingResult(f[0], f[1], f[2], f[3], fromCode(f[4]),
                            integer(f[5]), integer(f[6]), instant(f[7]), decimal(f[8]), f[9], RewardStatus.valueOf(f[10]))));
                unique(out.stream().map(TrainingResult::getSessionId).toList(), "training-results.txt", "sessionId");
                return List.copyOf(out);
            }

            @Override public synchronized void saveReassessmentLink(ReassessmentLink link) throws IOException {
                recover(); Objects.requireNonNull(link, "link");
                List<String[]> rows = rows("reassessment-links.txt", "reassessment-links", 6);
                List<String[]> measurements = rows("measurement-results.txt", "measurement-results", 17);
                String[] candidate = reassessmentRow(link);
                if (find(measurements, link.getInitialSessionId(), 0) < 0
                        || find(measurements, link.getReassessmentSessionId(), 0) < 0)
                    throw failure("reassessment-links.txt", "연결 대상 측정 회차가 저장되어 있지 않습니다.");
                int i = findPair(rows, link.getInitialSessionId(), link.getReassessmentSessionId());
                if (i >= 0) {
                    if (same(rows.get(i), candidate)) return;
                    throw failure("reassessment-links.txt", "같은 회차 쌍에 다른 연결 정보가 있습니다.");
                }
                for (String[] old : rows) if (old[1].equals(link.getReassessmentSessionId()))
                    throw failure("reassessment-links.txt", "재평가 회차가 이미 다른 연결에 사용되었습니다.");
                rows.add(candidate); writeRows("reassessment-links.txt", "reassessment-links", rows);
            }

            @Override public synchronized List<ReassessmentLink> loadReassessmentLinks(String initialSessionId) throws IOException {
                recover(); required(initialSessionId, "initialSessionId"); List<ReassessmentLink> out = new ArrayList<ReassessmentLink>();
                for (String[] f : forKey(rows("reassessment-links.txt", "reassessment-links", 6), initialSessionId, 0))
                    out.add(parse("reassessment-links.txt", () -> new ReassessmentLink(f[0], f[1], f[2],
                            Difficulty.fromStorageCode(f[3]), f[4], bool(f[5]))));
                unique(out.stream().map(ReassessmentLink::getReassessmentSessionId).toList(), "reassessment-links.txt", "reassessmentSessionId");
                return List.copyOf(out);
            }

            private void validateKnowledge(KnowledgeResult result, List<KnowledgeAnswer> answers) throws IOException {
                if (answers.size() != result.getAnsweredCount()) throw failure("knowledge-answers.txt", "답안 수가 회차 결과와 다릅니다.");
                int correct = 0; Set<String> ids = new HashSet<String>();
                java.util.Map<String, Integer> assigned = new java.util.HashMap<String, Integer>();
                java.util.Map<String, Integer> submitted = new java.util.HashMap<String, Integer>();
                for (KnowledgeAreaAssignment area : result.getAreaAssignments()) assigned.put(area.getArea(), area.getAssignedCount());
                for (KnowledgeAnswer a : answers) {
                    if (!result.getSessionId().equals(a.getSessionId()) || !ids.add(a.getQuestionId()))
                        throw failure("knowledge-answers.txt", "답안의 회차 ID가 다르거나 문항 ID가 중복됩니다.");
                    if (a.isCorrect()) correct++;
                    Integer limit = assigned.get(a.getArea());
                    int count = submitted.merge(a.getArea(), 1, Integer::sum);
                    if (limit == null || count > limit)
                        throw failure("knowledge-answers.txt", "배정 수를 초과했거나 배정되지 않은 분야의 답안입니다.");
                }
                if (correct != result.getCorrectCount()) throw failure("knowledge-results.txt", "정답 수가 답안 기록과 다릅니다.");
            }

            private void validateMeasurement(MeasurementResult result, List<MeasurementAnswer> answers) throws IOException {
                int correct = 0, incorrect = 0, unanswered = 0; Set<String> ids = new HashSet<String>();
                for (MeasurementAnswer a : answers) {
                    if (!result.getSessionId().equals(a.getSessionId()) || !result.getGameId().equals(a.getGameId())
                            || result.getArea() != a.getArea() || !ids.add(a.getProblemId()))
                        throw failure("measurement-answers.txt", "문항 기록의 회차·게임·영역이 다르거나 ID가 중복됩니다.");
                    switch (a.getOutcome()) { case CORRECT -> correct++; case INCORRECT -> incorrect++; case UNANSWERED -> unanswered++; }
                }
                if (correct != result.getCorrectCount() || incorrect != result.getIncorrectCount()
                        || unanswered != result.getUnansweredCount())
                    throw failure("measurement-results.txt", "문항 집계가 결과와 다릅니다.");
            }

            private static AssessmentScoreMethod scoreMethod(String[] row) {
                return row.length == 10 ? AssessmentScoreMethod.LEGACY_PERCENT : AssessmentScoreMethod.valueOf(row[10]);
            }

            private List<String[]> rows(String file, String kind, int... fieldCounts) throws IOException {
                Path path = directory.resolve(file); if (!Files.exists(path)) return new ArrayList<String[]>();
                return parseRows(file, kind, Files.readAllLines(path, StandardCharsets.UTF_8), fieldCounts);
            }

            private static List<String[]> parseRows(String file, String kind, int fieldCount, List<String> lines)
                    throws IOException {
                return parseRows(file, kind, lines, fieldCount);
            }

            private static List<String[]> parseRows(String file, String kind, List<String> lines, int... fieldCounts)
                    throws IOException {
                String header = "#brainclassroom\t" + kind + "\t1";
                if (lines.isEmpty() || !header.equals(lines.get(0))) throw failure(file, "파일 버전 헤더가 올바르지 않습니다.");
                List<String[]> out = new ArrayList<String[]>();
                for (int i = 1; i < lines.size(); i++) {
                    if (lines.get(i).isEmpty()) throw failure(file, "빈 행은 허용되지 않습니다 (" + (i + 1) + "행).");
                    String[] encoded = lines.get(i).split("\t", -1);
                    if (java.util.Arrays.stream(fieldCounts).noneMatch(count -> count == encoded.length))
                        throw failure(file, "필드 수가 올바르지 않습니다 (" + (i + 1) + "행).");
                    String[] decoded = new String[encoded.length];
                    for (int j = 0; j < encoded.length; j++) decoded[j] = unescape(encoded[j]);
                    out.add(decoded);
                }
                return out;
            }

            private void writeRows(String file, String kind, List<String[]> rows) throws IOException {
                writeAtomic(directory.resolve(file), content(kind, rows));
            }

            private String content(String kind, List<String[]> rows) {
                StringBuilder b = new StringBuilder("#brainclassroom\t").append(kind).append("\t1\n");
                for (String[] row : rows) {
                    for (int i = 0; i < row.length; i++) { if (i > 0) b.append('\t'); b.append(escape(row[i])); }
                    b.append('\n');
                }
                return b.toString();
            }

            private void commit(java.util.Map<String, String> files) throws IOException {
                Files.createDirectories(directory);
                StringBuilder journal = new StringBuilder("#brainclassroom\ttransaction\t1\n");
                for (var entry : files.entrySet()) journal.append(entry.getKey()).append('\t')
                        .append(Base64.getEncoder().encodeToString(entry.getValue().getBytes(StandardCharsets.UTF_8))).append('\n');
                writeAtomic(directory.resolve(JOURNAL), journal.toString()); recover();
            }

            private void recover() throws IOException {
                Path journal = directory.resolve(JOURNAL); if (!Files.exists(journal)) return;
                List<String> lines = Files.readAllLines(journal, StandardCharsets.UTF_8);
                if (lines.isEmpty() || !lines.get(0).equals("#brainclassroom\ttransaction\t1"))
                    throw failure(JOURNAL, "복구 기록의 헤더가 올바르지 않습니다.");
                for (int i = 1; i < lines.size(); i++) {
                    String[] f = lines.get(i).split("\t", -1);
                    if (f.length != 2 || f[0].contains("/") || f[0].contains("\\") || f[0].contains(".."))
                        throw failure(JOURNAL, "복구 기록이 손상되었습니다.");
                    try { writeAtomic(directory.resolve(f[0]), new String(Base64.getDecoder().decode(f[1]), StandardCharsets.UTF_8)); }
                    catch (IllegalArgumentException e) { throw failure(JOURNAL, "복구 기록의 인코딩이 손상되었습니다."); }
                }
                Files.deleteIfExists(journal);
            }

            private void writeAtomic(Path target, String text) throws IOException {
                Files.createDirectories(directory);
                Path temp = Files.createTempFile(directory, ".brainclassroom-", ".tmp");
                try {
                    Files.writeString(temp, text, StandardCharsets.UTF_8);
                    try { Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
                    catch (AtomicMoveNotSupportedException e) { Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING); }
                } finally { Files.deleteIfExists(temp); }
            }

            private static String[] knowledgeResultRow(KnowledgeResult x) { return fields(x.getSessionId(), x.getUserId(),
                    x.getActivityType().getStorageCode(), x.getStatus().getStorageCode(), x.getStartedAt(), x.getEndedAt(),
                    x.isTimedOut(), x.getAssignedCount(), x.getAnsweredCount(), x.getCorrectCount(), x.getScoreStatus()); }
            private static List<String[]> knowledgeAssignmentRows(KnowledgeResult x) {
                return x.getAreaAssignments().stream().map(a -> fields(x.getSessionId(), a.getArea(), a.getAssignedCount())).toList();
            }
            private static String[] knowledgeAnswerRow(KnowledgeAnswer x) { return fields(x.getSessionId(), x.getQuestionId(),
                    x.getArea(), x.getDifficulty(), x.getSubmittedAnswer(), x.isCorrect(), x.getSubmittedAt()); }
            private static String[] measurementResultRow(MeasurementResult x) { return fields(x.getSessionId(), x.getUserId(), x.getGameId(),
                    x.getArea().getStorageCode(), x.getStatus().getStorageCode(), x.getStartedAt(), x.getEndedAt(), x.getEndReason(),
                    x.getDifficultyAtStart().getStorageCode(), x.getHighestDifficulty().getStorageCode(), x.getCorrectCount(),
                    x.getIncorrectCount(), x.getUnansweredCount(), x.getScoreStatus(), x.getScoreValue(), x.getPolicyVersion(),
                    x.getReassessmentOfSessionId()); }
            private static String[] measurementAnswerRow(MeasurementAnswer x) { return fields(x.getSessionId(), x.getProblemId(), x.getGameId(),
                    x.getArea().getStorageCode(), x.getDifficultyAtPresentation().getStorageCode(), x.getSubmittedInput(),
                    x.getOutcome(), x.getResponseMillis(), x.getErrorType(), x.getRuleVersion()); }
            private static String[] trainingResultRow(TrainingResult x) { return fields(x.getSessionId(), x.getUserId(), x.getGameId(),
                    x.getStageId(), x.getStatus().getStorageCode(), x.getAttemptCount(), x.getHintCount(), x.getCompletedAt(),
                    x.getRecordValue(), x.getRewardId(), x.getRewardStatus()); }
            private static String[] reassessmentRow(ReassessmentLink x) { return fields(x.getInitialSessionId(), x.getReassessmentSessionId(),
                    x.getGameId(), x.getDifficulty().getStorageCode(), x.getPolicyVersion(), x.isComparable()); }

            private static List<String> decodeOptions(String encoded) {
                if (encoded == null) return List.of();
                List<String> options = new ArrayList<String>();
                for (String value : encoded.split(",", -1))
                    options.add(new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8));
                return List.copyOf(options);
            }

            private static String[] fields(Object... values) {
                String[] out = new String[values.length];
                for (int i = 0; i < values.length; i++) out[i] = values[i] == null ? null
                        : values[i] instanceof Enum<?> e ? e.name() : values[i].toString();
                return out;
            }
            private static String escape(String value) {
                if (value == null) return "~";
                if (value.equals("~")) return "\\~";
                return value.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r");
            }
            private static String unescape(String value) throws IOException {
                if (value.equals("~")) return null;
                StringBuilder b = new StringBuilder(); boolean escaped = false;
                for (int i = 0; i < value.length(); i++) {
                    char c = value.charAt(i);
                    if (escaped) { switch (c) { case '\\' -> b.append('\\'); case 't' -> b.append('\t'); case 'n' -> b.append('\n'); case 'r' -> b.append('\r'); case '~' -> b.append('~'); default -> throw new IOException("알 수 없는 이스케이프 코드입니다."); } escaped = false; }
                    else if (c == '\\') escaped = true; else b.append(c);
                }
                if (escaped) throw new IOException("끝나지 않은 이스케이프입니다."); return b.toString();
            }
            private static int integer(String x) { return Integer.parseInt(x); }
            private static boolean bool(String x) { if ("true".equals(x)) return true; if ("false".equals(x)) return false; throw new IllegalArgumentException("boolean 값이 아닙니다."); }
            private static Instant instant(String x) { return x == null ? null : Instant.parse(x); }
            private static Double decimal(String x) { return x == null ? null : Double.valueOf(x); }
            private static SessionStatus fromCode(String x) { return SessionStatus.fromStorageCode(x); }
            private static List<String[]> forKey(List<String[]> rows, String key, int column) { return rows.stream().filter(r -> key.equals(r[column])).toList(); }
            private static int find(List<String[]> rows, String key, int column) { for (int i = 0; i < rows.size(); i++) if (key.equals(rows.get(i)[column])) return i; return -1; }
            private static int findComposite(List<String[]> rows, String user, String game, String stage) {
                for (int i = 0; i < rows.size(); i++) if (user.equals(rows.get(i)[0]) && game.equals(rows.get(i)[1]) && stage.equals(rows.get(i)[2])) return i;
                return -1;
            }
            private static int findPair(List<String[]> rows, String first, String second) {
                for (int i = 0; i < rows.size(); i++)
                    if (first.equals(rows.get(i)[0]) && second.equals(rows.get(i)[1])) return i;
                return -1;
            }
            private void requireUser(String userId, String file) throws IOException {
                if (loadUsers().stream().noneMatch(user -> user.getUserId().equals(userId)))
                    throw failure(file, "저장되지 않은 사용자 ID를 참조합니다.");
            }
            private static boolean same(String[] a, String[] b) { return java.util.Arrays.equals(a, b); }
            private static boolean sameRows(List<String[]> a, List<String[]> b) {
                if (a.size() != b.size()) return false;
                List<String> left = a.stream().map(r -> String.join("\u0000", java.util.Arrays.stream(r).map(x -> x == null ? "\u0001" : x).toList())).sorted().toList();
                List<String> right = b.stream().map(r -> String.join("\u0000", java.util.Arrays.stream(r).map(x -> x == null ? "\u0001" : x).toList())).sorted().toList();
                return left.equals(right);
            }
            private static void unique(List<String> keys, String file, String label) throws IOException { if (new HashSet<String>(keys).size() != keys.size()) throw failure(file, label + "가 중복되었습니다."); }
            private static IOException failure(String file, String reason) { return new IOException(file + ": " + reason); }
            private static <T> T parse(String file, Factory<T> factory) throws IOException {
                try { return factory.make(); } catch (RuntimeException e) { throw new IOException(file + ": 잘못된 저장 데이터입니다: " + e.getMessage(), e); }
            }
            @FunctionalInterface private interface Factory<T> { T make(); }
        }

        private static void required(String value, String field) {
            if (value == null || value.trim().isEmpty())
                throw new IllegalArgumentException(field + "은(는) 비어 있을 수 없습니다.");
        }

        private static void optionalRequired(String value, String field) {
            if (value != null) required(value, field);
        }

        private static void notNull(Object value, String field) {
            if (value == null) throw new IllegalArgumentException(field + "은(는) null일 수 없습니다.");
        }
    }
}


