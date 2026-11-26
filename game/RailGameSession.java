package brainclassroom.game;

import java.util.Objects;
import java.util.function.LongSupplier;

/** 선로 연결 한 회차의 시간, 점수, 단계별 누적 정답과 난이도 정책. */
final class RailGameSession {
    enum PromotionResult {
        UNCHANGED,
        PROMOTED,
        EXPIRED
    }

    private static final long SESSION_DURATION_MILLIS = 60_000L;
    private static final int CORRECT_ANSWERS_PER_LEVEL = 2;
    private static final int MAX_LEVEL_INDEX = 2;

    private final LongSupplier currentTimeMillis;
    private boolean playing;
    private int correctCount;
    private int levelCorrectCount;
    private int levelIndex;
    private long deadlineMillis;

    RailGameSession() {
        this(() -> System.nanoTime() / 1_000_000L);
    }

    RailGameSession(LongSupplier currentTimeMillis) {
        this.currentTimeMillis = Objects.requireNonNull(currentTimeMillis);
    }

    void start(int initialLevelIndex) {
        if (initialLevelIndex < 0 || initialLevelIndex > MAX_LEVEL_INDEX) {
            throw new IllegalArgumentException("지원하지 않는 난이도입니다: " + initialLevelIndex);
        }
        playing = true;
        correctCount = 0;
        levelCorrectCount = 0;
        levelIndex = initialLevelIndex;
        deadlineMillis = currentTimeMillis.getAsLong() + SESSION_DURATION_MILLIS;
    }

    boolean expireIfNeeded() {
        if (!playing || currentTimeMillis.getAsLong() < deadlineMillis) {
            return false;
        }
        playing = false;
        return true;
    }

    boolean recordAnswer(boolean correct) {
        if (!acceptsUpdate()) {
            return false;
        }
        if (correct) {
            correctCount++;
            levelCorrectCount++;
        }
        return true;
    }

    PromotionResult promoteIfReady() {
        if (!acceptsUpdate()) {
            return PromotionResult.EXPIRED;
        }
        if (levelCorrectCount < CORRECT_ANSWERS_PER_LEVEL
                || levelIndex >= MAX_LEVEL_INDEX) {
            return PromotionResult.UNCHANGED;
        }
        levelIndex++;
        levelCorrectCount = 0;
        return PromotionResult.PROMOTED;
    }

    long remainingSeconds() {
        long remainingMillis = Math.max(0, deadlineMillis - currentTimeMillis.getAsLong());
        return (remainingMillis + 999L) / 1_000L;
    }

    boolean isPlaying() {
        return playing;
    }

    int correctCount() {
        return correctCount;
    }

    int levelCorrectCount() {
        return levelCorrectCount;
    }

    int levelIndex() {
        return levelIndex;
    }

    long deadlineMillis() {
        return deadlineMillis;
    }

    long durationSeconds() {
        return SESSION_DURATION_MILLIS / 1_000L;
    }

    int requiredCorrectCount() {
        return CORRECT_ANSWERS_PER_LEVEL;
    }

    private boolean acceptsUpdate() {
        expireIfNeeded();
        return playing;
    }
}
