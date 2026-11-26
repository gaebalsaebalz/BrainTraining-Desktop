package brainclassroom.game;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class LiarPuzzleTest {
    private static final Set<String> ALLOWED_DIALOGUES = Set.of(
            "왼쪽 인형은 진실을 말해", "왼쪽 인형은 거짓을 말해",
            "오른쪽 인형은 진실을 말해", "오른쪽 인형은 거짓을 말해",
            "곰인형은 모두 진실을 말해", "곰인형은 모두 거짓을 말해",
            "로봇인형은 모두 진실을 말해", "로봇인형은 모두 거짓을 말해",
            "모든 인형이 진실을 말해", "모든 인형이 거짓을 말해");

    private LiarPuzzleTest() {
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        Random random = new Random(91_731L);
        Set<String> dialogues = new HashSet<>();
        int generated = 0;
        for (int level = 1; level <= 3; level++) {
            for (int round = 0; round < 2_000; round++) {
                LiarPuzzle puzzle = new LiarPuzzle(level, random);
                check(puzzle.level() == level, "난이도 보관");
                check(puzzle.dolls().size() == level + 1, "단계별 인형 수");
                check(new HashSet<>(puzzle.dolls().stream().map(
                        LiarPuzzle.Doll::type).toList()).size() == 2,
                        "모든 문제에 곰과 로봇 인형 포함");
                for (int index = 0; index < puzzle.dolls().size(); index++) {
                    LiarPuzzle.Doll doll = puzzle.dolls().get(index);
                    check(doll.dialogue().codePointCount(0, doll.dialogue().length()) <= 15,
                            "대사 15자 이하");
                    check(doll.dialogue().endsWith("말해"),
                            "모든 인형의 대사는 말해로 끝남");
                    check(ALLOWED_DIALOGUES.contains(doll.dialogue()),
                            "위치·종류·전체 상태 문장만 사용");
                    check(level != 3 || !doll.dialogue().startsWith("모든 인형"),
                            "어려움에서는 모든 인형이 참·거짓이라는 대사 제외");
                    check(!doll.dialogue().startsWith("왼쪽")
                                    || hasLeftNeighbor(index, puzzle.dolls().size()),
                            "왼쪽 인형이 있을 때만 왼쪽 증언");
                    check(!doll.dialogue().startsWith("오른쪽")
                                    || hasRightNeighbor(index, puzzle.dolls().size()),
                            "오른쪽 인형이 있을 때만 오른쪽 증언");
                    dialogues.add(doll.dialogue());
                }
                int consistent = 0;
                for (int index = 0; index < puzzle.dolls().size(); index++) {
                    if (isIndependentlyConsistent(puzzle.dolls(), index)) {
                        consistent++;
                        check(index == puzzle.correctIndex(), "유일 후보와 정답 일치");
                    }
                }
                check(consistent == 1, "모든 대사에 맞는 거짓말쟁이는 한 인형");
                check(puzzle.isCorrect(puzzle.correctIndex()), "정답 판정");
                generated++;
            }
        }
        check(dialogues.equals(ALLOWED_DIALOGUES), "허용한 간단한 대사 10종 사용");
        verifyHardFallbacks();
        LiarPuzzle sample = new LiarPuzzle(1, new Random(1L));
        reject(() -> sample.isCorrect(-1), "음수 선택 거부");
        reject(() -> sample.isCorrect(sample.dolls().size()), "범위 밖 선택 거부");
        reject(() -> sample.isConsistentCandidate(-1), "음수 후보 거부");
        reject(() -> new LiarPuzzle(0, new Random()), "난이도 하한 검증");
        reject(() -> new LiarPuzzle(4, new Random()), "난이도 상한 검증");
        try {
            sample.dolls().clear();
            throw new AssertionError("인형 목록 불변");
        } catch (UnsupportedOperationException expected) {
            // expected
        }
        System.out.println("PASS: " + generated
                + " bear/robot liar puzzles and 56 hard fallbacks, no universal hard claims, unique solutions");
    }

    /** 무작위 재시도가 소진된 경로도 모든 종류 배치·정답 위치에서 같은 규칙을 지킨다. */
    private static void verifyHardFallbacks() throws ReflectiveOperationException {
        var fallback = LiarPuzzle.class.getDeclaredMethod(
                "canonicalClaims", List.class, int.class, Random.class);
        fallback.setAccessible(true);
        // 두 종류가 모두 존재하는 4인형 배치 14개 × 거짓말쟁이 위치 4개.
        for (int mask = 1; mask < 15; mask++) {
            List<LiarPuzzle.DollType> types = new java.util.ArrayList<>();
            for (int index = 0; index < 4; index++) {
                types.add((mask & (1 << index)) == 0
                        ? LiarPuzzle.DollType.BEAR : LiarPuzzle.DollType.ROBOT);
            }
            for (int liarIndex = 0; liarIndex < 4; liarIndex++) {
                var claims = (List<?>) fallback.invoke(null, types, liarIndex, new Random(0));
                List<LiarPuzzle.Doll> dolls = new java.util.ArrayList<>();
                for (int index = 0; index < claims.size(); index++) {
                    Object claim = claims.get(index);
                    var dialogue = claim.getClass().getDeclaredMethod("dialogue");
                    dialogue.setAccessible(true);
                    String text = (String) dialogue.invoke(claim);
                    check(!text.startsWith("모든 인형"), "어려움 대체 문제에서도 전체 단정 제외");
                    check(ALLOWED_DIALOGUES.contains(text), "대체 문제도 허용한 짧은 대사 사용");
                    dolls.add(new LiarPuzzle.Doll(types.get(index), text));
                }
                check(dolls.size() == 4, "어려움 대체 문제는 인형 네 개");
                for (int candidate = 0; candidate < 4; candidate++) {
                    check(isIndependentlyConsistent(dolls, candidate) == (candidate == liarIndex),
                            "어려움 대체 문제의 정답은 지정한 한 인형뿐");
                }
            }
        }
    }

    /**
     * 퍼즐 구현의 Claim 판정기를 사용하지 않고 공개된 대사만 직접 해석한다.
     * candidateIndex 한 인형만 거짓말한다고 가정했을 때 모든 대사가 맞는지 확인한다.
     */
    private static boolean isIndependentlyConsistent(
            List<LiarPuzzle.Doll> dolls, int candidateIndex) {
        for (int speakerIndex = 0; speakerIndex < dolls.size(); speakerIndex++) {
            boolean statementIsTrue = interpretDialogue(
                    dolls, speakerIndex, candidateIndex);
            boolean speakerShouldTellTruth = speakerIndex != candidateIndex;
            if (statementIsTrue != speakerShouldTellTruth) {
                return false;
            }
        }
        return true;
    }

    private static boolean interpretDialogue(List<LiarPuzzle.Doll> dolls,
            int speakerIndex, int liarIndex) {
        String dialogue = dolls.get(speakerIndex).dialogue();
        return switch (dialogue) {
            case "왼쪽 인형은 진실을 말해" -> liarIndex != leftNeighborIndex(
                    speakerIndex, dolls.size());
            case "왼쪽 인형은 거짓을 말해" -> liarIndex == leftNeighborIndex(
                    speakerIndex, dolls.size());
            case "오른쪽 인형은 진실을 말해" -> liarIndex != rightNeighborIndex(
                    speakerIndex, dolls.size());
            case "오른쪽 인형은 거짓을 말해" -> liarIndex == rightNeighborIndex(
                    speakerIndex, dolls.size());
            case "곰인형은 모두 진실을 말해" -> allOfTypeAreTruthful(
                    dolls, LiarPuzzle.DollType.BEAR, liarIndex);
            case "곰인형은 모두 거짓을 말해" -> allOfTypeAreLiars(
                    dolls, LiarPuzzle.DollType.BEAR, liarIndex);
            case "로봇인형은 모두 진실을 말해" -> allOfTypeAreTruthful(
                    dolls, LiarPuzzle.DollType.ROBOT, liarIndex);
            case "로봇인형은 모두 거짓을 말해" -> allOfTypeAreLiars(
                    dolls, LiarPuzzle.DollType.ROBOT, liarIndex);
            case "모든 인형이 진실을 말해" -> false;
            case "모든 인형이 거짓을 말해" -> dolls.size() == 1;
            default -> throw new AssertionError("해석할 수 없는 대사: " + dialogue);
        };
    }

    private static boolean hasLeftNeighbor(int speakerIndex, int dollCount) {
        return leftNeighborIndex(speakerIndex, dollCount) >= 0;
    }

    private static boolean hasRightNeighbor(int speakerIndex, int dollCount) {
        return rightNeighborIndex(speakerIndex, dollCount) >= 0;
    }

    private static int leftNeighborIndex(int speakerIndex, int dollCount) {
        if (dollCount == 4) {
            return speakerIndex % 2 == 1 ? speakerIndex - 1 : -1;
        }
        return speakerIndex > 0 ? speakerIndex - 1 : -1;
    }

    private static int rightNeighborIndex(int speakerIndex, int dollCount) {
        if (dollCount == 4) {
            return speakerIndex % 2 == 0 ? speakerIndex + 1 : -1;
        }
        return speakerIndex + 1 < dollCount ? speakerIndex + 1 : -1;
    }

    private static boolean allOfTypeAreTruthful(List<LiarPuzzle.Doll> dolls,
            LiarPuzzle.DollType type, int liarIndex) {
        boolean found = false;
        for (int index = 0; index < dolls.size(); index++) {
            if (dolls.get(index).type() == type) {
                found = true;
                if (index == liarIndex) {
                    return false;
                }
            }
        }
        return found;
    }

    private static boolean allOfTypeAreLiars(List<LiarPuzzle.Doll> dolls,
            LiarPuzzle.DollType type, int liarIndex) {
        boolean found = false;
        for (int index = 0; index < dolls.size(); index++) {
            if (dolls.get(index).type() == type) {
                found = true;
                if (index != liarIndex) {
                    return false;
                }
            }
        }
        return found;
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
