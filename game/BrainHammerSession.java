package brainclassroom.game;

import java.util.Objects;
import java.util.Optional;
import java.util.function.LongSupplier;

/** 숫자 망치 한 회차의 시간, 점수, 단계별 누적 정답과 난이도 전환 정책. */
public final class BrainHammerSession {
    public static final long START_DURATION_MILLIS = 60_000L;
    public static final int CORRECT_ANSWERS_PER_LEVEL = 2;

    /** 정답 처리 뒤 화면에 표시할 정책 결과. */
    public record CorrectResult(int points, boolean promotesAfterPuzzle) {
    }

    private final LongSupplier nowMillis;
    private NumberPuzzle.Difficulty difficulty = NumberPuzzle.Difficulty.EASY;
    private boolean playing;
    private boolean expired;
    private boolean failedAttempt;
    private int score;
    private int correctAnswers;
    private int levelCorrectCount;
    private long deadlineMillis;

    public BrainHammerSession() {
        this(() -> System.nanoTime() / 1_000_000L);
    }

    BrainHammerSession(LongSupplier nowMillis) {
        this.nowMillis = Objects.requireNonNull(nowMillis);
    }

    public void start(NumberPuzzle.Difficulty initialDifficulty) {
        difficulty = Objects.requireNonNull(initialDifficulty);
        playing = true;
        expired = false;
        failedAttempt = false;
        score = 0;
        correctAnswers = 0;
        levelCorrectCount = 0;
        deadlineMillis = nowMillis.getAsLong() + START_DURATION_MILLIS;
    }

    /** 제한 시간이 방금 끝났으면 true를 반환한다. */
    public boolean updateExpiration() {
        if (playing && nowMillis.getAsLong() >= deadlineMillis) {
            playing = false;
            expired = true;
            return true;
        }
        return false;
    }

    /** 제한 시간 안에 처리했으면 결과를, 만료되었으면 빈 값을 반환한다. */
    public Optional<CorrectResult> recordCorrect() {
        if (!acceptAction()) {
            return Optional.empty();
        }
        levelCorrectCount++;
        int points = pointsFor(difficulty);
        score += points;
        correctAnswers++;
        return Optional.of(new CorrectResult(points,
                levelCorrectCount >= CORRECT_ANSWERS_PER_LEVEL
                        && difficulty != NumberPuzzle.Difficulty.HARD));
    }

    public boolean recordFailure() {
        if (!acceptAction()) {
            return false;
        }
        failedAttempt = true;
        return true;
    }

    /** 문제 전환 시 직전 결과에 따라 난이도를 바꾼다. */
    public boolean advancePuzzle() {
        if (!acceptAction()) {
            return false;
        }
        if (failedAttempt) {
            int previousLevel = difficulty.ordinal();
            difficulty = NumberPuzzle.Difficulty.values()[Math.max(0, previousLevel - 1)];
            if (difficulty.ordinal() != previousLevel) {
                levelCorrectCount = 0;
            }
        } else if (levelCorrectCount >= CORRECT_ANSWERS_PER_LEVEL
                && difficulty != NumberPuzzle.Difficulty.HARD) {
            difficulty = NumberPuzzle.Difficulty.values()[difficulty.ordinal() + 1];
            levelCorrectCount = 0;
        }
        failedAttempt = false;
        return true;
    }

    /** 같은 문제를 다시 풀되 현재 단계에서 이미 맞힌 문제 수는 유지한다. */
    public boolean resetAttempt() {
        if (!acceptAction()) {
            return false;
        }
        failedAttempt = false;
        return true;
    }

    public boolean isPlaying() {
        return playing;
    }

    public boolean isExpired() {
        return expired;
    }

    public NumberPuzzle.Difficulty difficulty() {
        return difficulty;
    }

    public int score() {
        return score;
    }

    public int correctAnswers() {
        return correctAnswers;
    }

    public int levelCorrectCount() {
        return levelCorrectCount;
    }

    public int requiredCorrectCount() {
        return CORRECT_ANSWERS_PER_LEVEL;
    }

    public long remainingMillis() {
        return Math.max(0L, deadlineMillis - nowMillis.getAsLong());
    }

    static int pointsFor(NumberPuzzle.Difficulty difficulty) {
        return (difficulty.ordinal() + 1) * 10;
    }

    long deadlineMillis() {
        return deadlineMillis;
    }

    private boolean acceptAction() {
        updateExpiration();
        return playing;
    }
}
