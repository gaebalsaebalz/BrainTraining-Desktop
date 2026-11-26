package brainclassroom.game;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Random;

public final class TreasurePuzzleTest {
    private TreasurePuzzleTest() {
    }

    public static void main(String[] args) {
        Random random = new Random(2027L);
        int generated = 0;
        EnumSet<TreasurePuzzle.Rule> hardRules = EnumSet.noneOf(TreasurePuzzle.Rule.class);
        for (int level = 1; level <= 3; level++) {
            int expectedCount = level == 1 ? 6 : level == 2 ? 9 : 12;
            int expectedSpeed = level == 1 ? 70 : level == 2 ? 95 : 125;
            for (int round = 0; round < 2_000; round++) {
                TreasurePuzzle puzzle = new TreasurePuzzle(level, random);
                check(puzzle.level() == level, "난이도 보관");
                check(level == 1 ? puzzle.rule() == TreasurePuzzle.Rule.COLOR
                                : level == 2 ? puzzle.rule() == TreasurePuzzle.Rule.SHAPE
                                : puzzle.rule() == TreasurePuzzle.Rule.COLOR
                                        || puzzle.rule() == TreasurePuzzle.Rule.SHAPE,
                        "난이도별 색 또는 모양 조건");
                check(puzzle.speedPixelsPerSecond() == expectedSpeed, "난이도별 이동 속도");
                check(puzzle.treasures().size() == expectedCount, "난이도별 보물 수");
                check(new HashSet<>(puzzle.treasures()).size() == expectedCount, "보물 조합 중복 없음");
                long matches = puzzle.treasures().stream().filter(puzzle::matches).count();
                check(matches == 1, "조건과 일치하는 보물 하나");
                check(puzzle.treasures().get(puzzle.correctIndex()).equals(puzzle.target())
                        && puzzle.isCorrect(puzzle.correctIndex()), "정답 보물 일치");
                check(puzzle.conditionText().endsWith("클릭해요"), "클릭 조건 안내");
                if (puzzle.rule() == TreasurePuzzle.Rule.COLOR) {
                    check(puzzle.treasures().stream().filter(value ->
                            value.color() == puzzle.target().color()).count() == 1,
                            "색 조건 정답 유일");
                    check(puzzle.treasures().stream().filter(value ->
                            value.shape() == puzzle.target().shape()).count() >= (level == 3 ? 5 : 2),
                            "같은 모양의 다른 색 방해물");
                } else {
                    check(puzzle.treasures().stream().filter(value ->
                            value.shape() == puzzle.target().shape()).count() == 1,
                            "모양 조건 정답 유일");
                    check(puzzle.treasures().stream().filter(value ->
                            value.color() == puzzle.target().color()).count() >= (level == 3 ? 5 : 3),
                            "같은 색의 다른 모양 방해물");
                }
                if (level == 3) {
                    hardRules.add(puzzle.rule());
                }
                generated++;
            }
        }
        check(hardRules.equals(EnumSet.allOf(TreasurePuzzle.Rule.class)),
                "어려움에서 색 조건과 모양 조건을 각각 무작위 제시");
        TreasurePuzzle sample = new TreasurePuzzle(1, new Random(1L));
        reject(() -> sample.isCorrect(-1), "음수 선택 거부");
        reject(() -> sample.isCorrect(sample.treasures().size()), "범위 밖 선택 거부");
        reject(() -> new TreasurePuzzle(0, new Random()), "난이도 하한 검증");
        reject(() -> new TreasurePuzzle(4, new Random()), "난이도 상한 검증");
        try {
            sample.treasures().clear();
            throw new AssertionError("보물 목록 불변");
        } catch (UnsupportedOperationException expected) {
            // expected
        }
        System.out.println("PASS: " + generated
                + " moving-shape puzzles, unique color/shape conditions, speed and distractors");
    }

    private static void reject(Runnable action, String message) {
        try {
            action.run();
            throw new AssertionError(message);
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
