package brainclassroom.service;

import brainclassroom.model.Difficulty;
import brainclassroom.model.GameType;
import brainclassroom.model.RotationAnswer;
import brainclassroom.model.RotationJudgement;
import brainclassroom.model.RotationProblem;
import brainclassroom.model.ShapeGrid;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * 회전 도형 판별(공간지각 측정) 게임의 규칙. 문제 출제와 입력 판정만 담당한다.
 * 회차, 제한 시간, 추가 시간, 난이도 자동 조절, 결과 저장은 공통 진행 서비스가 처리하며
 * 그 서비스가 이 클래스의 메서드를 호출한다. GUI는 이 클래스를 직접 호출하지 않는다.
 *
 * [2단계 구현] 기준 도형을 시계 방향으로 회전한 보기 하나가 정답이다. 오답은 칸 하나를 옮겨
 * 모양이 달라진 도형(모양 오답)과, 기준 도형을 좌우 반전한 뒤 회전한 도형(반전 오답)으로 만든다.
 * 난이도 구성은 기획안을 따른다: 1 단순한 2차원 도형, 2 90도·180도 회전, 3 여러 조각으로 구성된 도형,
 * 4 회전 및 반전 도형 구분(반전 오답 등장), 5 복잡한 형태. 5단계의 입체 형태는 ShapeGrid가 2차원만
 * 표현하므로 8칸 도형과 반전 오답 3개로 대신한다(팀 확인 필요).
 *
 * <pre>
 * 난이도   칸 수   최대 가로·세로   정답 회전        보기 수   반전 오답   모양 오답
 * LEVEL_1    4        3          90·180·270      3          0          2
 * LEVEL_2    5        3          90·180          4          0          3
 * LEVEL_3    6        4          90·180·270      4          0          3
 * LEVEL_4    7        4          90·180·270      4          1          2
 * LEVEL_5    8        4          90·180·270      4          3          0
 * </pre>
 *
 * 문제 ID는 {@code rot-v1-L{난이도 번호}-{seed 16진수 16자리}} 형식이다. 같은 생성 규칙 버전에서
 * 난이도와 seed가 같으면 항상 같은 문제가 만들어지므로, ID만 저장해도 나중에 같은 문제를 다시 만들 수 있다.
 */
public class RotatingShapeGame {
    /** 문제 생성·판정 규칙의 버전. 규칙이 바뀌면 올리고, 문제 ID의 버전 표기와 맞춘다. */
    public static final String RULE_VERSION = "rotating-shape-v1";

    private static final String ID_PREFIX = "rot-v1-L";
    private static final int MAX_ATTEMPTS = 10_000;
    private static final int MAX_DISTRACTOR_ATTEMPTS = 200;
    private static final SecureRandom SEED_SOURCE = new SecureRandom();

    /** 이 규칙이 담당하는 게임 종류. */
    public GameType getGameType() {
        return GameType.ROTATING_SHAPE;
    }

    /**
     * 주어진 난이도의 문제를 새 무작위 seed로 하나 만든다. 이 객체의 상태는 바꾸지 않는다.
     * 반환한 문제의 toView()를 화면에 전달하고, 문제 자체는 공통 진행 서비스가 판정할 때까지 보관한다.
     *
     * seed가 64비트 난수이므로 한 회차(최대 15문항) 안에서 같은 문제 ID가 나올 확률은 10^-17보다 작다.
     * 회차 안의 중복 출제를 최종적으로 막는 일은 회차 상태를 가진 공통 진행 서비스가 담당한다.
     *
     * @param difficulty 출제할 난이도
     * @return 정답을 포함한 문제
     * @throws IllegalArgumentException difficulty가 null인 경우
     */
    public RotationProblem createProblem(Difficulty difficulty) {
        if (difficulty == null) {
            throw new IllegalArgumentException("difficulty는 null일 수 없습니다.");
        }
        return createProblem(difficulty, SEED_SOURCE.nextLong());
    }

    /**
     * 주어진 난이도와 seed로 문제를 만든다. 같은 난이도와 seed에는 항상 같은 문제(ID, 도형, 보기 순서, 정답)를
     * 반환한다. 저장한 문제 ID에서 문제를 다시 만들거나, 검사에서 같은 문제를 재현할 때 사용한다.
     *
     * @param difficulty 출제할 난이도
     * @param seed 문제 생성에 사용할 난수 시작값
     * @return 정답을 포함한 문제
     * @throws IllegalArgumentException difficulty가 null인 경우
     */
    public RotationProblem createProblem(Difficulty difficulty, long seed) {
        if (difficulty == null) {
            throw new IllegalArgumentException("difficulty는 null일 수 없습니다.");
        }
        Level level = Level.of(difficulty);
        Random random = new Random(seed);
        String problemId = ID_PREFIX + level.number + "-" + String.format("%016x", seed);
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            RotationProblem problem = tryCreate(problemId, difficulty, level, random);
            if (problem != null) {
                return problem;
            }
        }
        // 조건을 만족하는 도형은 난이도마다 충분히 많으므로 정상적으로는 도달하지 않는다.
        throw new IllegalStateException("조건에 맞는 회전 도형 문제를 만들지 못했습니다.");
    }

    /**
     * 입력을 판정한다. 내부 상태를 바꾸지 않으며, 같은 입력에는 항상 같은 결과를 반환한다.
     * 오답은 예외가 아니라 판정 결과로 전달한다. 반전 오답을 고른 경우에는 mirrorError가 true이다.
     *
     * 이 메서드는 보너스 시간, 연속 정오답, 다음 난이도를 다루지 않는다. 그 값은 공통 진행 서비스가
     * 반환된 {@code isCorrect()}를 받아서 한 번만 적용한다. 같은 문제의 재제출을 거부하는 일도
     * 회차 상태를 가진 공통 진행 서비스가 처리하며, 이 메서드는 문제 ID가 맞는지만 확인한다.
     *
     * @param problem createProblem이 반환한 문제 (현재 화면에 표시된 문제)
     * @param answer 사용자가 고른 보기. problemId가 problem의 문제 ID와 같아야 한다.
     * @return 정답 여부, 정답 번호, 반전 도형 오류 여부
     * @throws IllegalArgumentException 값이 null이거나, 답안의 문제 ID가 문제와 다르거나
     *                                  (이미 지나간 문제에 대한 지연된 제출 포함), 고른 번호가 선택지 개수를 넘는 경우
     */
    public RotationJudgement judge(RotationProblem problem, RotationAnswer answer) {
        if (problem == null || answer == null) {
            throw new IllegalArgumentException("problem과 answer는 null일 수 없습니다.");
        }
        if (!answer.getProblemId().equals(problem.getProblemId())) {
            throw new IllegalArgumentException("답안의 문제 ID가 현재 문제와 다릅니다.");
        }
        int selected = answer.getSelectedOptionNumber();
        if (selected > problem.getOptionCount()) {
            throw new IllegalArgumentException("고른 번호가 선택지 개수를 넘었습니다.");
        }
        int correctNumber = problem.getCorrectOptionNumber();
        boolean correct = selected == correctNumber;
        boolean mirrorError = !correct && problem.getMirroredOptionNumbers().contains(selected);
        return new RotationJudgement(correct, correctNumber, mirrorError);
    }

    /** 조건을 만족하지 못하면 null을 반환하고, 호출한 쪽이 같은 난수 흐름으로 다시 시도한다. */
    private static RotationProblem tryCreate(String problemId, Difficulty difficulty, Level level,
            Random random) {
        Shape base = Shape.random(level.cells, level.maxSide, random);
        if (base == null) {
            return null;
        }
        List<Shape> baseOrbit = base.orbit();
        Shape mirrored = base.mirror();
        // 반전해도 회전으로 겹치는 대칭 도형은 반전 오답을 만들 수 없으므로, 반전 오답이 있는 단계에서는 제외한다.
        if (level.mirrorCount > 0 && baseOrbit.contains(mirrored)) {
            return null;
        }
        List<Shape> mirrorOrbit = mirrored.orbit();
        if (mirrorOrbit.size() < level.mirrorCount) {
            return null;
        }
        // 정답은 그 단계에서 허용한 각도로 돌린 모양 중, 기준 도형과 다르게 보이는 것이다.
        List<Shape> rotations = new ArrayList<>();
        for (int turns : level.quarterTurns) {
            Shape rotated = base.rotate(turns);
            if (!rotated.equals(base) && !rotations.contains(rotated)) {
                rotations.add(rotated);
            }
        }
        if (rotations.isEmpty()) {
            return null;
        }
        Shape correct = rotations.get(random.nextInt(rotations.size()));

        List<Shape> mirrorOptions = new ArrayList<>(mirrorOrbit);
        Collections.shuffle(mirrorOptions, random);
        mirrorOptions = mirrorOptions.subList(0, level.mirrorCount);

        int otherCount = level.optionCount - 1 - level.mirrorCount;
        List<Shape> otherOptions = new ArrayList<>();
        List<List<Shape>> usedOrbits = new ArrayList<>();
        usedOrbits.add(baseOrbit);
        usedOrbits.add(mirrorOrbit);
        for (int attempt = 0; otherOptions.size() < otherCount && attempt < MAX_DISTRACTOR_ATTEMPTS; attempt++) {
            Shape other = base.moveOneCell(level.maxSide, random);
            if (other == null || isInAny(other, usedOrbits)) {
                continue;
            }
            // 모양 오답이 자기 반전과 같은 묶음이면 반전 오답으로 오해할 수 있으므로 반전 묶음도 사용한 것으로 둔다.
            List<Shape> otherOrbit = other.orbit();
            usedOrbits.add(otherOrbit);
            usedOrbits.add(other.mirror().orbit());
            otherOptions.add(otherOrbit.get(random.nextInt(otherOrbit.size())));
        }
        if (otherOptions.size() < otherCount) {
            return null;
        }

        List<Option> options = new ArrayList<>();
        options.add(new Option(correct, Kind.CORRECT));
        for (Shape shape : mirrorOptions) {
            options.add(new Option(shape, Kind.MIRRORED));
        }
        for (Shape shape : otherOptions) {
            options.add(new Option(shape, Kind.OTHER));
        }
        Collections.shuffle(options, random);

        List<ShapeGrid> grids = new ArrayList<>();
        int correctNumber = 0;
        Set<Integer> mirroredNumbers = new TreeSet<>();
        for (int i = 0; i < options.size(); i++) {
            Option option = options.get(i);
            grids.add(option.shape.toGrid());
            if (option.kind == Kind.CORRECT) {
                correctNumber = i + 1;
            } else if (option.kind == Kind.MIRRORED) {
                mirroredNumbers.add(i + 1);
            }
        }
        return new RotationProblem(problemId, difficulty, base.toGrid(), grids, correctNumber, mirroredNumbers);
    }

    private static boolean isInAny(Shape shape, List<List<Shape>> orbits) {
        for (List<Shape> orbit : orbits) {
            if (orbit.contains(shape)) {
                return true;
            }
        }
        return false;
    }

    /** 난이도별 생성 조건. quarterTurns는 정답에 쓸 수 있는 시계 방향 90도 회전 횟수(1=90도, 2=180도, 3=270도). */
    private record Level(int number, int cells, int maxSide, int optionCount, int mirrorCount, int[] quarterTurns) {
        private static final int[] ALL_TURNS = {1, 2, 3};

        static Level of(Difficulty difficulty) {
            return switch (difficulty) {
                case LEVEL_1 -> new Level(1, 4, 3, 3, 0, ALL_TURNS);
                case LEVEL_2 -> new Level(2, 5, 3, 4, 0, new int[] {1, 2});
                case LEVEL_3 -> new Level(3, 6, 4, 4, 0, ALL_TURNS);
                case LEVEL_4 -> new Level(4, 7, 4, 4, 1, ALL_TURNS);
                case LEVEL_5 -> new Level(5, 8, 4, 4, 3, ALL_TURNS);
            };
        }
    }

    private enum Kind { CORRECT, MIRRORED, OTHER }

    private record Option(Shape shape, Kind kind) { }

    /**
     * 칸들이 변으로 이어진 도형. 항상 왼쪽 위 (0, 0)에 붙도록 정규화하므로
     * 같은 모양이면 같은 값이 되고, 화면에는 빈 가장자리 없이 표시된다.
     */
    private static final class Shape {
        private static final int[][] DIRECTIONS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

        private final int[][] cells;  // {row, col}, 행·열 순으로 정렬
        private final int rows;
        private final int cols;

        private Shape(List<int[]> rawCells) {
            int minRow = Integer.MAX_VALUE;
            int minCol = Integer.MAX_VALUE;
            int maxRow = Integer.MIN_VALUE;
            int maxCol = Integer.MIN_VALUE;
            for (int[] cell : rawCells) {
                minRow = Math.min(minRow, cell[0]);
                minCol = Math.min(minCol, cell[1]);
                maxRow = Math.max(maxRow, cell[0]);
                maxCol = Math.max(maxCol, cell[1]);
            }
            int[][] normalized = new int[rawCells.size()][];
            for (int i = 0; i < normalized.length; i++) {
                normalized[i] = new int[] {rawCells.get(i)[0] - minRow, rawCells.get(i)[1] - minCol};
            }
            Arrays.sort(normalized, (a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
            this.cells = normalized;
            this.rows = maxRow - minRow + 1;
            this.cols = maxCol - minCol + 1;
        }

        /** 한 칸에서 시작해 이웃 칸을 무작위로 붙여 n칸 도형을 만든다. 가로·세로가 maxSide를 넘지 않는다. */
        static Shape random(int n, int maxSide, Random random) {
            List<int[]> grown = new ArrayList<>();
            grown.add(new int[] {0, 0});
            for (int attempt = 0; grown.size() < n && attempt < n * 50; attempt++) {
                int[] from = grown.get(random.nextInt(grown.size()));
                int[] dir = DIRECTIONS[random.nextInt(DIRECTIONS.length)];
                int[] next = {from[0] + dir[0], from[1] + dir[1]};
                if (contains(grown, next)) {
                    continue;
                }
                grown.add(next);
                Shape candidate = new Shape(grown);
                if (candidate.rows > maxSide || candidate.cols > maxSide) {
                    grown.remove(grown.size() - 1);
                }
            }
            return grown.size() == n ? new Shape(grown) : null;
        }

        /** 칸 하나를 떼어 다른 자리에 붙인 도형. 남은 칸이 끊어지거나 크기를 넘으면 null을 반환한다. */
        Shape moveOneCell(int maxSide, Random random) {
            int removeIndex = random.nextInt(cells.length);
            List<int[]> remaining = new ArrayList<>();
            for (int i = 0; i < cells.length; i++) {
                if (i != removeIndex) {
                    remaining.add(cells[i]);
                }
            }
            if (!isConnected(remaining)) {
                return null;
            }
            List<int[]> candidates = new ArrayList<>();
            for (int[] cell : remaining) {
                for (int[] dir : DIRECTIONS) {
                    int[] next = {cell[0] + dir[0], cell[1] + dir[1]};
                    if (!contains(remaining, next) && !Arrays.equals(next, cells[removeIndex])
                            && !contains(candidates, next)) {
                        candidates.add(next);
                    }
                }
            }
            if (candidates.isEmpty()) {
                return null;
            }
            List<int[]> moved = new ArrayList<>(remaining);
            moved.add(candidates.get(random.nextInt(candidates.size())));
            Shape shape = new Shape(moved);
            return shape.rows > maxSide || shape.cols > maxSide ? null : shape;
        }

        /** 시계 방향 90도 회전: (r, c) → (c, rows - 1 - r). */
        Shape rotateClockwise() {
            List<int[]> rotated = new ArrayList<>();
            for (int[] cell : cells) {
                rotated.add(new int[] {cell[1], rows - 1 - cell[0]});
            }
            return new Shape(rotated);
        }

        /** 시계 방향으로 90도씩 turns번 회전한다. */
        Shape rotate(int turns) {
            Shape current = this;
            for (int i = 0; i < turns; i++) {
                current = current.rotateClockwise();
            }
            return current;
        }

        /** 좌우 반전: (r, c) → (r, cols - 1 - c). */
        Shape mirror() {
            List<int[]> mirrored = new ArrayList<>();
            for (int[] cell : cells) {
                mirrored.add(new int[] {cell[0], cols - 1 - cell[1]});
            }
            return new Shape(mirrored);
        }

        /** 0·90·180·270도 회전 결과에서 겹치는 모양을 뺀 목록. 첫 번째는 회전하지 않은 자신이다. */
        List<Shape> orbit() {
            List<Shape> orbit = new ArrayList<>();
            Shape current = this;
            for (int i = 0; i < 4; i++) {
                if (!orbit.contains(current)) {
                    orbit.add(current);
                }
                current = current.rotateClockwise();
            }
            return orbit;
        }

        ShapeGrid toGrid() {
            boolean[][] grid = new boolean[rows][cols];
            for (int[] cell : cells) {
                grid[cell[0]][cell[1]] = true;
            }
            return new ShapeGrid(grid);
        }

        private static boolean contains(List<int[]> cells, int[] target) {
            for (int[] cell : cells) {
                if (Arrays.equals(cell, target)) {
                    return true;
                }
            }
            return false;
        }

        private static boolean isConnected(List<int[]> cells) {
            List<int[]> visited = new ArrayList<>();
            List<int[]> queue = new ArrayList<>();
            queue.add(cells.get(0));
            visited.add(cells.get(0));
            for (int head = 0; head < queue.size(); head++) {
                int[] cell = queue.get(head);
                for (int[] dir : DIRECTIONS) {
                    int[] next = {cell[0] + dir[0], cell[1] + dir[1]};
                    if (contains(cells, next) && !contains(visited, next)) {
                        visited.add(next);
                        queue.add(next);
                    }
                }
            }
            return visited.size() == cells.size();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Shape shape && Arrays.deepEquals(cells, shape.cells);
        }

        @Override
        public int hashCode() {
            return Arrays.deepHashCode(cells);
        }
    }
}
