package brainclassroom.onboarding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.LongSupplier;

/**
 * 6개 분야를 분야당 최대 30초 동안 진행하는 로컬 시작 테스트 서비스.
 * 화면은 이 서비스가 제공하는 장면만 표시하고 정답·시간·난이도·점수를 직접 계산하지 않는다.
 */
public final class StarterAssessmentService {
    public static final long AREA_DURATION_MILLIS = 30_000L;
    public static final long MEMORY_PRESENTATION_MILLIS = 2_000L;
    public static final int CORRECT_ANSWERS_PER_DIFFICULTY = 2;
    public static final long SPEED_BONUS_WINDOW_MILLIS = 10_000L;
    public static final long ANSWER_FEEDBACK_MILLIS = 900L;

    private static final List<String> AREA_IDS = List.of(
            "math", "logic", "spatial", "memory", "attention", "flexibility");
    private static final List<String> AREA_TITLES = List.of(
            "수학능력", "논리추론능력", "공간지각능력", "기억력", "주의집중력", "사고전환능력");
    private static final List<String> COLORS = List.of(
            "빨강", "주황", "노랑", "초록", "청록", "민트", "파랑", "남색", "하늘", "보라", "분홍");
    private static final List<String> BASIC_SHAPES = List.of(
            "원", "정삼각형", "사각형", "별", "마름모");

    public enum Phase { MEMORIZE, ANSWER, FEEDBACK }

    public record Feedback(boolean correct, int promotedLevel) { }

    public enum SubmissionStatus { ACCEPTED, AREA_EXPIRED, COMPLETE }

    public enum RefreshStatus { UNCHANGED, AREA_ADVANCED, COMPLETE }

    public enum AreaEndReason { TIME_EXPIRED, SKIPPED }

    /** 발표용 연습은 점수와 평가 답안 기록에 포함되지 않는다. */
    public enum PracticeOutcome { CORRECT, INCORRECT, SKIPPED }

    public record AreaSummary(AssessmentResult.AreaResult result, AreaEndReason reason) { }

    /**
     * 정답·해설이 없는 화면 전용 데이터.
     *
     * <p>시각 데이터 형식:
     * 수학 target/choices는 {@code 색|물체|개수},
     * 논리 sceneItems는 {@code 왼쪽물체,왼쪽물체>오른쪽물체} 또는
     * {@code 왼쪽물체<오른쪽물체,오른쪽물체}이고 choices는 물체 이름,
     * 공간 target/choices와 주의·사고전환 sceneItems/target/choices는
     * {@code 색|도형|회전각도}다. 주의집중력 target은 항상 빈 문자열이다.</p>
     */
    public record QuestionView(String id, String areaId, String areaTitle, int areaNumber,
            int questionNumber, int difficulty, String prompt, List<String> choices,
            List<String> sceneItems, Phase phase, String stimulus, String target,
            int selectionsRequired, int inputLength, long remainingMillis,
            int solvedCount, int attemptedCount, int score) {
        /** 매 응답 뒤 원점수 합계에 최종 결과와 같은 비율을 한 번 적용한다. */
        public int finalScore() {
            return brainclassroom.model.AssessmentScoreMethod.DIFFICULTY_TIME.finalScore(areaId, score);
        }

        public QuestionView {
            choices = List.copyOf(choices);
            sceneItems = List.copyOf(sceneItems);
            if (difficulty < 1 || difficulty > 3 || remainingMillis < 0
                    || solvedCount < 0 || attemptedCount < solvedCount || score < 0) {
                throw new IllegalArgumentException("문제 진행 정보를 확인해 주세요.");
            }
        }
    }

    public record Response(String questionId, String areaId, int difficulty,
            boolean correct, long elapsedMillis) {
        public Response {
            if (difficulty < 1 || difficulty > 3 || elapsedMillis < 0) {
                throw new IllegalArgumentException("응답 정보를 확인해 주세요.");
            }
        }
    }

    private record Task(String id, String areaId, String title, int difficulty, String prompt,
            List<String> choices, List<Integer> correctIndices, String stimulus, String target,
            List<String> sceneItems) {
        private Task {
            choices = List.copyOf(choices);
            correctIndices = List.copyOf(correctIndices);
            sceneItems = List.copyOf(sceneItems);
        }
    }

    private record MarkedChoice(String value, boolean correct) {
    }

    private record ShapeKey(String shape, int rotation) {
    }

    private final List<Response> responses = new ArrayList<>();
    private final List<AssessmentResult.AreaResult> areaResults = new ArrayList<>();
    private final LongSupplier nanoTime;
    private final Random random;

    private enum Mode { FULL, SINGLE_AREA, PREVIEW, PRESENTATION }

    private final int endAreaIndex;
    private final Mode mode;
    private int areaIndex;
    private int attemptedInArea;
    private int correctInArea;
    private int scoreInArea;
    private long totalCorrectResponseMillis;
    private int reachedDifficulty = 1;
    private int questionSerial;
    private long areaStartedNanos;
    private long questionShownNanos;
    private String lastExpiredQuestionId;
    private Task task;
    private boolean awaitingAreaConfirmation;
    private AreaSummary lastAreaSummary;
    private boolean presentationMode;
    private boolean practiceActive;
    private PracticeOutcome practiceOutcome;
    private int initialDifficulty = 1;
    private boolean feedbackEnabled;
    private Task answeredTask;
    private Feedback feedback;
    private long feedbackEndsNanos;

    /** 화면이 판정 연출을 사용할 때만 활성화한다. 점수·기억 제시 시간에서 연출을 제외한다. */
    public synchronized void enableAnswerFeedback() { feedbackEnabled = true; }
    public synchronized Feedback feedback() { return feedback; }

    public StarterAssessmentService() {
        this(System::nanoTime, new Random());
    }

    public StarterAssessmentService(LongSupplier nanoTime) {
        this(nanoTime, new Random());
    }

    public StarterAssessmentService(LongSupplier nanoTime, Random random) {
        this(nanoTime, random, 0, Mode.FULL);
    }

    public static StarterAssessmentService forPresentation() {
        return forPresentation(System::nanoTime);
    }

    public static StarterAssessmentService forPresentation(LongSupplier clock) {
        return new StarterAssessmentService(clock, new Random(), 0, Mode.PRESENTATION);
    }

    /** 기록·이전 분야 진행 없이 해당 분야의 실제 문제를 보여 주는 독립 예시 세션. */
    public static StarterAssessmentService forPreview(String areaId, LongSupplier nanoTime) {
        int index = AREA_IDS.indexOf(areaId);
        if (index < 0) throw new IllegalArgumentException("지원하지 않는 예시 분야입니다: " + areaId);
        // 수학의 세 문제 예시는 중간 두 수·양끝의 수 등 서로 다른 정답 순위를 보여 준다.
        long seed = areaId.equals("math") ? 20261118L : 20261115L;
        return new StarterAssessmentService(nanoTime, new Random(seed), index, Mode.PREVIEW);
    }

    /** 시연 전용 입력 대본. 실제 플레이와 화면 데이터에는 정답을 공개하지 않는다. */
    public synchronized List<Integer> previewInputs() {
        if (mode != Mode.PREVIEW) throw new IllegalStateException("예시 세션에서만 입력 대본을 사용할 수 있습니다.");
        return isMemory(task) ? sequenceDigits(task.stimulus()) : task.correctIndices();
    }

    /** 동일한 출제·시간 규칙으로 지정한 분야 하나만 진행한다. 기존 서비스 상태는 바꾸지 않는다. */
    public StarterAssessmentService singleArea(String areaId) {
        return singleArea(areaId, 1);
    }

    /** 메인에서 고른 1~3단계로 해당 분야의 첫 문제를 만든다. */
    public StarterAssessmentService singleArea(String areaId, int difficulty) {
        int index = AREA_IDS.indexOf(areaId);
        if (index < 0) throw new IllegalArgumentException("지원하지 않는 게임 분야입니다: " + areaId);
        return new StarterAssessmentService(nanoTime, random, index, Mode.SINGLE_AREA, difficulty);
    }

    private StarterAssessmentService(LongSupplier nanoTime, Random random, int initialAreaIndex, Mode mode) {
        this(nanoTime, random, initialAreaIndex, mode, 1);
    }

    private StarterAssessmentService(LongSupplier nanoTime, Random random, int initialAreaIndex, Mode mode,
            int difficulty) {
        if (difficulty < 1 || difficulty > 3) {
            throw new IllegalArgumentException("시작 난이도는 1~3단계입니다.");
        }
        initialDifficulty = difficulty;
        this.mode = mode;
        endAreaIndex = mode == Mode.SINGLE_AREA || mode == Mode.PREVIEW ? initialAreaIndex + 1 : AREA_IDS.size();
        areaIndex = initialAreaIndex;
        this.nanoTime = Objects.requireNonNull(nanoTime);
        this.random = Objects.requireNonNull(random);
        long now = nanoTime.getAsLong();
        startArea(now);
    }

    /**
     * 발표용 시작 테스트: 각 분야마다 시간 제한 없는 연습 1문제를 먼저 푼다.
     * 연습 종료 후 beginTimedArea()를 호출해야 실제 30초 타이머가 시작된다.
     * 난이도 선택은 연습과 본 평가의 시작 문제에 모두 적용한다.
     */
    public synchronized void enablePresentation(int difficulty) {
        if (difficulty < 1 || difficulty > 3) {
            throw new IllegalArgumentException("시작 난이도는 1~3단계입니다.");
        }
        if (presentationMode || mode == Mode.PREVIEW || endAreaIndex != AREA_IDS.size()
                || areaIndex != 0 || attemptedInArea != 0 || !responses.isEmpty()
                || awaitingAreaConfirmation || !areaResults.isEmpty()) {
            throw new IllegalStateException("새 전체 시작 테스트에서만 발표 모드를 설정할 수 있습니다.");
        }
        presentationMode = true;
        initialDifficulty = difficulty;
        reachedDifficulty = difficulty;
        startPractice();
    }

    /** 발표 시작 이후 결과 확인까지 유지되는 세션 상태. 프론트의 저장 정책에도 사용한다. */
    public synchronized boolean isPresentation() {
        return presentationMode || mode == Mode.PRESENTATION;
    }

    /** 분야별 연습과 결과 확인을 포함하는 발표 경로인지 반환한다. */
    public synchronized boolean usesPresentationPractice() {
        return presentationMode;
    }

    public synchronized boolean isPracticing() {
        return practiceActive;
    }

    public synchronized boolean isPracticeAnswered() {
        return practiceActive && practiceOutcome != null && feedback == null;
    }

    public synchronized PracticeOutcome practiceOutcome() {
        if (!isPracticeAnswered()) {
            throw new IllegalStateException("연습 문제를 먼저 풀어주세요.");
        }
        return practiceOutcome;
    }

    /** 연습 답안 없이 넘어가도 본 평가 점수·제출 수는 변하지 않는다. */
    public synchronized void skipPractice() {
        if (!practiceActive || practiceOutcome != null) {
            throw new IllegalStateException("건너뛸 연습 문제가 없습니다.");
        }
        practiceOutcome = PracticeOutcome.SKIPPED;
        task = null;
    }

    /** 사용자가 명시적으로 시작할 때만 타이머·실제 문제를 새로 생성한다. */
    public synchronized void beginTimedArea() {
        if (!practiceActive || practiceOutcome == null || isComplete()
                || awaitingAreaConfirmation) {
            throw new IllegalStateException("연습을 마친 뒤 본 평가를 시작해 주세요.");
        }
        practiceActive = false;
        practiceOutcome = null;
        startArea(nanoTime.getAsLong());
    }

    /** 발표용으로 현재 분야를 즉시 마친다. 미제출 문제는 점수·시도 수에서 제외한다. */
    public synchronized SubmissionStatus skipPresentationArea(String questionId) {
        if (!presentationMode || practiceActive) {
            throw new IllegalStateException("발표용 본 평가에서만 분야를 건너뛸 수 있습니다.");
        }
        long now = nanoTime.getAsLong();
        SubmissionStatus boundary = submissionBoundary(questionId, now);
        if (boundary != null) return boundary;
        requireCurrent(questionId);
        completeArea(AreaEndReason.SKIPPED);
        return isComplete() ? SubmissionStatus.COMPLETE : SubmissionStatus.ACCEPTED;
    }

    public synchronized boolean isComplete() {
        return areaIndex == endAreaIndex;
    }

    public synchronized boolean isAwaitingAreaConfirmation() {
        return awaitingAreaConfirmation;
    }

    public synchronized AreaSummary areaSummary() {
        if (!awaitingAreaConfirmation) {
            throw new IllegalStateException("확인할 분야 결과가 없습니다.");
        }
        return lastAreaSummary;
    }

    /** 결과·다음 분야 안내 확인 후에만 다음 분야의 출제와 시간을 시작한다. */
    public synchronized void confirmArea() {
        if (!awaitingAreaConfirmation) {
            throw new IllegalStateException("이미 확인한 분야입니다.");
        }
        awaitingAreaConfirmation = false;
        if (!isComplete()) {
            attemptedInArea = 0;
            correctInArea = 0;
            scoreInArea = 0;
            totalCorrectResponseMillis = 0;
            reachedDifficulty = initialDifficulty;
            if (presentationMode) startPractice();
            else startArea(nanoTime.getAsLong());
        }
    }

    public synchronized RefreshStatus refresh() {
        if (isComplete()) {
            return RefreshStatus.COMPLETE;
        }
        return refreshAt(nanoTime.getAsLong());
    }

    public synchronized QuestionView current() {
        long now = nanoTime.getAsLong();
        if (!isComplete()) {
            refreshAt(now);
        }
        if (isComplete()) {
            throw new IllegalStateException("시작 테스트가 완료되었습니다.");
        }
        if (awaitingAreaConfirmation) {
            throw new IllegalStateException("분야 결과를 확인한 뒤 다음 테스트를 시작해 주세요.");
        }
        if (practiceActive && practiceOutcome != null && feedback == null) {
            throw new IllegalStateException("연습 결과를 확인하고 본 평가를 시작해 주세요.");
        }
        Task shown = answeredTask == null ? task : answeredTask;
        boolean memorizing = feedback == null && isMemory(shown) && questionElapsedMillis(now) < MEMORY_PRESENTATION_MILLIS;
        boolean memoryAnswer = isMemory(shown) && !memorizing;
        return new QuestionView(shown.id(), shown.areaId(), shown.title(), areaIndex + 1,
                feedback == null || practiceActive ? attemptedInArea + 1 : attemptedInArea, shown.difficulty(), shown.prompt(),
                memorizing || memoryAnswer ? List.of() : shown.choices(), shown.sceneItems(),
                feedback != null ? Phase.FEEDBACK : memorizing ? Phase.MEMORIZE : Phase.ANSWER,
                memorizing ? shown.stimulus() : "", shown.target(), shown.correctIndices().size(),
                isMemory(shown) ? sequenceLength(shown.stimulus()) : 0, remainingMillisAt(now),
                correctInArea, attemptedInArea, scoreInArea);
    }

    public synchronized SubmissionStatus submit(String questionId, int choiceIndex) {
        long now = nanoTime.getAsLong();
        SubmissionStatus boundary = submissionBoundary(questionId, now);
        if (boundary != null) {
            return boundary;
        }
        requireCurrent(questionId);
        if (isMemory(task) || task.correctIndices().size() != 1) {
            throw new IllegalStateException("현재 문제는 그림 하나를 고르는 방식이 아닙니다.");
        }
        if (choiceIndex < 0 || choiceIndex >= task.choices().size()) {
            throw new IllegalArgumentException("보기를 선택해 주세요.");
        }
        return finish(task.correctIndices().getFirst() == choiceIndex, now);
    }

    public synchronized SubmissionStatus submitPair(String questionId, List<Integer> choiceIndices) {
        long now = nanoTime.getAsLong();
        SubmissionStatus boundary = submissionBoundary(questionId, now);
        if (boundary != null) {
            return boundary;
        }
        requireCurrent(questionId);
        if (!task.areaId().equals("math") || task.correctIndices().size() != 2) {
            throw new IllegalStateException("현재 문제는 두 묶음을 고르는 방식이 아닙니다.");
        }
        if (choiceIndices == null || choiceIndices.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("서로 다른 물체 묶음 두 개를 골라 주세요.");
        }
        List<Integer> submitted = choiceIndices.stream().distinct().sorted().toList();
        if (submitted.size() != 2
                || submitted.stream().anyMatch(value -> value < 0 || value >= task.choices().size())) {
            throw new IllegalArgumentException("서로 다른 물체 묶음 두 개를 골라 주세요.");
        }
        return finish(submitted.equals(task.correctIndices().stream().sorted().toList()), now);
    }

    public synchronized SubmissionStatus submitSequence(String questionId, List<Integer> digits) {
        long now = nanoTime.getAsLong();
        SubmissionStatus boundary = submissionBoundary(questionId, now);
        if (boundary != null) {
            return boundary;
        }
        requireCurrent(questionId);
        if (!isMemory(task)) {
            throw new IllegalStateException("현재 문제는 숫자 순서 입력 방식이 아닙니다.");
        }
        if (questionElapsedMillis(now) < MEMORY_PRESENTATION_MILLIS) {
            throw new IllegalStateException("먼저 제시된 순서를 기억해 주세요.");
        }
        if (digits == null || digits.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("기억한 숫자를 순서대로 모두 입력해 주세요.");
        }
        List<Integer> submitted = List.copyOf(digits);
        if (submitted.size() != sequenceLength(task.stimulus())
                || submitted.stream().anyMatch(value -> value < 0 || value > 9)) {
            throw new IllegalArgumentException("기억한 숫자를 순서대로 모두 입력해 주세요.");
        }
        return finish(submitted.equals(sequenceDigits(task.stimulus())), now);
    }

    /** 현재 문제를 제출하지 않고 분야를 끝낸다. 발표 시연에서는 첫 문제부터 허용한다. */
    public synchronized SubmissionStatus skipArea(String questionId) {
        if (practiceActive) {
            throw new IllegalStateException("연습 중에는 평가 분야를 건너뛸 수 없습니다.");
        }
        long now = nanoTime.getAsLong();
        SubmissionStatus boundary = submissionBoundary(questionId, now);
        if (boundary != null) {
            return boundary;
        }
        requireCurrent(questionId);
        if (!isPresentation() && task.difficulty() != 3) {
            throw new IllegalStateException("3단계에 도달한 뒤 다음 분야로 넘어갈 수 있습니다.");
        }
        completeArea(AreaEndReason.SKIPPED);
        return isComplete() ? SubmissionStatus.COMPLETE : SubmissionStatus.ACCEPTED;
    }

    public synchronized List<Response> responses() {
        return List.copyOf(responses);
    }

    public synchronized AssessmentResult result() {
        if (!isComplete() || areaResults.size() != AREA_IDS.size()) {
            throw new IllegalStateException("6개 분야를 모두 마친 뒤 결과를 볼 수 있습니다.");
        }
        return new AssessmentResult(areaResults);
    }

    /** 정답 한 문제의 난이도 기본점수와 최대 50% 시간 보너스. 오답은 0점이다. */
    public static int scoreAnswer(int difficulty, long elapsedMillis, boolean correct) {
        if (difficulty < 1 || difficulty > 3 || elapsedMillis < 0) {
            throw new IllegalArgumentException("점수 입력 범위를 확인해 주세요.");
        }
        if (!correct) return 0;
        int base = difficulty * 100;
        double speed = 1.0 - Math.min(elapsedMillis, SPEED_BONUS_WINDOW_MILLIS)
                / (double) SPEED_BONUS_WINDOW_MILLIS;
        return base + (int) Math.round(base * .5 * speed);
    }

    private SubmissionStatus submissionBoundary(String questionId, long now) {
        if (feedback != null) throw new IllegalStateException("판정 연출 중에는 제출할 수 없습니다.");
        if (practiceActive && practiceOutcome != null) {
            throw new IllegalStateException("이미 종료한 연습 문제입니다.");
        }
        RefreshStatus refreshed = refreshAt(now);
        if (refreshed == RefreshStatus.COMPLETE) {
            return SubmissionStatus.COMPLETE;
        }
        if (refreshed == RefreshStatus.AREA_ADVANCED
                || Objects.equals(questionId, lastExpiredQuestionId)) {
            return SubmissionStatus.AREA_EXPIRED;
        }
        if (awaitingAreaConfirmation) {
            throw new IllegalStateException("분야 결과 확인 중에는 제출할 수 없습니다.");
        }
        return null;
    }

    private void requireCurrent(String questionId) {
        if (questionId == null || !task.id().equals(questionId)) {
            throw new IllegalArgumentException("이미 처리했거나 현재 문제가 아닌 요청입니다.");
        }
    }

    private SubmissionStatus finish(boolean correct, long now) {
        Task answered = task;
        long responseMillis = questionElapsedMillis(now)
                - (isMemory(task) ? MEMORY_PRESENTATION_MILLIS : 0);
        responseMillis = Math.max(0, responseMillis);
        if (practiceActive) {
            practiceOutcome = correct ? PracticeOutcome.CORRECT : PracticeOutcome.INCORRECT;
            task = null;
            beginFeedback(answered, correct, 0, now);
            return SubmissionStatus.ACCEPTED;
        }
        responses.add(new Response(task.id(), task.areaId(), task.difficulty(), correct, responseMillis));
        attemptedInArea++;
        scoreInArea += scoreAnswer(task.difficulty(), responseMillis, correct);
        if (correct) {
            correctInArea++;
            totalCorrectResponseMillis += responseMillis;
        }
        task = generateTask();
        questionShownNanos = now;
        beginFeedback(answered, correct, correct && task.difficulty() > answered.difficulty() ? task.difficulty() : 0, now);
        return SubmissionStatus.ACCEPTED;
    }

    private void beginFeedback(Task answered, boolean correct, int promotedLevel, long now) {
        if (!feedbackEnabled) return;
        answeredTask = answered;
        feedback = new Feedback(correct, promotedLevel);
        long durationNanos = ANSWER_FEEDBACK_MILLIS * 1_000_000L;
        feedbackEndsNanos = now + durationNanos;
        if (!practiceActive) {
            areaStartedNanos += durationNanos;
            questionShownNanos = feedbackEndsNanos;
        }
    }

    private RefreshStatus refreshAt(long now) {
        if (feedback != null) {
            if (now < feedbackEndsNanos) return RefreshStatus.UNCHANGED;
            feedback = null;
            answeredTask = null;
        }
        if (isComplete()) {
            return RefreshStatus.COMPLETE;
        }
        if (awaitingAreaConfirmation || practiceActive) {
            return RefreshStatus.UNCHANGED;
        }
        if (areaElapsedMillis(now) < AREA_DURATION_MILLIS) {
            return RefreshStatus.UNCHANGED;
        }
        lastExpiredQuestionId = task.id();
        completeArea(AreaEndReason.TIME_EXPIRED);
        return isComplete() ? RefreshStatus.COMPLETE : RefreshStatus.AREA_ADVANCED;
    }

    private void completeArea(AreaEndReason reason) {
        String areaId = AREA_IDS.get(areaIndex);
        String title = AREA_TITLES.get(areaIndex);
        areaResults.add(new AssessmentResult.AreaResult(areaId, title, correctInArea,
                attemptedInArea, totalCorrectResponseMillis, reachedDifficulty, scoreInArea));
        lastAreaSummary = new AreaSummary(areaResults.getLast(), reason);
        awaitingAreaConfirmation = true;
        areaIndex++;
        task = null;
    }

    private void startPractice() {
        practiceActive = true;
        practiceOutcome = null;
        questionShownNanos = nanoTime.getAsLong();
        task = generateTask();
    }

    private void startArea(long now) {
        areaStartedNanos = now;
        questionShownNanos = now;
        task = generateTask();
    }

    private Task generateTask() {
        int difficulty = Math.min(3,
                correctInArea / CORRECT_ANSWERS_PER_DIFFICULTY + initialDifficulty);
        reachedDifficulty = Math.max(reachedDifficulty, difficulty);
        return switch (AREA_IDS.get(areaIndex)) {
            case "math" -> mathTask(difficulty);
            case "logic" -> logicTask(difficulty);
            case "spatial" -> spatialTask(difficulty);
            case "memory" -> memoryTask(difficulty);
            case "attention" -> attentionTask(difficulty);
            case "flexibility" -> flexibilityTask(difficulty);
            default -> throw new IllegalStateException("알 수 없는 분야입니다.");
        };
    }

    private Task mathTask(int difficulty) {
        int[][] ranges = {{3, 8}, {6, 11}, {12, 20}};
        int minimum = ranges[difficulty - 1][0];
        int targetCount = minimum + random.nextInt(ranges[difficulty - 1][1] - minimum + 1);
        // 같은 수끼리 더하는 보기를 제외하고, 서로 다른 양의 두 수로 목표를 만든다.
        int first = 1 + random.nextInt((targetCount - 1) / 2);
        int second = targetCount - first;
        List<Integer> distractors = mathDistractors(targetCount, first, second);
        List<Integer> counts = List.of(first, second, distractors.get(0), distractors.get(1));
        List<String> objects = shuffled(List.of("양", "기차", "로봇", "공룡"));
        List<String> colors = shuffled(List.of("분홍", "주황", "파랑", "초록"));
        List<MarkedChoice> marked = new ArrayList<>();
        for (int index = 0; index < counts.size(); index++) {
            marked.add(new MarkedChoice(group(colors.get(index), objects.get(index), counts.get(index)),
                    index < 2));
        }
        Collections.shuffle(marked, random);
        List<String> choices = marked.stream().map(MarkedChoice::value).toList();
        List<Integer> correct = new ArrayList<>();
        for (int index = 0; index < marked.size(); index++) {
            if (marked.get(index).correct()) {
                correct.add(index);
            }
        }
        String target = group(pick(COLORS), pick(List.of("블록", "별", "공", "사과")), targetCount);
        return task("math", difficulty, "위와 같은 수가 되도록 두 묶음을 골라요",
                choices, correct, "", target, List.of());
    }

    private List<Integer> mathDistractors(int target, int first, int second) {
        int gap = target >= 20 ? 6 : target >= 10 ? 3 : 1;
        List<Integer> candidates = new ArrayList<>();
        for (int count = 1; count <= target + gap + 1; count++) {
            if (count != first && count != second
                    && (count < target || count >= target + gap)) {
                candidates.add(count);
            }
        }

        // 작은 오답도 포함하되, 오답끼리 또 다른 정답 조합을 만들지 않게 한다.
        var pairsByAnswerRanks = new LinkedHashMap<List<Integer>, List<List<Integer>>>();
        for (int left = 0; left < candidates.size(); left++) {
            for (int right = left + 1; right < candidates.size(); right++) {
                int a = candidates.get(left);
                int b = candidates.get(right);
                if (a + b == target) continue;
                List<Integer> sorted = List.of(first, second, a, b).stream().sorted().toList();
                List<Integer> ranks = List.of(sorted.indexOf(first), sorted.indexOf(second));
                pairsByAnswerRanks.computeIfAbsent(ranks, ignored -> new ArrayList<>())
                        .add(List.of(a, b));
            }
        }
        // 가능한 정답 크기 순위를 먼저 고르게 뽑아 특정 순위가 정답 단서가 되지 않게 한다.
        // 목표 3은 서로 다른 양의 정수 1+2만 가능하므로 가장 작은 두 수가 될 수밖에 없다.
        return pick(pick(new ArrayList<>(pairsByAnswerRanks.values())));
    }

    private Task logicTask(int difficulty) {
        List<String> candidates = shuffled(List.of("곰", "토끼", "새", "로봇", "자동차", "기차"))
                .subList(0, 3);
        String heavy = candidates.get(0);
        String middle = candidates.get(1);
        String light = candidates.get(2);
        List<String> scenes = new ArrayList<>();
        scenes.add(randomComparison(heavy, middle));
        scenes.add(randomComparison(middle, light));
        if (difficulty >= 2) {
            scenes.add(randomComparison(
                    heavy + "," + heavy, middle + "," + middle));
        }
        if (difficulty == 3) {
            scenes.add(randomComparison(
                    heavy + "," + heavy + "," + heavy, middle + "," + middle));
        }
        Collections.shuffle(scenes, random);
        List<String> choices = shuffled(candidates);
        int correct = choices.indexOf(heavy);
        return task("logic", difficulty, "가장 무거운 물체를 골라요",
                choices, List.of(correct), "", "", scenes);
    }

    private String randomComparison(String heavierItems, String lighterItems) {
        return random.nextBoolean()
                ? heavierItems + ">" + lighterItems
                : lighterItems + "<" + heavierItems;
    }

    private Task spatialTask(int difficulty) {
        List<String> shapes = switch (difficulty) {
            case 1 -> List.of("정삼각형", "사각형");
            case 2 -> List.of("정삼각형", "사각형", "별", "반원");
            case 3 -> List.of("곰인형", "집", "자동차", "초승달");
            default -> throw new IllegalArgumentException("공간 난이도를 확인해 주세요.");
        };
        List<Integer> turns = difficulty == 1 ? List.of(90, 180) : List.of(90, 180, 270);
        String shape = pick(shapes);
        String color = pick(COLORS);
        int referenceRotation = random.nextInt(4) * 90;
        int turn = pick(turns);
        int answerRotation = (referenceRotation + turn) % 360;
        List<Integer> rotations = new ArrayList<>(List.of(0, 90, 180, 270));
        rotations.remove(Integer.valueOf(answerRotation));
        Collections.shuffle(rotations, random);
        List<MarkedChoice> marked = new ArrayList<>();
        marked.add(new MarkedChoice(shape(color, shape, answerRotation), true));
        marked.add(new MarkedChoice(shape(color, shape, rotations.get(0)), false));
        marked.add(new MarkedChoice(shape(color, shape, rotations.get(1)), false));
        Collections.shuffle(marked, random);
        List<String> choices = marked.stream().map(MarkedChoice::value).toList();
        int correct = 0;
        for (int index = 0; index < marked.size(); index++) {
            if (marked.get(index).correct()) {
                correct = index;
            }
        }
        return task("spatial", difficulty, "오른쪽으로 " + turn + "도 돌린 모양을 골라요",
                choices, List.of(correct), "", shape(color, shape, referenceRotation), List.of());
    }

    private Task memoryTask(int difficulty) {
        int length = switch (difficulty) {
            case 1 -> 3;
            case 2 -> 5;
            case 3 -> 7;
            default -> throw new IllegalArgumentException("기억 난이도를 확인해 주세요.");
        };
        List<Integer> digits = new ArrayList<>();
        for (int digit = 0; digit <= 9; digit++) {
            digits.add(digit);
        }
        Collections.shuffle(digits, random);
        String stimulus = digits.subList(0, length).stream().map(String::valueOf)
                .collect(java.util.stream.Collectors.joining(" → "));
        return task("memory", difficulty, "숫자를 같은 순서로 눌러요",
                List.of(), List.of(), stimulus, "", List.of());
    }

    private Task attentionTask(int difficulty) {
        int[][] ranges = {{3, 5}, {6, 8}, {9, 11}};
        int minimum = ranges[difficulty - 1][0];
        int count = minimum + random.nextInt(ranges[difficulty - 1][1] - minimum + 1);
        List<String> pool = new ArrayList<>();
        for (String color : COLORS) {
            for (String shape : List.of("원", "정삼각형", "사각형", "별", "마름모",
                    "오각형", "육각형", "반원", "초승달")) {
                pool.add(shape(color, shape, 0));
            }
        }
        Collections.shuffle(pool, random);
        List<String> scene = List.copyOf(pool.subList(0, count));
        String present = pick(scene);
        List<MarkedChoice> marked = new ArrayList<>();
        marked.add(new MarkedChoice(present, true));
        marked.add(new MarkedChoice(pool.get(count), false));
        marked.add(new MarkedChoice(pool.get(count + 1), false));
        Collections.shuffle(marked, random);
        List<String> choices = marked.stream().map(MarkedChoice::value).toList();
        int correct = 0;
        for (int index = 0; index < marked.size(); index++) {
            if (marked.get(index).correct()) {
                correct = index;
            }
        }
        return task("attention", difficulty, "위에 나온 도형을 골라요",
                choices, List.of(correct), "", "", scene);
    }

    private Task flexibilityTask(int difficulty) {
        boolean askColor = attemptedInArea % 2 == 0;
        return askColor ? flexibilityColorTask(difficulty) : flexibilityShapeTask(difficulty);
    }

    private Task flexibilityColorTask(int difficulty) {
        List<String> optionColors;
        if (difficulty == 3) {
            optionColors = shuffled(pick(List.of(
                    List.of("빨강", "주황", "노랑"),
                    List.of("초록", "청록", "민트"),
                    List.of("파랑", "남색", "하늘"))));
        } else {
            optionColors = shuffled(List.of("빨강", "파랑", "초록", "노랑", "보라")).subList(0, 3);
        }
        String sampleColor = pick(optionColors);
        String sampleShape = pick(BASIC_SHAPES);
        List<String> optionShapes = difficulty == 1
                ? List.of("원", "원", "원")
                : shuffled(BASIC_SHAPES).subList(0, 3);
        List<MarkedChoice> marked = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            String color = optionColors.get(index);
            marked.add(new MarkedChoice(shape(color, optionShapes.get(index), 0),
                    color.equals(sampleColor)));
        }
        Collections.shuffle(marked, random);
        return flexibilityTask(difficulty, "이 도형의 색깔은?", shape(sampleColor, sampleShape, 0), marked);
    }

    private Task flexibilityShapeTask(int difficulty) {
        List<ShapeKey> optionShapes;
        if (difficulty == 3) {
            int family = random.nextInt(3);
            optionShapes = switch (family) {
                case 0 -> List.of(new ShapeKey("사각형", 0), new ShapeKey("오각형", 0),
                        new ShapeKey("육각형", 0));
                case 1 -> List.of(new ShapeKey("정삼각형", 0), new ShapeKey("정삼각형", 90),
                        new ShapeKey("정삼각형", 180));
                case 2 -> List.of(new ShapeKey("원", 0), new ShapeKey("반원", 0),
                        new ShapeKey("초승달", 0));
                default -> throw new IllegalStateException();
            };
        } else {
            List<String> names = shuffled(List.of("원", "정삼각형", "사각형", "별"));
            optionShapes = names.subList(0, 3).stream().map(name -> new ShapeKey(name, 0)).toList();
        }
        ShapeKey sample = pick(optionShapes);
        List<String> optionColors = difficulty == 1
                ? List.of("보라", "보라", "보라")
                : shuffled(List.of("빨강", "초록", "파랑", "주황", "보라")).subList(0, 3);
        List<MarkedChoice> marked = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            ShapeKey value = optionShapes.get(index);
            marked.add(new MarkedChoice(shape(optionColors.get(index), value.shape(), value.rotation()),
                    value.equals(sample)));
        }
        Collections.shuffle(marked, random);
        String target = shape(pick(COLORS), sample.shape(), sample.rotation());
        return flexibilityTask(difficulty, "이 도형의 모양은?", target, marked);
    }

    private Task flexibilityTask(int difficulty, String prompt, String target,
            List<MarkedChoice> marked) {
        List<String> choices = marked.stream().map(MarkedChoice::value).toList();
        int correct = 0;
        for (int index = 0; index < marked.size(); index++) {
            if (marked.get(index).correct()) {
                correct = index;
            }
        }
        return task("flexibility", difficulty, prompt, choices, List.of(correct), "", target, List.of());
    }

    private Task task(String areaId, int difficulty, String prompt, List<String> choices,
            List<Integer> correctIndices, String stimulus, String target, List<String> sceneItems) {
        String id = areaId + "-" + (++questionSerial);
        return new Task(id, areaId, AREA_TITLES.get(AREA_IDS.indexOf(areaId)), difficulty, prompt,
                choices, correctIndices, stimulus, target, sceneItems);
    }

    private long remainingMillisAt(long now) {
        return practiceActive ? AREA_DURATION_MILLIS
                : Math.max(0, AREA_DURATION_MILLIS - areaElapsedMillis(now));
    }

    private long areaElapsedMillis(long now) {
        return elapsedMillis(areaStartedNanos, feedback == null ? now : feedbackEndsNanos);
    }

    private long questionElapsedMillis(long now) {
        return elapsedMillis(questionShownNanos, now);
    }

    private static long elapsedMillis(long startNanos, long nowNanos) {
        return Math.max(0, (nowNanos - startNanos) / 1_000_000L);
    }

    private static boolean isMemory(Task task) {
        return task.areaId().equals("memory");
    }

    private static int sequenceLength(String stimulus) {
        return stimulus.isEmpty() ? 0 : stimulus.split("\\s*→\\s*").length;
    }

    private static List<Integer> sequenceDigits(String stimulus) {
        return java.util.Arrays.stream(stimulus.split("\\s*→\\s*"))
                .map(Integer::valueOf).toList();
    }

    private static String group(String color, String object, int count) {
        return color + "|" + object + "|" + count;
    }

    private static String shape(String color, String shape, int rotation) {
        return color + "|" + shape + "|" + rotation;
    }

    private <T> T pick(List<T> values) {
        return values.get(random.nextInt(values.size()));
    }

    private <T> List<T> shuffled(List<T> values) {
        List<T> copy = new ArrayList<>(values);
        Collections.shuffle(copy, random);
        return copy;
    }
}
