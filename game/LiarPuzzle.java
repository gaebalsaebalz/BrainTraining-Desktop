package brainclassroom.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/** 곰·로봇 인형의 짧은 말을 비교해 유일한 거짓말쟁이를 찾는 순수 퍼즐 모델. */
public final class LiarPuzzle {
    public enum DollType {
        BEAR("곰인형"),
        ROBOT("로봇인형");

        private final String displayName;

        DollType(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }

        private DollType opposite() {
            return this == BEAR ? ROBOT : BEAR;
        }
    }

    public record Doll(DollType type, String dialogue) {
        public Doll {
            Objects.requireNonNull(type);
            if (dialogue == null || dialogue.isBlank()) {
                throw new IllegalArgumentException("인형의 대사가 필요합니다.");
            }
            if (dialogue.codePointCount(0, dialogue.length()) > 15) {
                throw new IllegalArgumentException("대사는 15자 이하여야 합니다: " + dialogue);
            }
        }
    }

    private enum ClaimKind {
        NEIGHBOR_LIAR,
        NEIGHBOR_TRUTHFUL,
        TYPE_ALL_LIARS,
        TYPE_ALL_TRUTHFUL,
        ALL_TRUTHFUL,
        ALL_LIARS
    }

    private record Claim(ClaimKind kind, int targetIndex,
            DollType targetType, String dialogue) {
        private boolean isTrueWhen(int liarIndex, List<DollType> dollTypes) {
            return switch (kind) {
                case NEIGHBOR_LIAR -> liarIndex == targetIndex;
                case NEIGHBOR_TRUTHFUL -> liarIndex != targetIndex;
                case TYPE_ALL_LIARS -> allOfTypeMatch(
                        dollTypes, targetType, index -> index == liarIndex);
                case TYPE_ALL_TRUTHFUL -> allOfTypeMatch(
                        dollTypes, targetType, index -> index != liarIndex);
                case ALL_TRUTHFUL, ALL_LIARS -> false;
            };
        }
    }

    @FunctionalInterface
    private interface IndexCondition {
        boolean test(int index);
    }

    private static final int MAX_GENERATION_ATTEMPTS = 600;

    private final int level;
    private final List<Doll> dolls;
    private final List<DollType> dollTypes;
    private final List<Claim> claims;
    private final int correctIndex;

    public LiarPuzzle(int level, Random random) {
        if (level < 1 || level > 3) {
            throw new IllegalArgumentException("거짓말쟁이 퍼즐 난이도는 1~3이어야 합니다.");
        }
        Objects.requireNonNull(random);
        this.level = level;
        int dollCount = level + 1;
        dollTypes = List.copyOf(createDollTypes(dollCount, random));
        correctIndex = random.nextInt(dollCount);
        claims = List.copyOf(createClaims(dollTypes, correctIndex, random));
        List<Doll> generated = new ArrayList<>();
        for (int index = 0; index < dollCount; index++) {
            generated.add(new Doll(dollTypes.get(index), claims.get(index).dialogue()));
        }
        dolls = List.copyOf(generated);
        if (!isConsistentCandidate(correctIndex) || consistentCandidateCount() != 1) {
            throw new IllegalStateException("해가 유일한 거짓말쟁이 문제를 만들 수 없습니다.");
        }
    }

    public int level() {
        return level;
    }

    public List<Doll> dolls() {
        return dolls;
    }

    public int correctIndex() {
        return correctIndex;
    }

    public boolean isCorrect(int dollIndex) {
        validateIndex(dollIndex);
        return dollIndex == correctIndex;
    }

    /** 해당 인형만 거짓말한다고 가정했을 때 모든 대사가 모순 없는지 검사한다. */
    public boolean isConsistentCandidate(int candidateIndex) {
        validateIndex(candidateIndex);
        return isConsistentCandidate(claims, dollTypes, candidateIndex);
    }

    private int consistentCandidateCount() {
        return consistentCandidateCount(claims, dollTypes);
    }

    private void validateIndex(int dollIndex) {
        if (dollIndex < 0 || dollIndex >= dolls.size()) {
            throw new IllegalArgumentException("인형 번호를 확인해 주세요.");
        }
    }

    private static List<DollType> createDollTypes(int dollCount, Random random) {
        List<DollType> types = new ArrayList<>();
        types.add(DollType.BEAR);
        types.add(DollType.ROBOT);
        while (types.size() < dollCount) {
            types.add(random.nextBoolean() ? DollType.BEAR : DollType.ROBOT);
        }
        Collections.shuffle(types, random);
        return types;
    }

    private static List<Claim> createClaims(List<DollType> types,
            int liarIndex, Random random) {
        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++) {
            List<Claim> generated = new ArrayList<>();
            Set<String> usedDialogues = new HashSet<>();
            for (int speakerIndex = 0; speakerIndex < types.size(); speakerIndex++) {
                boolean shouldTellTruth = speakerIndex != liarIndex;
                List<Claim> choices = allClaims(speakerIndex, types);
                Collections.shuffle(choices, random);
                Claim selected = firstMatching(
                        choices, types, liarIndex, shouldTellTruth, usedDialogues, true);
                if (selected == null) {
                    selected = firstMatching(
                            choices, types, liarIndex, shouldTellTruth, usedDialogues, false);
                }
                if (selected == null) {
                    generated.clear();
                    break;
                }
                generated.add(selected);
                usedDialogues.add(selected.dialogue());
            }
            if (generated.size() == types.size()
                    && consistentCandidateCount(generated, types) == 1
                    && isConsistentCandidate(generated, types, liarIndex)) {
                return generated;
            }
        }
        return canonicalClaims(types, liarIndex, random);
    }

    private static Claim firstMatching(List<Claim> choices, List<DollType> types,
            int liarIndex, boolean shouldTellTruth, Set<String> usedDialogues,
            boolean requireUnusedDialogue) {
        for (Claim choice : choices) {
            if (choice.isTrueWhen(liarIndex, types) == shouldTellTruth
                    && (!requireUnusedDialogue || !usedDialogues.contains(choice.dialogue()))) {
                return choice;
            }
        }
        return null;
    }

    private static List<Claim> canonicalClaims(List<DollType> types,
            int liarIndex, Random random) {
        DollType truthfulType = types.get(liarIndex).opposite();
        List<Claim> result = new ArrayList<>();
        for (int speakerIndex = 0; speakerIndex < types.size(); speakerIndex++) {
            if (speakerIndex == liarIndex && types.size() == 4) {
                // 어려움의 대체 문제도 전체 인형을 단정하지 않는다.
                // 자기 종류가 모두 참이라는 거짓말과 반대 종류의 참인 증언으로 해를 고정한다.
                result.add(typeClaim(types.get(liarIndex), true));
            } else if (speakerIndex == liarIndex) {
                boolean claimsEveryoneTruthful = random.nextBoolean();
                result.add(new Claim(claimsEveryoneTruthful
                        ? ClaimKind.ALL_TRUTHFUL : ClaimKind.ALL_LIARS,
                        -1, null, claimsEveryoneTruthful
                                ? "모든 인형이 진실을 말해"
                                : "모든 인형이 거짓을 말해"));
            } else {
                result.add(typeClaim(truthfulType, true));
            }
        }
        return result;
    }

    private static List<Claim> allClaims(int speakerIndex, List<DollType> types) {
        List<Claim> result = new ArrayList<>();
        int leftNeighbor = leftNeighborIndex(speakerIndex, types.size());
        if (leftNeighbor >= 0) {
            result.add(neighborClaim(leftNeighbor, "왼쪽", false));
            result.add(neighborClaim(leftNeighbor, "왼쪽", true));
        }
        int rightNeighbor = rightNeighborIndex(speakerIndex, types.size());
        if (rightNeighbor >= 0) {
            result.add(neighborClaim(rightNeighbor, "오른쪽", false));
            result.add(neighborClaim(rightNeighbor, "오른쪽", true));
        }
        for (DollType type : DollType.values()) {
            result.add(typeClaim(type, false));
            result.add(typeClaim(type, true));
        }
        if (types.size() < 4) {
            result.add(new Claim(ClaimKind.ALL_TRUTHFUL, -1, null,
                    "모든 인형이 진실을 말해"));
            result.add(new Claim(ClaimKind.ALL_LIARS, -1, null,
                    "모든 인형이 거짓을 말해"));
        }
        return result;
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

    private static Claim neighborClaim(int targetIndex, String direction, boolean truthful) {
        return new Claim(truthful ? ClaimKind.NEIGHBOR_TRUTHFUL : ClaimKind.NEIGHBOR_LIAR,
                targetIndex, null,
                direction + " 인형은 " + (truthful ? "진실을 말해" : "거짓을 말해"));
    }

    private static Claim typeClaim(DollType type, boolean truthful) {
        return new Claim(truthful ? ClaimKind.TYPE_ALL_TRUTHFUL : ClaimKind.TYPE_ALL_LIARS,
                -1, type, type.displayName() + "은 모두 "
                        + (truthful ? "진실을 말해" : "거짓을 말해"));
    }

    private static boolean allOfTypeMatch(List<DollType> types,
            DollType targetType, IndexCondition condition) {
        boolean found = false;
        for (int index = 0; index < types.size(); index++) {
            if (types.get(index) == targetType) {
                found = true;
                if (!condition.test(index)) {
                    return false;
                }
            }
        }
        return found;
    }

    private static int consistentCandidateCount(List<Claim> values,
            List<DollType> types) {
        int count = 0;
        for (int candidateIndex = 0; candidateIndex < values.size(); candidateIndex++) {
            if (isConsistentCandidate(values, types, candidateIndex)) {
                count++;
            }
        }
        return count;
    }

    private static boolean isConsistentCandidate(List<Claim> values,
            List<DollType> types, int candidateIndex) {
        for (int speakerIndex = 0; speakerIndex < values.size(); speakerIndex++) {
            if (values.get(speakerIndex).isTrueWhen(candidateIndex, types)
                    != (speakerIndex != candidateIndex)) {
                return false;
            }
        }
        return true;
    }
}
