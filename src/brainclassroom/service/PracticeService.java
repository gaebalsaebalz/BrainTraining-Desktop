package brainclassroom.service;

import brainclassroom.model.ActivityType;
import brainclassroom.model.AnswerRecord;
import brainclassroom.model.CognitiveArea;
import brainclassroom.model.Difficulty;
import brainclassroom.model.PracticeSession;
import brainclassroom.model.Question;
import brainclassroom.model.QuestionView;
import brainclassroom.model.SessionProgress;
import brainclassroom.model.SessionStatus;
import brainclassroom.model.SessionStatus.Storage.FileRepository;
import brainclassroom.model.SessionStatus.Storage.KnowledgeAnswer;
import brainclassroom.model.SessionStatus.Storage.KnowledgeAreaAssignment;
import brainclassroom.model.SessionStatus.Storage.KnowledgeResult;
import brainclassroom.model.SessionStatus.Storage.ScoreStatus;
// 정답은 모델/서비스 내부에 유지하며 GUI에는 QuestionView만 노출한다.
import java.time.Clock;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

public final class PracticeService {
    /** 2단계 파일/저장 계층이 구현할 의존성. 사용자별 이력만 반환해야 한다. */
    public interface PracticeDataProvider {
        List<Question> loadQuestionBank(String userId);
        /** 해당 사용자 기록을 오래된 순으로 반환한다. */
        Collection<AnswerRecord> loadAnswerHistory(String userId);
    }

    /** Builds the user-scoped knowledge provider from the persistence contract. */
    public static PracticeDataProvider fromRepository(FileRepository repository) {
        Objects.requireNonNull(repository, "repository");
        return new PracticeDataProvider() {
            @Override public List<Question> loadQuestionBank(String userId) {
                try {
                    return repository.loadQuestionBank(userId);
                } catch (IOException e) {
                    throw new UncheckedIOException("지식 문제 파일을 읽지 못했습니다.", e);
                }
            }

            @Override public Collection<AnswerRecord> loadAnswerHistory(String userId) {
                try {
                    List<AnswerRecord> records = new ArrayList<AnswerRecord>();
                    for (KnowledgeResult result : repository.loadKnowledgeResults(userId)) {
                        for (KnowledgeAnswer answer : repository.loadKnowledgeAnswers(result.getSessionId())) {
                            records.add(new AnswerRecord(answer.getQuestionId(), answer.getArea(),
                                    answer.getDifficulty(), answer.getSubmittedAnswer(), answer.isCorrect(),
                                    answer.getSubmittedAt()));
                        }
                    }
                    records.sort(java.util.Comparator.comparing(AnswerRecord::getSubmittedAt));
                    return List.copyOf(records);
                } catch (IOException e) {
                    throw new UncheckedIOException("지식 답안 이력을 읽지 못했습니다.", e);
                }
            }
        };
    }

    private final Clock clock;
    private final Random random;
    private final PracticeDataProvider dataProvider;
    private final FileRepository repository;

    /** 제공자 없이 생성하면 GUI 시작 API는 2단계 연동 전까지 미구현이다. */
    public PracticeService() {
        this(Clock.systemDefaultZone(), new Random(), null);
    }

    /** 시간 초과와 출제 검사용 생성자. */
    public PracticeService(Clock clock, Random random) {
        this(clock, random, null);
    }

    /** 2단계 사용자별 문제/이력 공급자를 연결한다. */
    public PracticeService(Clock clock, Random random, PracticeDataProvider dataProvider) {
        this(clock, random, dataProvider, null);
    }

    public PracticeService(FileRepository repository) {
        this(Clock.systemDefaultZone(), new Random(), fromRepository(repository), repository);
    }

    private PracticeService(Clock clock, Random random, PracticeDataProvider dataProvider,
                            FileRepository repository) {
        this.clock = Objects.requireNonNull(clock, "시계");
        this.random = Objects.requireNonNull(random, "난수");
        this.dataProvider = dataProvider;
        this.repository = repository;
    }

    private PracticeDataProvider requireDataProvider() {
        if (dataProvider == null) {
            throw new UnsupportedOperationException("문제/답안 이력 제공자는 2단계에서 연결합니다.");
        }
        return dataProvider;
    }

    /** GUI 전용 시작 API: 사용자는 선택/로그인 계층이 전달한다. */
    public PracticeSession startTest(String userId, int count, int timeLimitSeconds) {
        requireId(userId, "사용자 ID");
        return startTest(userId, requireDataProvider().loadQuestionBank(userId), count, timeLimitSeconds);
    }

    public PracticeSession startQuiz(String userId, int maxQuestions) {
        requireId(userId, "사용자 ID");
        List<Question> questions = requireDataProvider().loadQuestionBank(userId);
        if (questions.isEmpty()) {
            throw new IllegalArgumentException("문제 파일에 출제할 문항이 없습니다.");
        }
        return startTest(userId, questions, Math.min(questions.size(), maxQuestions), 0);
    }

    public PracticeSession startLearning(String userId, String area, int difficulty,
                                         int count, int timeLimitSeconds) {
        requireId(userId, "사용자 ID");
        return startLearning(userId, requireDataProvider().loadQuestionBank(userId),
                area, difficulty, count, timeLimitSeconds);
    }

    public PracticeSession startReview(String userId, int count, int timeLimitSeconds) {
        requireId(userId, "사용자 ID");
        PracticeDataProvider provider = requireDataProvider();
        return startReview(userId, provider.loadQuestionBank(userId),
                provider.loadAnswerHistory(userId), count, timeLimitSeconds);
    }

    // 문제 목록과 기록 직접 전달 API는 백엔드 조립 계층/검사 코드 전용이다.
    // GUI는 정답이 있는 Question이나 답안 이력을 직접 생성하지 않는다.

    /** 영역과 난이도를 혼합해서 중복 없이 출제한다. */
    public PracticeSession startTest(String userId, List<Question> questionBank, int count, int timeLimitSeconds) {
        requireId(userId, "사용자 ID");
        List<Question> selected = choose(uniqueBank(questionBank), count);
        return new PracticeSession(userId, ActivityType.TEST, selected, timeLimitSeconds, clock);
    }

    //영역 난이도
    public PracticeSession startLearning(String userId, List<Question> questionBank, String area, int difficulty,
                                         int count, int timeLimitSeconds) {
        requireId(userId, "사용자 ID");
        if (area == null || area.trim().isEmpty()) {
            throw new IllegalArgumentException("학습 영역이 필요합니다.");
        }
        if (difficulty < 1 || difficulty > 5) {
            throw new IllegalArgumentException("난이도는 1~5여야 합니다.");
        }
        List<Question> filtered = new ArrayList<Question>();
        for (Question q : uniqueBank(questionBank)) {
            if (q.getArea().equalsIgnoreCase(area.trim()) && q.getDifficulty() == difficulty) {
                filtered.add(q);
            }
        }
        return new PracticeSession(userId, ActivityType.LEARNING,
                choose(filtered, count), timeLimitSeconds, clock);
    }

    /** 질문별 가장 최근 채점 결과가 '오답'인 문제만 복습 대상으로 선정한다. */
    public PracticeSession startReview(String userId, List<Question> questionBank,
                                       Collection<AnswerRecord> answerHistory,
                                       int count, int timeLimitSeconds) {
        requireId(userId, "사용자 ID");
        if (answerHistory == null) {
            throw new IllegalArgumentException("답안 기록이 필요합니다.");
        }
        // 호출자는 기록을 시간순(오래된 것 -> 최신 순)으로 제공한다.
        Map<String, Boolean> latestCorrectByQuestion = new LinkedHashMap<String, Boolean>();
        for (AnswerRecord answer : answerHistory) {
            if (answer == null) {
                throw new IllegalArgumentException("답안 기록에 null 항목이 있습니다.");
            }
            latestCorrectByQuestion.put(answer.getQuestionId(), answer.isCorrect());
        }
        List<Question> wrongQuestions = new ArrayList<Question>();
        for (Question q : uniqueBank(questionBank)) {
            if (Boolean.FALSE.equals(latestCorrectByQuestion.get(q.getId()))) {
                wrongQuestions.add(q);
            }
        }
        return new PracticeSession(userId, ActivityType.REVIEW,
                choose(wrongQuestions, count), timeLimitSeconds, clock);
    }

    /** 프론트엔드에 보여줄 현재 문제. 완료된 회차라면 null. (정답은 포함되지 않음) */
    public QuestionView getCurrentQuestion(PracticeSession session) {
        return Objects.requireNonNull(session, "회차").getCurrentQuestion();
    }

    /** 현재 풀이 수, 전체 문제 수, 남은 시간 조회. */
    public SessionProgress getProgress(PracticeSession session) {
        return Objects.requireNonNull(session, "회차").getProgress();
    }

    /** 답안 제출. TEST일 때는 null, LEARNING/REVIEW일 때는 즉시 피드백. */
    public PracticeSession.Feedback submitAnswer(PracticeSession session,
                                                 String questionId, String submittedAnswer) {
        return Objects.requireNonNull(session, "회차").submitAnswer(questionId, submittedAnswer);
    }

    /** 진행 중인 회차를 조기 완료한다. */
    public void finishEarly(PracticeSession session) {
        Objects.requireNonNull(session, "회차").finishEarly();
    }

    /** 진행 중인 회차를 취소한다. */
    public void cancel(PracticeSession session) {
        Objects.requireNonNull(session, "회차").cancel();
    }

    /** 완료한 회차의 결과. 진행 중 또는 취소된 회차면 IllegalStateException. */
    public PracticeSession.ResultSnapshot getResult(PracticeSession session) {
        return Objects.requireNonNull(session, "회차").getResultSnapshot();
    }

    /** 완료된 회차와 제출 답안을 함께 저장한다. 실패 시 같은 회차로 다시 호출할 수 있다. */
    public void saveResult(PracticeSession session) throws IOException {
        var result = getResult(session);
        List<KnowledgeAreaAssignment> areas = result.getAreaBreakdowns().values().stream()
                .map(area -> new KnowledgeAreaAssignment(area.getArea(), area.getAssignedCount()))
                .toList();
        List<KnowledgeAnswer> answers = result.getAnswerRecords().stream()
                .map(answer -> new KnowledgeAnswer(result.getSessionId(), answer.getQuestionId(),
                        answer.getArea(), answer.getDifficulty(), answer.getSubmittedAnswer(),
                        answer.isCorrect(), answer.getSubmittedAt()))
                .toList();
        var stored = new KnowledgeResult(result.getSessionId(), result.getUserId(), result.getMode(),
                result.getStatus(), result.getStartedAt(), result.getEndedAt(), result.isTimedOut(),
                result.getTotalQuestions(), result.getAnsweredQuestions(), result.getCorrectCount(),
                ScoreStatus.NOT_CALCULATED, areas);
        requireRepository().saveKnowledgeResult(stored, answers);
    }

    public List<KnowledgeResult> getSavedTests(String userId) throws IOException {
        requireId(userId, "사용자 ID");
        return requireRepository().loadKnowledgeResults(userId).stream()
                .filter(result -> result.getActivityType() == ActivityType.TEST)
                .filter(result -> result.getStatus() == SessionStatus.COMPLETED)
                .sorted(Comparator.comparing(KnowledgeResult::getEndedAt).reversed())
                .toList();
    }

    private FileRepository requireRepository() {
        if (repository == null) {
            throw new IllegalStateException("지식퀴즈 저장소가 연결되지 않았습니다.");
        }
        return repository;
    }

    /**
     * [1단계 제안 계약 / 미구현] 인지 측정 시작.
     * 사용자 ID/인지 영역/난이도/측정 단계 수/제한 시간을 받아 진행 상태를 반환한다.
     * 게임별 설정·결과 타입이 확정되기 전까지 실제 동작하지 않는다.
     * SessionProgress의 getTotalSteps/getCompletedSteps로 진행도를 표현한다.
     */
    public SessionProgress startMeasurement(String userId, CognitiveArea area, Difficulty difficulty,
                                            int totalSteps, int timeLimitSeconds) {
        requireId(userId, "사용자 ID");
        Objects.requireNonNull(area, "인지 영역");
        Objects.requireNonNull(difficulty, "인지 난이도");
        if (totalSteps <= 0 || timeLimitSeconds < 0) {
            throw new IllegalArgumentException("단계 수는 1 이상, 제한 시간은 0 이상이어야 합니다.");
        }
        throw new UnsupportedOperationException("미구현: 게임 계약 담당자와 협의 후 2단계에서 구현");
    }

    /** [1단계 제안 계약 / 미구현] 완료된 측정 단계 수로 진행 상태 갱신. */
    public SessionProgress updateMeasurementProgress(String sessionId, int completedSteps) {
        requireId(sessionId, "측정 회차 ID");
        if (completedSteps < 0) {
            throw new IllegalArgumentException("완료한 단계 수는 음수일 수 없습니다.");
        }
        throw new UnsupportedOperationException("미구현: 게임 계약 담당자와 협의 후 2단계에서 구현");
    }

    /** [1단계 제안 계약 / 미구현] 측정 회차 진행 상태 조회. */
    public SessionProgress getMeasurementProgress(String sessionId) {
        requireId(sessionId, "측정 회차 ID");
        throw new UnsupportedOperationException("미구현: 게임 계약 담당자와 협의 후 2단계에서 구현");
    }

    private static void requireId(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(label + "가 필요합니다.");
        }
    }

    private static List<Question> uniqueBank(List<Question> questionBank) {
        Objects.requireNonNull(questionBank, "문제 목록");
        Set<String> ids = new HashSet<String>();
        for (Question q : questionBank) {
            if (q == null) {
                throw new IllegalArgumentException("문제 목록에 null 항목이 있습니다.");
            }
            if (!ids.add(q.getId())) {
                throw new IllegalArgumentException("문제 ID 중복: " + q.getId());
            }
        }
        return questionBank;
    }

    private List<Question> choose(List<Question> candidates, int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("문제 수는 1 이상이어야 합니다.");
        }
        if (candidates.size() < count) {
            throw new IllegalArgumentException("문제가 부족합니다. 요청: " + count
                    + "개, 사용 가능: " + candidates.size() + "개");
        }
        List<Question> shuffled = new ArrayList<Question>(candidates);
        Collections.shuffle(shuffled, random);
        return new ArrayList<Question>(shuffled.subList(0, count));
    }
}

