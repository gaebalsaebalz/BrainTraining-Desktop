package brainclassroom.game;

import java.util.Objects;
import java.util.function.LongSupplier;

/** 새 훈련 게임들이 공유하는 60초·점수·단계별 누적 정답·3단계 진행 정책. */
final class TimedTrainingSession {
    static final long SESSION_DURATION_MILLIS = 60_000L;
    static final int REQUIRED_CORRECT_COUNT = 2;
    static final int MAX_LEVEL_INDEX = 2;

    record AnswerResult(boolean accepted, boolean correct, int points, boolean promoted) {
    }

    private final LongSupplier nowMillis;
    private boolean playing;
    private int correctCount;
    private int score;
    private int levelCorrectCount;
    private int levelIndex;
    private long deadlineMillis;

    TimedTrainingSession() {
        this(() -> System.nanoTime() / 1_000_000L);
    }

    TimedTrainingSession(LongSupplier nowMillis) {
        this.nowMillis = Objects.requireNonNull(nowMillis);
    }

    void start(int initialLevelIndex) {
        if (initialLevelIndex < 0 || initialLevelIndex > MAX_LEVEL_INDEX) {
            throw new IllegalArgumentException("지원하지 않는 난이도입니다: " + initialLevelIndex);
        }
        playing = true;
        correctCount = 0;
        score = 0;
        levelCorrectCount = 0;
        levelIndex = initialLevelIndex;
        deadlineMillis = nowMillis.getAsLong() + SESSION_DURATION_MILLIS;
    }

    boolean expireIfNeeded() {
        if (!playing || nowMillis.getAsLong() < deadlineMillis) {
            return false;
        }
        playing = false;
        return true;
    }

    AnswerResult recordAnswer(boolean correct) {
        if (!acceptsUpdate()) {
            return new AnswerResult(false, correct, 0, false);
        }
        if (!correct) {
            return new AnswerResult(true, false, 0, false);
        }
        int points = (levelIndex + 1) * 10;
        correctCount++;
        score += points;
        levelCorrectCount++;
        boolean promoted = levelCorrectCount >= REQUIRED_CORRECT_COUNT
                && levelIndex < MAX_LEVEL_INDEX;
        if (promoted) {
            levelIndex++;
            levelCorrectCount = 0;
        }
        return new AnswerResult(true, true, points, promoted);
    }

    long remainingSeconds() {
        long remainingMillis = Math.max(0, deadlineMillis - nowMillis.getAsLong());
        return (remainingMillis + 999L) / 1_000L;
    }

    boolean isPlaying() {
        return playing;
    }

    int correctCount() {
        return correctCount;
    }

    int score() {
        return score;
    }

    int levelCorrectCount() {
        return levelCorrectCount;
    }

    int levelIndex() {
        return levelIndex;
    }

    long durationSeconds() {
        return SESSION_DURATION_MILLIS / 1_000L;
    }

    int requiredCorrectCount() {
        return REQUIRED_CORRECT_COUNT;
    }

    private boolean acceptsUpdate() {
        expireIfNeeded();
        return playing;
    }
}
