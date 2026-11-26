package brainclassroom.game;

import java.util.concurrent.atomic.AtomicLong;

public final class RailGameSessionTest {
    private RailGameSessionTest() {
    }

    public static void main(String[] args) {
        AtomicLong currentTimeMillis = new AtomicLong(1_000L);
        RailGameSession session = new RailGameSession(currentTimeMillis::get);

        session.start(0);
        check(session.isPlaying(), "시작 상태");
        check(session.deadlineMillis() == 61_000L, "60초 종료 시각");
        check(session.remainingSeconds() == 60L, "시작 잔여 시간");

        check(session.recordAnswer(true), "첫 정답 처리");
        check(session.correctCount() == 1 && session.levelCorrectCount() == 1,
                "첫 단계 정답 집계");
        check(session.recordAnswer(false), "오답 처리");
        check(session.levelCorrectCount() == 1, "오답 뒤에도 단계 정답 유지");
        check(session.promoteIfReady() == RailGameSession.PromotionResult.UNCHANGED,
                "정답 두 개 전 난이도 유지");
        check(session.recordAnswer(true), "둘째 누적 정답 처리");
        check(session.promoteIfReady() == RailGameSession.PromotionResult.PROMOTED,
                "비연속 정답 두 개로 보통 승급");
        check(session.levelIndex() == 1 && session.levelCorrectCount() == 0,
                "승급 뒤 단계 정답 초기화");

        check(session.recordAnswer(true), "보통 첫 정답 처리");
        check(session.recordAnswer(false), "보통 오답 처리");
        check(session.levelCorrectCount() == 1, "보통 오답도 단계 정답 유지");
        check(session.recordAnswer(true), "보통 둘째 누적 정답 처리");
        check(session.promoteIfReady() == RailGameSession.PromotionResult.PROMOTED,
                "보통 정답 두 개로 어려움 승급");
        check(session.levelIndex() == 2 && session.levelCorrectCount() == 0,
                "어려움 승급 뒤 단계 정답 초기화");
        check(session.correctCount() == 4, "정답 총계 유지");

        currentTimeMillis.set(60_001L);
        check(session.remainingSeconds() == 1L && !session.expireIfNeeded(), "마지막 1초");
        currentTimeMillis.set(61_000L);
        check(session.expireIfNeeded() && !session.isPlaying(), "종료 시각 만료");
        check(!session.expireIfNeeded(), "만료 전환은 한 번만 보고");

        check(!session.recordAnswer(true), "종료 뒤 정답 처리 차단");

        session.start(2);
        check(session.recordAnswer(true), "최고 난이도 첫 정답");
        check(session.recordAnswer(true), "최고 난이도 둘째 정답");
        check(session.recordAnswer(true), "최고 난이도 셋째 정답");
        check(session.promoteIfReady() == RailGameSession.PromotionResult.UNCHANGED
                && session.levelIndex() == 2, "최고 난이도 유지");
        check(session.correctCount() == 3 && session.levelCorrectCount() == 3,
                "최고 난이도 정답 계속 집계");

        currentTimeMillis.set(100_000L);
        session.start(0);
        long exactDeadlineMillis = session.deadlineMillis();
        currentTimeMillis.set(exactDeadlineMillis);
        check(!session.recordAnswer(true), "종료 시각과 같은 순간의 정답 거부");
        check(!session.isPlaying() && session.correctCount() == 0, "경계 시각 만료 상태 보존");

        currentTimeMillis.set(200_000L);
        session.start(0);
        check(session.recordAnswer(true) && session.recordAnswer(true),
                "승급 경계 준비");
        currentTimeMillis.set(session.deadlineMillis());
        check(session.promoteIfReady() == RailGameSession.PromotionResult.EXPIRED,
                "종료 시각과 같은 순간의 승급 거부");
        check(session.levelIndex() == 0, "만료된 승급은 난이도를 바꾸지 않음");

        boolean invalidLevelRejected = false;
        try {
            session.start(3);
        } catch (IllegalArgumentException expected) {
            invalidLevelRejected = true;
        }
        check(invalidLevelRejected, "지원하지 않는 난이도 거부");
        System.out.println("PASS: rail session timing, scoring and cumulative difficulty progression");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
