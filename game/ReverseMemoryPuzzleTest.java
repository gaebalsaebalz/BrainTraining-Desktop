package brainclassroom.game;

import brainclassroom.game.ReverseMemoryPuzzle.MemoryIcon;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

public final class ReverseMemoryPuzzleTest {
    private ReverseMemoryPuzzleTest() {
    }

    public static void main(String[] args) {
        Random random = new Random(2027L);
        int generated = 0;
        for (int difficulty = 1; difficulty <= 3; difficulty++) {
            int expectedLength = difficulty == 1 ? 3 : difficulty == 2 ? 4 : 6;
            int expectedUsedIconCount = difficulty + 1;
            int expectedChoiceCount = difficulty == 3 ? 6 : 4;
            for (int round = 0; round < 1_000; round++) {
                ReverseMemoryPuzzle puzzle = new ReverseMemoryPuzzle(difficulty, random);
                check(puzzle.sequence().size() == expectedLength, "난이도별 입력칸 길이");
                check(puzzle.sequence().stream().distinct().count() == expectedUsedIconCount,
                        "난이도별 문제 아이콘 종류 수");
                check(puzzle.sequence().stream().anyMatch(MemoryIcon::instrument)
                                && puzzle.sequence().stream().anyMatch(
                                        memoryIcon -> !memoryIcon.instrument()),
                        "모든 문제에 악기와 동물 아이콘 포함");
                check(!puzzle.sequence().equals(puzzle.answer()),
                        "원래 순서와 역순이 같은 문제 방지");
                check(puzzle.choices().size() == expectedChoiceCount
                                && new HashSet<>(puzzle.choices()).size()
                                        == expectedChoiceCount,
                        "난이도별 중복 없는 아이콘 선택지 수");
                check(puzzle.choices().containsAll(puzzle.sequence()),
                        "제시한 모든 종류를 선택지에 포함");
                check(puzzle.choices().stream()
                                .filter(memoryIcon -> !puzzle.sequence().contains(memoryIcon))
                                .count() == expectedChoiceCount - expectedUsedIconCount,
                        "남는 선택지는 무작위 방해 아이콘");
                List<MemoryIcon> reversed = new ArrayList<>(puzzle.sequence());
                Collections.reverse(reversed);
                check(puzzle.answer().equals(reversed) && puzzle.matches(reversed),
                        "제시 아이콘의 정확한 역순 정답");
                check(!puzzle.matches(puzzle.sequence()),
                        "제시 순서 그대로 입력하면 오답");
                List<MemoryIcon> wrong = new ArrayList<>(reversed);
                Collections.rotate(wrong, 1);
                check(!puzzle.matches(wrong) && !puzzle.matches(null), "오답과 null 거부");
                immutable(puzzle.sequence());
                immutable(puzzle.answer());
                immutable(puzzle.choices());
                generated++;
            }
        }
        boolean rejected = false;
        try {
            new ReverseMemoryPuzzle(4, random);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        check(rejected, "지원하지 않는 난이도 거부");
        System.out.println("PASS: " + generated
                + " reverse-memory icon puzzles, level choices and reversed answers");
    }

    private static void immutable(List<?> values) {
        try {
            values.clear();
            throw new AssertionError("아이콘 목록은 불변이어야 합니다.");
        } catch (UnsupportedOperationException expected) {
            // expected
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
