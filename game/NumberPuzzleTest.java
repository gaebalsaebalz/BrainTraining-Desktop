package brainclassroom.game;

import java.util.*;

/** 실행: javac -encoding UTF-8 -d out NumberPuzzle.java NumberPuzzleTest.java && java -cp out brainclassroom.game.NumberPuzzleTest */
public final class NumberPuzzleTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        Random random = new Random(42);
        int cases = 0;
        int[] expectedMinimums = {3, 5, 7};
        int[] expectedMaximums = {4, 7, 9};
        for (NumberPuzzle.Difficulty difficulty : NumberPuzzle.Difficulty.values()) {
            Set<Integer> observedCounts = new HashSet<>();
            for (int trial = 0; trial < 1000; trial++) {
                NumberPuzzle p = new NumberPuzzle(difficulty, random);
                Set<Integer> kinds = new HashSet<>();
                for (int i = 0; i < p.size(); i++) {
                    check(p.number(i) >= 1 && p.number(i) <= 9, "single digit");
                    kinds.add(p.number(i));
                }
                check(kinds.size() == difficulty.kinds, "kind count");
                int minimum = expectedMinimums[difficulty.ordinal()];
                int maximum = expectedMaximums[difficulty.ordinal()];
                check(p.size() >= minimum && p.size() <= maximum,
                        "difficulty block count range");
                observedCounts.add(p.size());
                int initial = p.sum();
                check(p.target() > 0 && p.target() < initial, "nontrivial target");
                int solution = -1;
                for (int mask = 1; mask < (1 << p.size()); mask++) {
                    int keptCount = Integer.bitCount(mask);
                    int maximumKeptCount = p.size() == 3 ? 2 : p.size() - 2;
                    if (keptCount < 2 || keptCount > maximumKeptCount) {
                        continue;
                    }
                    int sum = 0;
                    for (int i = 0; i < p.size(); i++) if ((mask & (1 << i)) != 0) sum += p.number(i);
                    if (sum == p.target()) { solution = mask; break; }
                }
                check(solution != -1,
                        "solution keeps at least two and normally removes at least two blocks");
                p.remove(0); p.remove(0);
                check(p.sum() == initial - p.number(0), "duplicate removal");
                p.undo(); check(p.sum() == initial, "undo");
                p.undo(); check(p.sum() == initial, "empty undo");
                for (int i = 0; i < p.size(); i++) if ((solution & (1 << i)) == 0) p.remove(i);
                check(p.solved(), "solution recognized");
                p.reset(); check(p.sum() == initial && !p.solved(), "reset");
                cases++;
            }
            int expectedRangeSize = expectedMaximums[difficulty.ordinal()]
                    - expectedMinimums[difficulty.ordinal()] + 1;
            check(observedCounts.size() == expectedRangeSize,
                    "all allowed block counts generated");
            check(observedCounts.contains(expectedMaximums[difficulty.ordinal()]),
                    "difficulty maximum block count generated");
        }
        System.out.println("PASS: " + cases + " generated puzzles, solutions, removal, undo and reset");
    }
}
