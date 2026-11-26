package brainclassroom.game;

import java.util.concurrent.atomic.AtomicLong;

/** 화면 없이 숫자 망치의 시간, 점수와 난이도 정책을 검증한다. */
public final class BrainHammerSessionTest {
    private BrainHammerSessionTest() {
    }

    public static void main(String[] args) {
        AtomicLong nowMillis = new AtomicLong(1_000L);
        BrainHammerSession session = new BrainHammerSession(nowMillis::get);
        session.start(NumberPuzzle.Difficulty.EASY);
        check(session.isPlaying(), "회차 시작");
        check(session.remainingMillis() == 60_000L, "시작 제한 시간");
        long fixedDeadlineMillis = session.deadlineMillis();

        int expectedScore = 0;
        BrainHammerSession.CorrectResult easyFirst = recordCorrect(session);
        expectedScore += easyFirst.points();
        check(!easyFirst.promotesAfterPuzzle() && session.levelCorrectCount() == 1,
                "쉬움 첫 정답 누적");
        check(session.advancePuzzle(), "첫 정답 뒤 문제 전환");
        check(session.resetAttempt() && session.levelCorrectCount() == 1,
                "같은 문제 다시 풀어도 단계 정답 유지");
        check(session.recordFailure() && session.levelCorrectCount() == 1,
                "오답은 단계 정답을 지우지 않음");
        check(session.advancePuzzle()
                && session.difficulty() == NumberPuzzle.Difficulty.EASY
                && session.levelCorrectCount() == 1,
                "쉬움 실패 뒤 난이도와 누적 정답 유지");

        BrainHammerSession.CorrectResult easySecond = recordCorrect(session);
        expectedScore += easySecond.points();
        check(easySecond.promotesAfterPuzzle(), "비연속 쉬움 정답 2개로 승급 예약");
        check(session.advancePuzzle()
                && session.difficulty() == NumberPuzzle.Difficulty.NORMAL
                && session.levelCorrectCount() == 0,
                "보통 승급 뒤 단계 정답 초기화");

        BrainHammerSession.CorrectResult normalBeforeFailure = recordCorrect(session);
        expectedScore += normalBeforeFailure.points();
        check(session.advancePuzzle() && session.levelCorrectCount() == 1,
                "보통 첫 정답 누적");
        check(session.recordFailure() && session.advancePuzzle()
                && session.difficulty() == NumberPuzzle.Difficulty.EASY
                && session.levelCorrectCount() == 0,
                "실제 강등 때 새 단계 정답 초기화");

        for (int count = 0; count < 2; count++) {
            BrainHammerSession.CorrectResult result = recordCorrect(session);
            expectedScore += result.points();
            check(session.advancePuzzle(), "쉬움 재승급 문제 전환 " + count);
        }
        check(session.difficulty() == NumberPuzzle.Difficulty.NORMAL
                && session.levelCorrectCount() == 0,
                "쉬움 정답 2개로 보통 재승급");
        for (int count = 0; count < 2; count++) {
            BrainHammerSession.CorrectResult result = recordCorrect(session);
            expectedScore += result.points();
            check(session.advancePuzzle(), "보통 승급 문제 전환 " + count);
        }
        check(session.difficulty() == NumberPuzzle.Difficulty.HARD
                && session.levelCorrectCount() == 0,
                "보통 정답 2개로 어려움 승급");

        BrainHammerSession.CorrectResult hard = recordCorrect(session);
        expectedScore += hard.points();
        check(!hard.promotesAfterPuzzle() && session.advancePuzzle()
                && session.difficulty() == NumberPuzzle.Difficulty.HARD
                && session.levelCorrectCount() == 1,
                "어려움에서는 추가 승급 없이 계속");
        check(session.score() == expectedScore && session.correctAnswers() == 8,
                "난이도별 점수와 전체 정답 합산");
        check(session.deadlineMillis() == fixedDeadlineMillis,
                "여러 정답 뒤에도 고정 마감 시각 유지");
        check(session.remainingMillis() == 60_000L, "정답 수와 관계없는 고정 제한시간");

        nowMillis.set(session.deadlineMillis() - 1L);
        check(!session.updateExpiration() && session.remainingMillis() == 1L, "마지막 밀리초 유지");
        nowMillis.incrementAndGet();
        int scoreAtDeadline = session.score();
        int answersAtDeadline = session.correctAnswers();
        check(session.recordCorrect().isEmpty(), "마감 시각의 정답 처리 거부");
        check(session.isExpired() && !session.isPlaying(), "제한 시간 종료");
        check(session.score() == scoreAtDeadline && session.correctAnswers() == answersAtDeadline,
                "거부된 정답의 점수·정답 수 보존");
        check(!session.recordFailure(), "만료 뒤 실패 처리 거부");
        check(!session.advancePuzzle(), "만료 뒤 문제 전환 거부");
        check(!session.resetAttempt(), "만료 뒤 문제 초기화 거부");
        check(!session.updateExpiration(), "종료 중복 처리 차단");
        System.out.println("PASS: BrainHammerSession fixed timing, score, progression, reset and timeout policies");
    }

    private static BrainHammerSession.CorrectResult recordCorrect(BrainHammerSession session) {
        NumberPuzzle.Difficulty difficulty = session.difficulty();
        BrainHammerSession.CorrectResult result = session.recordCorrect().orElseThrow();
        check(result.points() == BrainHammerSession.pointsFor(difficulty), "난이도별 점수");
        return result;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
