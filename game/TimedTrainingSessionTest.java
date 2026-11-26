package brainclassroom.game;

import java.util.concurrent.atomic.AtomicLong;

public final class TimedTrainingSessionTest {
    private TimedTrainingSessionTest() {
    }

    public static void main(String[] args) {
        AtomicLong time = new AtomicLong(1_000L);
        TimedTrainingSession session = new TimedTrainingSession(time::get);
        session.start(0);
        check(session.isPlaying() && session.remainingSeconds() == 60
                && session.levelIndex() == 0 && session.score() == 0,
                "공유 훈련 세션 시작");

        TimedTrainingSession.AnswerResult first = session.recordAnswer(true);
        check(first.accepted() && first.correct() && first.points() == 10 && !first.promoted()
                && session.correctCount() == 1 && session.levelCorrectCount() == 1,
                "쉬움 첫 정답 점수와 단계 정답 기록");
        check(session.recordAnswer(false).accepted() && session.levelCorrectCount() == 1,
                "오답 뒤에도 단계 정답 누적 유지");
        TimedTrainingSession.AnswerResult promotion = session.recordAnswer(true);
        check(promotion.promoted() && session.levelIndex() == 1
                        && session.levelCorrectCount() == 0,
                "비연속 정답 2개 뒤 보통 승급");

        check(session.recordAnswer(false).accepted() && session.levelCorrectCount() == 0,
                "보통 오답은 승급 정답을 만들지 않음");
        session.recordAnswer(true);
        check(session.recordAnswer(false).accepted() && session.levelCorrectCount() == 1,
                "보통에서도 오답 뒤 단계 정답 유지");
        TimedTrainingSession.AnswerResult hard = session.recordAnswer(true);
        check(hard.points() == 20 && hard.promoted() && session.levelIndex() == 2,
                "보통 비연속 정답 2개 뒤 어려움 승급");
        TimedTrainingSession.AnswerResult hardAnswer = session.recordAnswer(true);
        check(hardAnswer.points() == 30 && !hardAnswer.promoted() && session.levelIndex() == 2
                        && session.levelCorrectCount() == 1,
                "어려움에서 남은 시간 동안 계속");
        check(session.recordAnswer(false).accepted() && session.levelCorrectCount() == 1,
                "어려움 오답 뒤에도 단계 정답 집계 유지");

        time.set(61_000L);
        check(session.expireIfNeeded() && !session.isPlaying() && session.remainingSeconds() == 0,
                "정확히 60초에 종료");
        check(!session.recordAnswer(true).accepted(), "종료 뒤 답안 미집계");

        boolean rejected = false;
        try {
            session.start(3);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        check(rejected, "지원하지 않는 난이도 거부");
        System.out.println("PASS: shared 60s training session scoring and two-correct promotion");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
