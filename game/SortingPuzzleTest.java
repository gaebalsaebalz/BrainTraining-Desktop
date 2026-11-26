package brainclassroom.game;

import java.util.Random;
import java.util.Set;

public final class SortingPuzzleTest {
    private SortingPuzzleTest() {
    }

    public static void main(String[] args) {
        Random random = new Random(20261110L);
        int generated = 0;
        boolean sawBearTarget = false;
        boolean sawRobotTarget = false;
        for (int difficulty = 1; difficulty <= 3; difficulty++) {
            boolean sawColor = false;
            boolean sawShape = false;
            for (int sample = 0; sample < 2_000; sample++) {
                SortingPuzzle puzzle = new SortingPuzzle(difficulty, random);
                generated++;
                check(puzzle.difficulty() == difficulty, "난이도 보존");
                check(puzzle.options().size() == 2, "곰·로봇 그림 출구 두 개");
                check(Set.of("곰인형", "로봇인형").contains(puzzle.toy().shape())
                                && puzzle.options().stream().allMatch(option ->
                                        Set.of("곰인형", "로봇인형").contains(option.shape())),
                        "곰인형과 로봇인형만 생성");
                sawBearTarget |= puzzle.toy().shape().equals("곰인형");
                sawRobotTarget |= puzzle.toy().shape().equals("로봇인형");
                long answers = java.util.stream.IntStream.range(0, puzzle.options().size())
                        .filter(puzzle::isCorrect).count();
                check(answers == 1 && puzzle.isCorrect(puzzle.correctIndex()), "유일한 정답 출구");
                sawColor |= puzzle.rule() == SortingPuzzle.Rule.COLOR;
                sawShape |= puzzle.rule() == SortingPuzzle.Rule.SHAPE;
                if (difficulty == 1) {
                    check(puzzle.rule() == SortingPuzzle.Rule.COLOR, "쉬움은 색 규칙");
                    check(puzzle.options().stream().map(SortingPuzzle.Toy::shape).distinct().count() == 1
                                    && puzzle.options().stream().map(SortingPuzzle.Toy::color)
                                            .distinct().count() == 2,
                            "쉬움은 같은 인형·다른 색 출구");
                } else if (difficulty == 2) {
                    check(puzzle.rule() == SortingPuzzle.Rule.SHAPE, "보통은 모양 규칙");
                    check(puzzle.options().stream().map(SortingPuzzle.Toy::color).distinct().count() == 1
                                    && puzzle.options().stream().map(SortingPuzzle.Toy::shape)
                                            .distinct().count() == 2,
                            "보통은 같은 색·곰과 로봇 출구");
                } else {
                    SortingPuzzle.Toy correct = puzzle.options().get(puzzle.correctIndex());
                    SortingPuzzle.Toy wrong = puzzle.options().get(1 - puzzle.correctIndex());
                    if (puzzle.rule() == SortingPuzzle.Rule.COLOR) {
                        check(correct.color().equals(puzzle.toy().color())
                                        && !correct.shape().equals(puzzle.toy().shape())
                                        && !wrong.color().equals(puzzle.toy().color())
                                        && wrong.shape().equals(puzzle.toy().shape()),
                                "어려운 색 규칙은 모양이 같은 오답 출구 배치");
                    } else {
                        check(correct.shape().equals(puzzle.toy().shape())
                                        && !correct.color().equals(puzzle.toy().color())
                                        && !wrong.shape().equals(puzzle.toy().shape())
                                        && wrong.color().equals(puzzle.toy().color()),
                                "어려운 모양 규칙은 색이 같은 오답 출구 배치");
                    }
                }
                immutable(puzzle);
                reject(() -> puzzle.isCorrect(-1), "음수 상자 번호 거부");
            }
            if (difficulty == 3) {
                check(sawColor && sawShape, "어려움에서 색·모양 규칙 모두 생성");
            }
        }
        check(sawBearTarget && sawRobotTarget, "트레일러에 곰과 로봇 모두 생성");
        reject(() -> new SortingPuzzle(0, random), "0단계 거부");
        reject(() -> new SortingPuzzle(4, random), "4단계 거부");
        System.out.println("PASS: " + generated
                + " sorting puzzles, unique answers, rule switches and distractors");
    }

    private static void immutable(SortingPuzzle puzzle) {
        try {
            puzzle.options().clear();
            throw new AssertionError("인형 출구 목록 불변");
        } catch (UnsupportedOperationException expected) {
            // 기대한 경로
        }
    }

    private static void reject(Runnable action, String message) {
        try {
            action.run();
            throw new AssertionError(message);
        } catch (IllegalArgumentException expected) {
            // 기대한 경로
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
