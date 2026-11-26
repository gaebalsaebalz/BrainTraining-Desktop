package checks;

import brainclassroom.model.*;
import brainclassroom.service.PracticeService;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** JDK 21, 테스트 프레임워크 없이 실행: java -cp <컴파일경로> checks.PracticeContractCheck */
public final class PracticeContractCheck {
    private static int passed;

    private static final class MovingClock extends Clock {
        private Instant now = Instant.parse("2026-11-10T00:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advanceSeconds(long seconds) { now = now.plusSeconds(seconds); }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        passed++;
    }

    private static void fails(Class<? extends Throwable> expected, Runnable action, String message) {
        try {
            action.run();
        } catch (Throwable actual) {
            if (!expected.isInstance(actual)) {
                throw new AssertionError(message + ": " + actual, actual);
            }
            passed++;
            return;
        }
        throw new AssertionError(message + ": 예외가 발생하지 않음");
    }

    private static Question question(String id, QuestionType type, String answer, List<String> options) {
        return new Question(id, "언어", 2, "문제 " + id, type, options, answer, "해설");
    }

    public static void main(String[] args) {
        MovingClock clock = new MovingClock();
        PracticeService service = new PracticeService(clock, new Random(7));
        Question choice = question("q1", QuestionType.CHOICE, "2", Arrays.asList("오답", "정답", "오답"));
        Question shortAnswer = question("q2", QuestionType.SHORT_ANSWER, "Blue Whale", Collections.<String>emptyList());
        Question sequence = question("q3", QuestionType.SEQUENCE, "38164", Collections.<String>emptyList());
        List<Question> bank = Arrays.asList(choice, shortAnswer, sequence);

        check(choice.isValidAnswer("2"), "객관식 정상 입력");
        check(!choice.isValidAnswer("0"), "객관식 0 거절");
        check(!choice.isValidAnswer("4"), "객관식 범위 초과 거절");
        check(shortAnswer.isCorrect("  blue   whale "), "단답형 정규화");
        check(!shortAnswer.isValidAnswer(" "), "단답형 빈 문자열 거절");
        check(sequence.isValidAnswer("3,8,1,6,4"), "순서형 정상 입력");
        check(sequence.isCorrect("3,8,1,6,4"), "순서형 정상 채점");
        check(sequence.isValidAnswer("3,8,1,4,6"), "순서형 올바른 형식의 오답");
        check(!sequence.isValidAnswer("3,8,1,6"), "순서형 누락 거절");
        check(!sequence.isValidAnswer("3,8,1,6,6"), "순서형 중복 거절");
        check(!sequence.isValidAnswer("3,,8,1,6,4"), "순서형 잘못된 쉼표 거절");

        PracticeSession learning = service.startLearning("user-1", bank, "언어", 2, 3, 0);
        check(learning.getUserId().equals("user-1"), "회차 사용자 연결");
        check(service.getProgress(learning).getRemainingSeconds() == -1, "무제한 시간 표기");
        check(service.getCurrentQuestion(learning) != null, "진행 중 문제 조회");
        fails(IllegalStateException.class, () -> service.getResult(learning), "진행 중 결과 조회 거절");
        fails(IllegalArgumentException.class, () -> service.submitAnswer(learning, "wrong", "1"),
                "다른 문제 ID 거절");
        check(service.getProgress(learning).getAnsweredQuestions() == 0, "잘못된 제출은 진행되지 않음");

        while (service.getCurrentQuestion(learning) != null) {
            QuestionView view = service.getCurrentQuestion(learning);
            String answer = view.getId().equals("q1") ? "2" : view.getId().equals("q2") ? "blue whale" : "3,8,1,6,4";
            check(service.submitAnswer(learning, view.getId(), answer).isCorrect(), "정상 답안 채점");
        }
        check(service.getProgress(learning).getStatus() == SessionStatus.COMPLETED, "마지막 제출 완료");
        check(service.getCurrentQuestion(learning) == null, "완료 후 현재 문제 없음");
        PracticeSession.ResultSnapshot result = service.getResult(learning);
        check(result.getUserId().equals("user-1"), "결과 사용자 ID");
        check(result.getSessionId().equals(learning.getId()), "결과 회차 ID");
        check(result.getAnswerRecords().size() == 3, "결과에 답안 기록 포함");
        check(result.getCorrectCount() == 3, "정상 점수");

        PracticeSession test = service.startTest("user-2", Collections.singletonList(choice), 1, 60);
        check(service.submitAnswer(test, "q1", "1") == null, "TEST 즉시 피드백 없음");
        check(service.getResult(test).getCorrectCount() == 0, "형식 정상 오답 기록");

        PracticeSession early = service.startTest("user-1", bank, 3, 60);
        service.finishEarly(early);
        check(service.getResult(early).getUnansweredCount() == 3, "조기 종료 미응답");
        check(service.getCurrentQuestion(early) == null, "조기 종료 현재 문제 없음");

        PracticeSession cancelled = service.startTest("user-1", bank, 3, 60);
        service.cancel(cancelled);
        check(service.getProgress(cancelled).getStatus() == SessionStatus.CANCELLED, "취소 상태");
        check(service.getCurrentQuestion(cancelled) == null, "취소 후 문제 없음");
        fails(IllegalStateException.class, () -> service.getResult(cancelled), "취소 결과 조회 거절");
        fails(IllegalStateException.class, () -> service.submitAnswer(cancelled, "q1", "2"), "취소 후 답안 거절");

        PracticeSession timeout = service.startTest("user-1", bank, 3, 2);
        clock.advanceSeconds(3);
        check(timeout.getStatus() == SessionStatus.COMPLETED, "조회에서 만료 반영");
        check(service.getProgress(timeout).isTimedOut(), "시간초과 플래그");
        check(service.getProgress(timeout).getRemainingSeconds() == 0, "시간초과 남은 초");
        check(service.getCurrentQuestion(timeout) == null, "시간초과 후 문제 없음");
        check(service.getResult(timeout).isTimedOut(), "시간초과 결과 조회");
        fails(IllegalStateException.class, () -> service.submitAnswer(timeout, "q1", "2"), "만료 제출 거절");

        AnswerRecord oldWrong = new AnswerRecord("q1", "언어", 2, "1", false, clock.instant());
        AnswerRecord newCorrect = new AnswerRecord("q1", "언어", 2, "2", true, clock.instant().plusSeconds(1));
        AnswerRecord lastWrong = new AnswerRecord("q3", "언어", 2, "3,8,1,4,6", false, clock.instant().plusSeconds(2));
        PracticeService.PracticeDataProvider provider = new PracticeService.PracticeDataProvider() {
            @Override public List<Question> loadQuestionBank(String userId) {
                if (!"user-1".equals(userId)) throw new IllegalArgumentException("unknown user");
                return bank;
            }
            @Override public Collection<AnswerRecord> loadAnswerHistory(String userId) {
                return Arrays.asList(oldWrong, newCorrect, lastWrong);
            }
        };
        PracticeService connected = new PracticeService(clock, new Random(7), provider);
        PracticeSession review = connected.startReview("user-1", 1, 0);
        check("q3".equals(connected.getCurrentQuestion(review).getId()), "최신 오답만 복습");
        check(connected.startTest("user-1", 1, 0).getUserId().equals("user-1"), "GUI 시작 API");
        fails(UnsupportedOperationException.class, () -> service.startTest("user-1", 1, 0),
                "미연결 제공자 명시적 거절");
        fails(UnsupportedOperationException.class,
                () -> service.startMeasurement("user-1", CognitiveArea.values()[0], Difficulty.values()[0], 1, 0),
                "인지 측정 미구현 유지");

        System.out.println("PracticeContractCheck OK: " + passed + " checks");
    }
}
