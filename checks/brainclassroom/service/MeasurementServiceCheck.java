package brainclassroom.service;

import brainclassroom.model.ActivityType;
import brainclassroom.model.Difficulty;
import brainclassroom.model.MeasurementConfig;
import brainclassroom.model.MeasurementSubmission;
import brainclassroom.model.MeasurementView;
import brainclassroom.model.Question;
import brainclassroom.model.RotationAnswer;
import brainclassroom.model.RotationJudgement;
import brainclassroom.model.RotationProblem;
import brainclassroom.model.SessionStatus;
import brainclassroom.model.ShapeGrid;
import brainclassroom.model.User;
import brainclassroom.model.SessionStatus.Storage.AnswerOutcome;
import brainclassroom.model.SessionStatus.Storage.FileRepository;
import brainclassroom.model.SessionStatus.Storage.KnowledgeAnswer;
import brainclassroom.model.SessionStatus.Storage.KnowledgeResult;
import brainclassroom.model.SessionStatus.Storage.MeasurementAnswer;
import brainclassroom.model.SessionStatus.Storage.MeasurementResult;
import brainclassroom.model.SessionStatus.Storage.ReassessmentLink;
import brainclassroom.model.SessionStatus.Storage.TextFileRepository;
import brainclassroom.model.SessionStatus.Storage.TrainingProgress;
import brainclassroom.model.SessionStatus.Storage.TrainingResult;

import java.io.IOException;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongSupplier;

/**
 * 테스트용 회전 도형으로 공통 진행과 실제 파일 저장을 검증한다.
 */
public final class MeasurementServiceCheck {
    private static int checks;

    private static final class Ticker implements LongSupplier {
        private long nanos;
        @Override public long getAsLong() { return nanos; }
        void advanceMillis(long ms) { nanos += ms * 1_000_000L; }
    }

    private static final class FakeGame extends RotatingShapeGame {
        private final ShapeGrid shape = new ShapeGrid(new boolean[][] {
            {true, false}, {true, true}
        });
        private int created;
        private int judged;
        @Override public RotationProblem createProblem(Difficulty difficulty) {
            return new RotationProblem("fake-problem-" + (++created), difficulty,
                    shape, List.of(shape, shape), 2, Set.of());
        }
        @Override public RotationJudgement judge(RotationProblem problem, RotationAnswer answer) {
            judged++;
            if (!problem.getProblemId().equals(answer.getProblemId())
                    || answer.getSelectedOptionNumber() > problem.getOptionCount()) {
                throw new IllegalArgumentException("현재 문제/보기 번호 불일치");
            }
            return new RotationJudgement(answer.getSelectedOptionNumber() == 2, 2, false);
        }
    }

    private static final class FakeRepository implements FileRepository {
        int saves;
        boolean failFirst;
        List<MeasurementAnswer> storedAnswers;
        MeasurementResult storedResult;
        @Override public void saveMeasurementResult(MeasurementResult result, List<MeasurementAnswer> answers)
                throws IOException {
            if (failFirst) {
                failFirst = false;
                throw new IOException("의도적으로 발생시킨 저장 실패");
            }
            int correct = 0;
            int incorrect = 0;
            int unanswered = 0;
            for (MeasurementAnswer item : answers) {
                switch (item.getOutcome()) {
                    case CORRECT -> correct++;
                    case INCORRECT -> incorrect++;
                    case UNANSWERED -> unanswered++;
                }
            }
            if (correct != result.getCorrectCount() || incorrect != result.getIncorrectCount()
                    || unanswered != result.getUnansweredCount()) {
                throw new IOException("문항별 결과와 집계가 일치하지 않습니다.");
            }
            saves++;
            storedResult = result;
            storedAnswers = List.copyOf(answers);
        }
        @Override public List<User> loadUsers() { return List.of(); }
        @Override public List<brainclassroom.model.StudentCard> loadStudentCards() { return List.of(); }
        @Override public void saveStudentCard(brainclassroom.model.StudentCard card) { }
        @Override public List<brainclassroom.model.StarterAssessmentRecord> loadStarterAssessments(String userId) { return List.of(); }
        @Override public void saveStarterAssessment(brainclassroom.model.StarterAssessmentRecord result) { }
        @Override public List<brainclassroom.model.AreaGameRecord> loadAreaGameRecords(String userId) { return List.of(); }
        @Override public void saveAreaGameRecord(brainclassroom.model.AreaGameRecord result) { }
        @Override public List<brainclassroom.model.LocalTrainingRecord> loadLocalTrainingRecords(String userId) { return List.of(); }
        @Override public void saveLocalTrainingRecord(brainclassroom.model.LocalTrainingRecord result) { }
        @Override public List<Question> loadQuestionBank(String userId) { return List.of(); }
        @Override public Optional<MeasurementConfig> loadMeasurementConfig(String gameId) {
            return Optional.empty();
        }
        @Override public void saveUser(User user) { }
        @Override public void saveKnowledgeResult(KnowledgeResult result, List<KnowledgeAnswer> answers) { }
        @Override public List<KnowledgeResult> loadKnowledgeResults(String userId) { return List.of(); }
        @Override public List<KnowledgeAnswer> loadKnowledgeAnswers(String sessionId) { return List.of(); }
        @Override public List<MeasurementResult> loadMeasurementResults(String userId) { return List.of(); }
        @Override public List<MeasurementAnswer> loadMeasurementAnswers(String sessionId) { return List.of(); }
        @Override public void saveTrainingResult(TrainingResult result) { }
        @Override public List<TrainingProgress> loadTrainingProgress(String userId) { return List.of(); }
        @Override public List<TrainingResult> loadTrainingResults(String userId, String gameId) { return List.of(); }
        @Override public void saveReassessmentLink(ReassessmentLink link) { }
        @Override public List<ReassessmentLink> loadReassessmentLinks(String initialSessionId) { return List.of(); }
    }

    private interface Action { void run() throws Exception; }
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        checks++;
    }
    private static void expect(Class<? extends Throwable> type, Action action, String message) {
        try {
            action.run();
            throw new AssertionError("예외가 발생하지 않았습니다: " + message);
        } catch (Throwable t) {
            if (t instanceof AssertionError || !type.isInstance(t)) {
                throw new AssertionError(message + " (실제 " + t + ")", t);
            }
            checks++;
        }
    }
    private static MeasurementService make(FakeGame game, FileRepository repository,
            Ticker ticker, MeasurementConfig config) {
        return new MeasurementService(game, repository,
                Clock.fixed(Instant.parse("2026-11-11T00:00:00Z"), ZoneOffset.UTC),
                ticker, config);
    }
    private static MeasurementConfig settings(Difficulty level, int count) {
        return new MeasurementConfig(level, 45_000L, 5_000L, 60_000L,
                120_000L, count, "draft-v1");
    }
    private static RotationAnswer answer(MeasurementView view, int option) {
        return new RotationAnswer(view.getCurrentProblem().getProblemId(), option);
    }

    private static void normalFlow() throws Exception {
        Ticker time = new Ticker();
        FakeGame game = new FakeGame();
        FakeRepository repository = new FakeRepository();
        MeasurementService svc = make(game, repository, time, settings(Difficulty.LEVEL_1, 3));

        expect(IllegalArgumentException.class,
                () -> svc.startMeasurement("u1", "track-building"), "훈련 ID는 측정에 사용 불가");
        expect(IllegalArgumentException.class,
                () -> svc.startMeasurement("u1", "unknown-game"), "없는 게임 ID 거부");

        MeasurementView first = svc.startMeasurement("u1", "rotating-shape");
        check(first.getStatus() == SessionStatus.IN_PROGRESS, "시작 상태");
        check(first.getRemainingMillis() == 45_000L, "초기 45초");
        check(first.getCurrentProblem() != null, "첫 화면 문제 존재");
        check(first.getCurrentProblem().getProblemId().equals("fake-problem-1"), "문제 ID");
        check(svc.getMeasurementView(first.getSessionId()).getCurrentProblem()
                .getProblemId().equals(first.getCurrentProblem().getProblemId()), "조회로 문제 변경 금지");

        time.advanceMillis(10_000);
        MeasurementSubmission s1 = svc.submitMeasurementInput(first.getSessionId(), answer(first, 2));
        check(s1.getJudgement().isCorrect(), "정답 판정");
        check(s1.getView().getRemainingMillis() == 40_000L, "10초 경과 후 정답 +5초");
        check(s1.getView().getCorrectStreak() == 1, "연속 정답 1회");
        check(s1.getView().getCurrentDifficulty() == Difficulty.LEVEL_1, "난이도 아직 유지");
        check(s1.getView().getCompletedQuestions() == 1, "1문항 진행");

        expect(IllegalStateException.class, () -> svc.submitMeasurementInput(first.getSessionId(),
                answer(first, 2)), "이전 문제 중복 제출 방지");
        check(svc.getMeasurementView(first.getSessionId()).getCompletedQuestions() == 1,
                "중복 제출이 진행도를 변경하지 않음");

        time.advanceMillis(1_000);
        MeasurementSubmission s2 = svc.submitMeasurementInput(first.getSessionId(), answer(s1.getView(), 2));
        check(s2.getView().getRemainingMillis() == 44_000L, "두 번째 정답 보너스");
        check(s2.getView().getCurrentDifficulty() == Difficulty.LEVEL_2, "2연속 정답 상승");
        check(s2.getView().getHighestDifficulty() == Difficulty.LEVEL_2, "최고 난이도");

        time.advanceMillis(1_000);
        MeasurementSubmission last = svc.submitMeasurementInput(first.getSessionId(), answer(s2.getView(), 1));
        check(last.getView().getStatus() == SessionStatus.COMPLETED, "최대 문항 종료");
        check(last.getView().getRemainingMillis() == 0L, "문항 한도 완료 시 남은 시간 0");
        check("QUESTION_LIMIT".equals(last.getView().getEndReason()), "문항 종료 원인");
        check(last.getView().getCurrentProblem() == null, "완료 후 현재 문제 없음");
        check(last.getView().getCompletedQuestions() == 3, "총 3문항");
        check(game.judged == 3, "실제 판정 3회만 호출됨");

        MeasurementResult result = svc.finishMeasurement(first.getSessionId());
        check(result.getCorrectCount() == 2 && result.getIncorrectCount() == 1, "최종 집계");
        check(result.getUnansweredCount() == 0, "문항 수 종료 시 미응답 없음");
        check(repository.storedAnswers.size() == 3, "문항 기록 저장");
        check(repository.storedAnswers.get(0).getSessionId().equals(result.getSessionId()),
                "문항 기록의 회차 ID 일치");
        check(result == svc.finishMeasurement(first.getSessionId()), "완료 재요청 같은 결과");
        check(repository.saves == 1, "완료 재요청 중복 저장 방지");
        expect(IllegalStateException.class, () -> svc.submitMeasurementInput(first.getSessionId(),
                new RotationAnswer("fake-problem-3", 2)), "종료 후 제출 거부");
    }

    private static void timerAndCancel() throws Exception {
        Ticker time = new Ticker();
        FakeGame game = new FakeGame();
        FakeRepository repo = new FakeRepository();
        MeasurementService svc = make(game, repo, time, settings(Difficulty.LEVEL_1, 15));
        MeasurementView view = svc.startMeasurement("u", "rotating-shape");
        time.advanceMillis(45_000);
        MeasurementView expired = svc.handleMeasurementTimeout(view.getSessionId());
        check(expired.getStatus() == SessionStatus.COMPLETED, "45초 소진 종료");
        check(expired.getRemainingMillis() == 0L, "시간 소진 완료 시 남은 시간 0");
        check("TIME_EXPIRED".equals(expired.getEndReason()), "시간 소진 사유");
        check(expired.getCurrentProblem() == null, "만료 후 현재 문제 비움");
        check(expired.getElapsedMillis() == 45_000L, "시간 만료 경계 시점 유지");
        expect(IllegalStateException.class, () -> svc.submitMeasurementInput(view.getSessionId(),
                answer(view, 2)), "시간 만료 후 채점 차단");
        check(game.judged == 0, "판정 호출 전 시간 검사");
        check(expired.getCompletedQuestions() == 0, "미응답은 제출 완료 문항 수에 포함하지 않음");
        MeasurementResult expiredResult = svc.finishMeasurement(view.getSessionId());
        check(expiredResult.getUnansweredCount() == 1, "만료 시 현재 미응답 문항 집계");
        check(repo.storedAnswers.size() == 1, "미응답 1건을 실제 문항 목록에 저장");
        MeasurementAnswer unanswered = repo.storedAnswers.get(0);
        check(unanswered.getOutcome() == AnswerOutcome.UNANSWERED, "문항의 미응답 상태 저장");
        check(unanswered.getSubmittedInput() == null, "미응답 문항에는 제출 값 없음");
        check(unanswered.getProblemId().equals(view.getCurrentProblem().getProblemId()),
                "만료된 바로 그 문제의 ID 기록");
        check(unanswered.getSessionId().equals(expiredResult.getSessionId()),
                "미응답 문항의 회차 ID 일치");
        check(unanswered.getDifficultyAtPresentation() == Difficulty.LEVEL_1,
                "만료된 문항의 출제 난이도 기록");
        check(svc.finishMeasurement(view.getSessionId()) == expiredResult && repo.saves == 1,
                "시간 만료 저장 재호출 시 결과/문항이 중복되지 않음");

        Ticker otherTime = new Ticker();
        FakeRepository totalRepo = new FakeRepository();
        MeasurementService second = make(new FakeGame(), totalRepo, otherTime,
                new MeasurementConfig(Difficulty.LEVEL_1, 150_000, 5_000, 150_000, 120_000, 15, "draft-v1"));
        MeasurementView other = second.startMeasurement("u", "rotating-shape");
        check(other.getRemainingMillis() == 120_000L, "시작부터 전체 제한을 반영");
        otherTime.advanceMillis(119_999);
        MeasurementView beforeLimit = second.getMeasurementView(other.getSessionId());
        check(beforeLimit.getStatus() == SessionStatus.IN_PROGRESS
                && beforeLimit.getRemainingMillis() == 1L, "전체 제한 1ms 직전");
        otherTime.advanceMillis(1);
        check("TOTAL_TIME_LIMIT".equals(second.getMeasurementView(other.getSessionId()).getEndReason()),
                "총 시간 상한");
        check(second.getMeasurementView(other.getSessionId()).getRemainingMillis() == 0L,
                "전체 제한 완료 시 잔여 예산이 있어도 0");
        MeasurementResult totalResult = second.finishMeasurement(other.getSessionId());
        check(totalResult.getUnansweredCount() == 1 && totalRepo.storedAnswers.size() == 1,
                "전체 제한 만료도 미응답 문항과 집계를 같이 저장");
        check(totalRepo.storedAnswers.get(0).getOutcome() == AnswerOutcome.UNANSWERED,
                "총 시간 제한 만료 문항은 UNANSWERED");

        Ticker partialTime = new Ticker();
        FakeRepository partialRepo = new FakeRepository();
        MeasurementService partial = make(new FakeGame(), partialRepo, partialTime,
                settings(Difficulty.LEVEL_1, 15));
        MeasurementView partialStart = partial.startMeasurement("u", "rotating-shape");
        partialTime.advanceMillis(1_000L);
        MeasurementView secondQuestion = partial.submitMeasurementInput(partialStart.getSessionId(),
                answer(partialStart, 2)).getView();
        partialTime.advanceMillis(49_000L);
        MeasurementView partialExpired = partial.handleMeasurementTimeout(partialStart.getSessionId());
        check(partialExpired.getCompletedQuestions() == 1, "풀이한 문항 수는 미응답과 별개");
        MeasurementResult partialResult = partial.finishMeasurement(partialStart.getSessionId());
        check(partialResult.getCorrectCount() == 1 && partialResult.getUnansweredCount() == 1,
                "일부 제출 후 만료 집계");
        check(partialRepo.storedAnswers.size() == 2, "제출한 문항과 미응답 문항을 함께 저장");
        check(partialRepo.storedAnswers.get(1).getOutcome() == AnswerOutcome.UNANSWERED
                && partialRepo.storedAnswers.get(1).getProblemId().equals(
                    secondQuestion.getCurrentProblem().getProblemId()), "다음 문제 만료 기록");
        check(partialRepo.storedAnswers.get(1).getSubmittedInput() == null,
                "일부 제출 회차의 미응답에도 입력값 없음");

        Ticker thirdTime = new Ticker();
        MeasurementService third = make(new FakeGame(), new FakeRepository(), thirdTime,
                settings(Difficulty.LEVEL_1, 15));
        MeasurementView cancellable = third.startMeasurement("u", "rotating-shape");
        MeasurementView cancelled = third.cancelMeasurement(cancellable.getSessionId());
        check(cancelled.getStatus() == SessionStatus.CANCELLED
                && "CANCELLED".equals(cancelled.getEndReason()), "취소 상태");
        check(cancelled.getCurrentProblem() == null, "취소 후 문제 없음");
        check(cancelled.getRemainingMillis() == 0L, "취소 즉시 남은 시간 0");
        thirdTime.advanceMillis(1_000);
        check(third.getMeasurementView(cancellable.getSessionId()).getRemainingMillis() == 0L,
                "취소 후 재조회도 0");
        expect(IllegalStateException.class, () -> third.finishMeasurement(cancellable.getSessionId()),
                "취소 회차는 완료 저장 불가");
    }

    private static void difficultyAndRetry() throws Exception {
        Ticker time = new Ticker();
        FakeGame game = new FakeGame();
        FakeRepository repo = new FakeRepository();
        MeasurementService svc = make(game, repo, time, settings(Difficulty.LEVEL_1, 3));
        MeasurementView first = svc.startMeasurement("u", "rotating-shape");
        MeasurementView v1 = svc.submitMeasurementInput(first.getSessionId(), answer(first, 1)).getView();
        MeasurementView v2 = svc.submitMeasurementInput(first.getSessionId(), answer(v1, 1)).getView();
        check(v2.getCurrentDifficulty() == Difficulty.LEVEL_1, "하한에서 2연속 오답 난이도 1 유지");

        Ticker t2 = new Ticker();
        FakeRepository unreliable = new FakeRepository();
        unreliable.failFirst = true;
        MeasurementService s2 = make(new FakeGame(), unreliable, t2, settings(Difficulty.LEVEL_5, 1));
        MeasurementView start = s2.startMeasurement("u", "rotating-shape");
        s2.submitMeasurementInput(start.getSessionId(), answer(start, 2));
        expect(IOException.class, () -> s2.finishMeasurement(start.getSessionId()), "파일 저장 실패 전달");
        MeasurementResult retry = s2.finishMeasurement(start.getSessionId());
        check(retry.getHighestDifficulty() == Difficulty.LEVEL_5, "시작 난이도 5 상한 유지");
        check(unreliable.saves == 1, "실패 뒤 재시도 저장 성공 1회");
        check(retry == s2.finishMeasurement(start.getSessionId()), "성공 뒤 중복 저장 없이 동일 결과");
        check(unreliable.saves == 1, "성공 뒤 재시도 중복 저장 없음");
    }

    private static void bonusAndRounding() {
        Ticker time = new Ticker();
        MeasurementService svc = make(new FakeGame(), new FakeRepository(), time,
                new MeasurementConfig(Difficulty.LEVEL_1, 10_000, 10_000, 20_000,
                        15_000, 15, "draft-v1"));
        MeasurementView start = svc.startMeasurement("u", "rotating-shape");
        time.advanceMillis(1_000);
        MeasurementView afterBonus = svc.submitMeasurementInput(start.getSessionId(), answer(start, 2)).getView();
        check(afterBonus.getRemainingMillis() == 14_000L, "보너스가 전체 제한을 넘겨 표시되지 않음");
        time.nanos += 13_999_500_000L;
        MeasurementView fractional = svc.handleMeasurementTimeout(start.getSessionId());
        check(fractional.getStatus() == SessionStatus.IN_PROGRESS
                && fractional.getRemainingMillis() == 1L, "0.5ms 남으면 1ms로 올림");
        time.nanos += 500_000L;
        check(svc.handleMeasurementTimeout(start.getSessionId()).getRemainingMillis() == 0L,
                "정확한 전체 제한 경계에서 0");
        time.advanceMillis(20_000);
        MeasurementView later = svc.getMeasurementView(start.getSessionId());
        check(later.getRemainingMillis() == 0L && later.getElapsedMillis() == 15_000L,
                "완료 뒤 늦은 조회에서도 종료 시간 보존");

        Ticker budgetTime = new Ticker();
        MeasurementService budget = make(new FakeGame(), new FakeRepository(), budgetTime,
                settings(Difficulty.LEVEL_1, 15));
        MeasurementView budgetStart = budget.startMeasurement("u", "rotating-shape");
        budgetTime.nanos += 44_999_500_000L;
        check(budget.getMeasurementView(budgetStart.getSessionId()).getRemainingMillis() == 1L,
                "잔여 예산도 0.5ms를 1ms로 올림");
    }

    private static void fileStorage() throws Exception {
        var directory = Files.createTempDirectory("brainclassroom-measurement-");
        try {
            var repository = new TextFileRepository(directory);
            var users = new UserService(directory);
            User user = users.prepareRegistration("저장 검증", 3);
            var blockedUserFile = Files.createDirectory(directory.resolve("users.txt"));
            expect(IOException.class, () -> users.saveRegistration(user), "사용자 저장 실패 전달");
            Files.delete(blockedUserFile);
            users.saveRegistration(user);
            users.saveRegistration(user);

            Ticker time = new Ticker();
            MeasurementService service = new MeasurementService(new RotatingShapeGame(), repository,
                    Clock.systemUTC(), time, settings(Difficulty.LEVEL_1, 1));
            MeasurementView normal = service.startMeasurement(user.getUserId(), "rotating-shape");
            service.submitMeasurementInput(normal.getSessionId(), answer(normal, 2));
            service.finishMeasurement(normal.getSessionId());

            MeasurementView timeout = service.startMeasurement(user.getUserId(), "rotating-shape");
            time.advanceMillis(45_000);
            service.finishMeasurement(timeout.getSessionId());

            var reopened = new TextFileRepository(directory);
            check(reopened.loadUsers().stream().map(User::getUserId).toList().equals(List.of(user.getUserId())),
                    "등록 재시도 후 같은 ID 한 건만 조회");
            List<MeasurementResult> results = reopened.loadMeasurementResults(user.getUserId());
            check(results.size() == 2, "정상·만료 결과가 재조회되고 중복 없음");
            check(results.stream().anyMatch(r -> r.getSessionId().equals(normal.getSessionId())
                    && r.getCorrectCount() + r.getIncorrectCount() == 1
                    && "QUESTION_LIMIT".equals(r.getEndReason())), "정상 완료 집계");
            check(results.stream().anyMatch(r -> r.getSessionId().equals(timeout.getSessionId())
                    && r.getUnansweredCount() == 1 && "TIME_EXPIRED".equals(r.getEndReason())), "시간 만료 집계");
            check(reopened.loadMeasurementAnswers(normal.getSessionId()).size() == 1, "정상 완료 문항 기록");
            List<MeasurementAnswer> answers = reopened.loadMeasurementAnswers(timeout.getSessionId());
            check(answers.size() == 1 && answers.getFirst().getOutcome() == AnswerOutcome.UNANSWERED
                    && answers.getFirst().getSubmittedInput() == null, "만료 문항과 입력 없음 재조회");
        } finally {
            try (var files = Files.list(directory)) {
                for (var file : files.toList()) {
                    Files.delete(file);
                }
            }
            Files.delete(directory);
        }
    }

    public static void main(String[] args) throws Exception {
        normalFlow();
        timerAndCancel();
        difficultyAndRetry();
        bonusAndRounding();
        fileStorage();
        System.out.println("MeasurementServiceCheck OK: " + checks + " checks");
    }
}
