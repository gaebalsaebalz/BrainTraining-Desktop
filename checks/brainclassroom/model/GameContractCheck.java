package brainclassroom.model;

import brainclassroom.service.RotatingShapeGame;
import brainclassroom.service.TrackBuildingGame;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 외부 테스트 라이브러리 없이 실행하는 게임 계약 검사.
 * 실행: java -cp <컴파일경로> brainclassroom.model.GameContractCheck
 */
public final class GameContractCheck {
    private static int passed;

    public static void main(String[] args) {
        checkGameType();
        checkRotationData();
        checkTrackData();
        checkGameRules();
        checkRotatingShapeGeneration();
        checkImmutableCollectionInputs();
        System.out.println("GameContractCheck OK: " + passed + " checks");
    }

    private static void checkGameType() {
        for (GameType type : GameType.values()) {
            require(type.getArea() == CognitiveArea.SPATIAL_PERCEPTION, "게임의 인지 영역이 다릅니다.");
            require(GameType.fromGameId(type.getGameId()).get() == type, "게임 ID로 종류를 찾지 못했습니다.");
        }
        require(GameType.ROTATING_SHAPE.getMode() == GameMode.MEASUREMENT, "측정 게임의 모드가 다릅니다.");
        require(GameType.TRACK_BUILDING.getMode() == GameMode.TRAINING, "훈련 게임의 모드가 다릅니다.");
        require(!GameType.ROTATING_SHAPE.getGameId().equals(GameType.TRACK_BUILDING.getGameId()),
                "게임 ID가 겹칩니다.");
        require(!GameType.fromGameId("unknown-game").isPresent(), "없는 게임 ID가 조회되었습니다.");
        require(!GameType.fromGameId(null).isPresent(), "null 게임 ID가 조회되었습니다.");
    }

    private static void checkRotationData() {
        // ㄴ 모양 도형
        boolean[][] cells = {
            {true, false},
            {true, false},
            {true, true}
        };
        ShapeGrid shape = new ShapeGrid(cells);
        require(shape.getRows() == 3 && shape.getCols() == 2
                && shape.isFilled(2, 1) && !shape.isFilled(0, 1), "ShapeGrid의 내용이 입력과 다릅니다.");
        cells[0][1] = true;
        require(!shape.isFilled(0, 1), "원본 배열을 바꾸면 도형도 바뀝니다.");
        expectInvalid(() -> shape.isFilled(3, 0));
        expectInvalid(() -> new ShapeGrid(null));
        expectInvalid(() -> new ShapeGrid(new boolean[0][0]));
        expectInvalid(() -> new ShapeGrid(new boolean[][] {{true, false}, {true}}));
        expectInvalid(() -> new ShapeGrid(new boolean[][] {{false, false}}));

        List<ShapeGrid> options = Arrays.asList(shape, shape, shape, shape);
        Set<Integer> mirrored = new HashSet<>(Arrays.asList(1, 4));
        RotationProblem problem = new RotationProblem("rotation-sample-1", Difficulty.LEVEL_4,
                shape, options, 2, mirrored);
        mirrored.clear();
        require(problem.getMirroredOptionNumbers().size() == 2, "원본 집합을 바꾸면 문제도 바뀝니다.");
        require(problem.getProblemId().equals("rotation-sample-1")
                && problem.getDifficulty() == Difficulty.LEVEL_4
                && problem.getOptionCount() == 4 && problem.getCorrectOptionNumber() == 2,
                "RotationProblem의 내용이 입력과 다릅니다.");
        expectUnsupported(() -> problem.getMirroredOptionNumbers().add(3));

        // 화면용 문제는 문제 ID·난이도·도형만 전달하고 정답 정보는 전달하지 않는다.
        RotationProblemView view = problem.toView();
        require(view.getProblemId().equals("rotation-sample-1") && view.getOptions().size() == 4
                && view.getBaseShape() == shape && view.getDifficulty() == Difficulty.LEVEL_4,
                "화면용 문제의 내용이 문제와 다릅니다.");
        expectUnsupported(() -> view.getOptions().add(shape));

        Set<Integer> none = Collections.emptySet();
        for (String invalid : new String[] {null, "", " "}) {
            expectInvalid(() -> new RotationProblem(invalid, Difficulty.LEVEL_1, shape, options, 1, none));
        }
        expectInvalid(() -> new RotationProblem("p", null, shape, options, 1, none));
        expectInvalid(() -> new RotationProblem("p", Difficulty.LEVEL_1, null, options, 1, none));
        expectInvalid(() -> new RotationProblem("p", Difficulty.LEVEL_1, shape, Arrays.asList(shape), 1, none));
        expectInvalid(() -> new RotationProblem("p", Difficulty.LEVEL_1, shape, Arrays.asList(shape, null), 1, none));
        expectInvalid(() -> new RotationProblem("p", Difficulty.LEVEL_1, shape, options, 0, none));
        expectInvalid(() -> new RotationProblem("p", Difficulty.LEVEL_1, shape, options, 5, none));
        expectInvalid(() -> new RotationProblem("p", Difficulty.LEVEL_1, shape, options, 1, null));
        expectInvalid(() -> new RotationProblem("p", Difficulty.LEVEL_1, shape, options, 1,
                Collections.singleton(1)));
        expectInvalid(() -> new RotationProblem("p", Difficulty.LEVEL_1, shape, options, 1,
                Collections.singleton(5)));

        RotationAnswer rotationAnswer = new RotationAnswer("rotation-sample-1", 3);
        require(rotationAnswer.getProblemId().equals("rotation-sample-1")
                && rotationAnswer.getSelectedOptionNumber() == 3, "RotationAnswer의 내용이 입력과 다릅니다.");
        expectInvalid(() -> new RotationAnswer("rotation-sample-1", 0));
        expectInvalid(() -> new RotationAnswer("rotation-sample-1", -1));
        for (String invalid : new String[] {null, "", " "}) {
            expectInvalid(() -> new RotationAnswer(invalid, 1));
        }

        RotationJudgement wrong = new RotationJudgement(false, 2, true);
        require(!wrong.isCorrect() && wrong.isMirrorError() && wrong.getCorrectOptionNumber() == 2,
                "오답 판정의 내용이 입력과 다릅니다.");
        require(new RotationJudgement(true, 2, false).isCorrect(), "정답 판정의 내용이 입력과 다릅니다.");
        expectInvalid(() -> new RotationJudgement(true, 2, true));
        expectInvalid(() -> new RotationJudgement(true, 0, false));
    }

    private static void checkTrackData() {
        require(new GridPosition(1, 2).equals(new GridPosition(1, 2))
                && new GridPosition(1, 2).hashCode() == new GridPosition(1, 2).hashCode()
                && !new GridPosition(1, 2).equals(new GridPosition(2, 1)),
                "GridPosition의 비교 결과가 다릅니다.");
        expectInvalid(() -> new GridPosition(-1, 0));
        expectInvalid(() -> new GridPosition(0, -1));

        TrackStage stage = sampleStage();
        require(stage.getStageId().equals("track-sample-1") && stage.getStageNumber() == 1
                && stage.getRows() == 3 && stage.getCols() == 4
                && stage.getStart().equals(new GridPosition(0, 0))
                && stage.getEnd().equals(new GridPosition(2, 3)) && stage.getObstacles().size() == 1
                && stage.getAvailablePieces().get(TrackPieceType.STRAIGHT) == 3,
                "TrackStage의 내용이 입력과 다릅니다.");
        expectUnsupported(() -> stage.getObstacles().add(new GridPosition(0, 1)));
        expectUnsupported(() -> stage.getAvailablePieces().put(TrackPieceType.CURVE, 9));

        Map<TrackPieceType, Integer> pieces = new EnumMap<>(TrackPieceType.class);
        pieces.put(TrackPieceType.STRAIGHT, 3);
        GridPosition start = new GridPosition(0, 0);
        GridPosition end = new GridPosition(2, 3);
        List<GridPosition> none = Collections.emptyList();
        TrackStage copied = new TrackStage("s", 1, Difficulty.LEVEL_1, 3, 4, start, end, none, pieces);
        pieces.put(TrackPieceType.STRAIGHT, 99);
        require(copied.getAvailablePieces().get(TrackPieceType.STRAIGHT) == 3,
                "원본 맵을 바꾸면 스테이지도 바뀝니다.");

        Map<TrackPieceType, Integer> one = Collections.singletonMap(TrackPieceType.STRAIGHT, 1);
        for (String invalid : new String[] {null, "", " "}) {
            expectInvalid(() -> new TrackStage(invalid, 1, Difficulty.LEVEL_1, 3, 4, start, end, none, one));
        }
        expectInvalid(() -> new TrackStage("s", 0, Difficulty.LEVEL_1, 3, 4, start, end, none, one));
        expectInvalid(() -> new TrackStage("s", 1, null, 3, 4, start, end, none, one));
        expectInvalid(() -> new TrackStage("s", 1, Difficulty.LEVEL_1, 0, 4, start, end, none, one));
        expectInvalid(() -> new TrackStage("s", 1, Difficulty.LEVEL_1, 3, 4, start, start, none, one));
        expectInvalid(() -> new TrackStage("s", 1, Difficulty.LEVEL_1, 3, 4, start,
                new GridPosition(3, 0), none, one));
        expectInvalid(() -> new TrackStage("s", 1, Difficulty.LEVEL_1, 3, 4, start, end,
                Arrays.asList(end), one));
        expectInvalid(() -> new TrackStage("s", 1, Difficulty.LEVEL_1, 3, 4, start, end,
                Arrays.asList(new GridPosition(0, 4)), one));
        expectInvalid(() -> new TrackStage("s", 1, Difficulty.LEVEL_1, 3, 4, start, end, null, one));
        expectInvalid(() -> new TrackStage("s", 1, Difficulty.LEVEL_1, 3, 4, start, end, none, null));
        expectInvalid(() -> new TrackStage("s", 1, Difficulty.LEVEL_1, 3, 4, start, end, none,
                Collections.singletonMap(TrackPieceType.STRAIGHT, 0)));
        expectInvalid(() -> new TrackStage("s", 1, Difficulty.LEVEL_1, 3, 4, start, end, none,
                Collections.singletonMap(TrackPieceType.STRAIGHT, -1)));

        TrackPlacement first = new TrackPlacement(new GridPosition(0, 1), TrackPieceType.STRAIGHT, Rotation.DEG_0);
        TrackPlacement second = new TrackPlacement(new GridPosition(0, 2), TrackPieceType.CURVE, Rotation.DEG_90);
        TrackPlacement overlapping = new TrackPlacement(new GridPosition(0, 1), TrackPieceType.CURVE, Rotation.DEG_180);
        require(second.getPosition().equals(new GridPosition(0, 2))
                && second.getPieceType() == TrackPieceType.CURVE && second.getRotation() == Rotation.DEG_90,
                "TrackPlacement의 내용이 입력과 다릅니다.");
        expectInvalid(() -> new TrackPlacement(null, TrackPieceType.STRAIGHT, Rotation.DEG_0));
        expectInvalid(() -> new TrackPlacement(new GridPosition(0, 1), null, Rotation.DEG_0));
        expectInvalid(() -> new TrackPlacement(new GridPosition(0, 1), TrackPieceType.STRAIGHT, null));

        TrackAnswer answer = new TrackAnswer("track-sample-1", Arrays.asList(first, second));
        require(answer.getStageId().equals("track-sample-1") && answer.getPlacements().size() == 2,
                "TrackAnswer의 내용이 입력과 다릅니다.");
        require(new TrackAnswer("track-sample-1", Collections.<TrackPlacement>emptyList()).getPlacements().isEmpty(),
                "조각을 놓지 않은 제출을 만들 수 없습니다.");
        expectUnsupported(() -> answer.getPlacements().add(first));
        expectInvalid(() -> new TrackAnswer("track-sample-1", null));
        expectInvalid(() -> new TrackAnswer("track-sample-1", Arrays.asList(first, null)));
        expectInvalid(() -> new TrackAnswer("track-sample-1", Arrays.asList(first, overlapping)));
        for (String invalid : new String[] {null, "", " "}) {
            expectInvalid(() -> new TrackAnswer(invalid, Arrays.asList(first)));
        }

        require(new TrackJudgement(true, null).isConnected()
                && !new TrackJudgement(true, null).getBrokenAt().isPresent(),
                "성공 판정의 내용이 다릅니다.");
        require(new TrackJudgement(false, new GridPosition(0, 2)).getBrokenAt().get()
                .equals(new GridPosition(0, 2)), "실패 판정의 끊긴 칸이 다릅니다.");
        require(!new TrackJudgement(false, null).getBrokenAt().isPresent(),
                "끊긴 칸을 모르는 실패 판정을 만들 수 없습니다.");
        expectInvalid(() -> new TrackJudgement(true, new GridPosition(0, 0)));
    }

    /**
     * 회전 도형 게임은 입력을 검증한 뒤 출제·판정한다(2단계 구현).
     * 선로 게임은 입력만 검증하고, 미구현임을 예외로 알린다. 가짜 성공 값을 반환하지 않는다.
     */
    private static void checkGameRules() {
        RotatingShapeGame rotating = new RotatingShapeGame();
        require(rotating.getGameType() == GameType.ROTATING_SHAPE, "회전 도형 게임의 종류가 다릅니다.");
        ShapeGrid shape = new ShapeGrid(new boolean[][] {{true, true}, {true, false}});
        ShapeGrid other = new ShapeGrid(new boolean[][] {{true, true}});
        ShapeGrid third = new ShapeGrid(new boolean[][] {{true}});
        RotationProblem problem = new RotationProblem("rotation-sample-2", Difficulty.LEVEL_1, shape,
                Arrays.asList(shape, other, third), 1, Collections.singleton(2));
        expectInvalid(() -> rotating.createProblem(null));
        expectInvalid(() -> rotating.createProblem(null, 1L));
        expectInvalid(() -> rotating.judge(null, new RotationAnswer("rotation-sample-2", 1)));
        expectInvalid(() -> rotating.judge(problem, null));
        expectInvalid(() -> rotating.judge(problem, new RotationAnswer("rotation-sample-2", 4)));
        // 지나간 문제에 대한 지연된 제출은 다른 문제의 답으로 판정하지 않고 거부한다.
        expectInvalid(() -> rotating.judge(problem, new RotationAnswer("rotation-sample-1", 1)));

        RotationJudgement right = rotating.judge(problem, new RotationAnswer("rotation-sample-2", 1));
        require(right.isCorrect() && right.getCorrectOptionNumber() == 1 && !right.isMirrorError(),
                "정답 보기를 고르면 정답이어야 합니다.");
        RotationJudgement mirror = rotating.judge(problem, new RotationAnswer("rotation-sample-2", 2));
        require(!mirror.isCorrect() && mirror.getCorrectOptionNumber() == 1 && mirror.isMirrorError(),
                "반전 오답을 고르면 오답이면서 반전 오류여야 합니다.");
        RotationJudgement wrong = rotating.judge(problem, new RotationAnswer("rotation-sample-2", 3));
        require(!wrong.isCorrect() && !wrong.isMirrorError(), "모양 오답을 고르면 반전 오류가 아닌 오답이어야 합니다.");
        RotationJudgement again = rotating.judge(problem, new RotationAnswer("rotation-sample-2", 2));
        require(again.isCorrect() == mirror.isCorrect() && again.isMirrorError() == mirror.isMirrorError(),
                "같은 입력은 같은 판정이어야 합니다.");

        TrackBuildingGame track = new TrackBuildingGame();
        require(track.getGameType() == GameType.TRACK_BUILDING, "선로 게임의 종류가 다릅니다.");
        TrackStage stage = sampleStage();
        TrackAnswer answer = new TrackAnswer("track-sample-1", Collections.<TrackPlacement>emptyList());
        TrackAnswer otherStage = new TrackAnswer("track-sample-2", Collections.<TrackPlacement>emptyList());
        expectInvalid(() -> track.getStageIds(null));
        expectInvalid(() -> track.findStage(null));
        expectInvalid(() -> track.findStage(" "));
        expectInvalid(() -> track.judge(null, answer));
        expectInvalid(() -> track.judge(stage, null));
        // 이미 끝난 스테이지에 대한 지연된 제출은 현재 스테이지의 답으로 판정하지 않고 거부한다.
        expectInvalid(() -> track.judge(stage, otherStage));
        expectUnsupported(() -> track.getStageIds(Difficulty.LEVEL_1));
        expectUnsupported(() -> track.findStage("track-sample-1"));
        expectUnsupported(() -> track.judge(stage, answer));
    }

    /**
     * List.of, Set.of, Map.of처럼 contains(null)을 허용하지 않는 불변 컬렉션도
     * 정상 입력이면 받아들이고, null 요소는 NullPointerException이 아닌 IllegalArgumentException으로 거부한다.
     */
    private static void checkImmutableCollectionInputs() {
        ShapeGrid shape = new ShapeGrid(new boolean[][] {{true, false}, {true, true}});
        RotationProblem problem = new RotationProblem("rotation-sample-3", Difficulty.LEVEL_1, shape,
                List.of(shape, shape), 1, Set.of());
        require(problem.getOptionCount() == 2 && problem.getMirroredOptionNumbers().isEmpty(),
                "List.of와 Set.of 입력으로 회전 문제를 만들 수 없습니다.");
        require(new RotationProblem("rotation-sample-3", Difficulty.LEVEL_1, shape,
                List.of(shape, shape, shape), 1, Set.of(2)).getMirroredOptionNumbers().contains(2),
                "Set.of(2) 입력이 반영되지 않았습니다.");
        expectInvalid(() -> new RotationProblemView("rotation-sample-3", Difficulty.LEVEL_1, shape,
                Arrays.asList(shape, null)));

        TrackStage stage = new TrackStage("track-sample-3", 1, Difficulty.LEVEL_1, 3, 4,
                new GridPosition(0, 0), new GridPosition(2, 3), List.of(),
                Map.of(TrackPieceType.STRAIGHT, 3));
        require(stage.getObstacles().isEmpty(), "List.of()로 장애물 없는 스테이지를 만들 수 없습니다.");
        expectInvalid(() -> new TrackStage("track-sample-3", 1, Difficulty.LEVEL_1, 3, 4,
                new GridPosition(0, 0), new GridPosition(2, 3), Arrays.asList((GridPosition) null),
                Map.of(TrackPieceType.STRAIGHT, 3)));

        TrackPlacement placement = new TrackPlacement(new GridPosition(0, 1), TrackPieceType.STRAIGHT, Rotation.DEG_0);
        require(new TrackAnswer("track-sample-3", List.of(placement)).getPlacements().size() == 1,
                "List.of(placement)로 선로 답안을 만들 수 없습니다.");
        require(new TrackAnswer("track-sample-3", List.of()).getPlacements().isEmpty(),
                "List.of()로 조각을 놓지 않은 답안을 만들 수 없습니다.");
    }

    private static TrackStage sampleStage() {
        Map<TrackPieceType, Integer> pieces = new EnumMap<>(TrackPieceType.class);
        pieces.put(TrackPieceType.STRAIGHT, 3);
        pieces.put(TrackPieceType.CURVE, 2);
        return new TrackStage("track-sample-1", 1, Difficulty.LEVEL_1, 3, 4,
                new GridPosition(0, 0), new GridPosition(2, 3),
                Arrays.asList(new GridPosition(1, 1)), pieces);
    }

    /**
     * 난이도마다 seed 여러 개로 문제를 만들어, 게임 코드와 별도로 작성한 회전·반전 계산으로 확인한다.
     * - 정답 보기는 기준 도형을 회전한 모양이고, 회전하지 않은 모양과는 다르다.
     * - 반전 번호의 보기는 기준 도형을 반전한 뒤 회전한 모양이다.
     * - 나머지 오답은 회전해도 반전해도 기준 도형과 겹치지 않는다.
     * - 보기끼리 같은 모양이 없고, 도형에 빈 가장자리 행·열이 없다.
     * - 같은 난이도와 seed는 같은 문제를 만들고, 문제 ID는 rot-v1-L{번호}-{seed} 형식이다.
     */
    private static void checkRotatingShapeGeneration() {
        RotatingShapeGame game = new RotatingShapeGame();
        // {칸 수, 최대 가로·세로, 보기 수, 반전 오답 수} — 기획안: 반전 구분은 4단계부터
        int[][] expected = {{4, 3, 3, 0}, {5, 3, 4, 0}, {6, 4, 4, 0}, {7, 4, 4, 1}, {8, 4, 4, 3}};
        // 정답에 쓸 수 있는 시계 방향 회전 횟수 — 기획안: 2단계는 90도·180도 회전
        int[][] allowedTurns = {{1, 2, 3}, {1, 2}, {1, 2, 3}, {1, 2, 3}, {1, 2, 3}};
        Difficulty[] levels = Difficulty.values();
        int seedsPerLevel = 300;
        for (int l = 0; l < levels.length; l++) {
            Difficulty level = levels[l];
            int cells = expected[l][0];
            int maxSide = expected[l][1];
            int optionCount = expected[l][2];
            int mirrorCount = expected[l][3];
            Set<Integer> correctPositions = new HashSet<>();
            for (int s = 0; s < seedsPerLevel; s++) {
                long seed = s * 0x9E3779B97F4A7C15L + l;
                RotationProblem problem = game.createProblem(level, seed);
                String context = level + " seed " + seed + ": ";
                verify(problem.getProblemId().equals(String.format("rot-v1-L%d-%016x", l + 1, seed)),
                        context + "문제 ID 형식이 다릅니다.");
                verify(problem.getDifficulty() == level, context + "난이도가 다릅니다.");
                verify(problem.getOptionCount() == optionCount, context + "보기 수가 다릅니다.");
                verify(problem.getMirroredOptionNumbers().size() == mirrorCount, context + "반전 오답 수가 다릅니다.");

                ShapeGrid base = problem.toView().getBaseShape();
                verify(countFilled(base) == cells, context + "기준 도형의 칸 수가 다릅니다.");
                verify(base.getRows() <= maxSide && base.getCols() <= maxSide, context + "기준 도형이 너무 큽니다.");
                List<ShapeGrid> baseOrbit = orbitOf(base);
                List<ShapeGrid> mirrorOrbit = orbitOf(mirrorOf(base));
                List<ShapeGrid> options = problem.toView().getOptions();
                for (int i = 0; i < options.size(); i++) {
                    ShapeGrid option = options.get(i);
                    int number = i + 1;
                    verify(isTrimmed(option), context + number + "번 보기에 빈 가장자리가 있습니다.");
                    for (int j = 0; j < i; j++) {
                        verify(!sameGrid(option, options.get(j)), context + "같은 모양의 보기가 있습니다.");
                    }
                    if (number == problem.getCorrectOptionNumber()) {
                        List<ShapeGrid> allowed = new java.util.ArrayList<>();
                        for (int turns : allowedTurns[l]) {
                            allowed.add(baseOrbit.get(turns));
                        }
                        verify(containsGrid(allowed, option), context + "정답 보기가 허용한 각도로 돌린 기준 도형이 아닙니다.");
                        verify(!sameGrid(option, base), context + "정답 보기가 회전하지 않은 모양입니다.");
                    } else if (problem.getMirroredOptionNumbers().contains(number)) {
                        verify(containsGrid(mirrorOrbit, option), context + "반전 오답이 기준 도형의 반전이 아닙니다.");
                    } else {
                        verify(countFilled(option) == cells, context + "모양 오답의 칸 수가 다릅니다.");
                        verify(!containsGrid(baseOrbit, option) && !containsGrid(mirrorOrbit, option),
                                context + "모양 오답이 기준 도형의 회전이나 반전과 같습니다.");
                    }
                    RotationJudgement judgement = game.judge(problem,
                            new RotationAnswer(problem.getProblemId(), number));
                    verify(judgement.isCorrect() == (number == problem.getCorrectOptionNumber()),
                            context + "판정의 정답 여부가 다릅니다.");
                    verify(judgement.isMirrorError() == problem.getMirroredOptionNumbers().contains(number),
                            context + "판정의 반전 오류 여부가 다릅니다.");
                }
                correctPositions.add(problem.getCorrectOptionNumber());

                RotationProblem replay = game.createProblem(level, seed);
                verify(replay.getProblemId().equals(problem.getProblemId())
                        && replay.getCorrectOptionNumber() == problem.getCorrectOptionNumber()
                        && replay.getMirroredOptionNumbers().equals(problem.getMirroredOptionNumbers())
                        && sameGrid(replay.toView().getBaseShape(), base)
                        && sameGrids(replay.toView().getOptions(), options),
                        context + "같은 seed로 같은 문제가 만들어지지 않았습니다.");
            }
            require(true, level + " 문제 " + seedsPerLevel + "개의 도형·보기·판정·재현 확인");
            require(correctPositions.size() == optionCount, level + " 정답 위치가 모든 보기 번호에 고르게 나와야 합니다.");
        }

        // 무작위 seed로 만든 문제는 ID가 겹치지 않고, 요청한 난이도를 지킨다.
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 1_000; i++) {
            Difficulty level = levels[i % levels.length];
            RotationProblem problem = game.createProblem(level);
            verify(problem.getDifficulty() == level, "무작위 문제의 난이도가 다릅니다.");
            ids.add(problem.getProblemId());
        }
        require(ids.size() == 1_000, "무작위 seed 문제 1000개의 ID가 모두 달라야 합니다.");
        require(!game.createProblem(Difficulty.LEVEL_1, 1L).getProblemId()
                .equals(game.createProblem(Difficulty.LEVEL_1, 2L).getProblemId()), "seed가 다르면 ID가 달라야 합니다.");
        require(!game.createProblem(Difficulty.LEVEL_1, 7L).getProblemId()
                .equals(game.createProblem(Difficulty.LEVEL_2, 7L).getProblemId()), "난이도가 다르면 ID가 달라야 합니다.");
        require(RotatingShapeGame.RULE_VERSION.equals("rotating-shape-v1"), "규칙 버전이 문제 ID의 v1과 달라졌습니다.");
    }

    private static int countFilled(ShapeGrid grid) {
        int count = 0;
        for (int r = 0; r < grid.getRows(); r++) {
            for (int c = 0; c < grid.getCols(); c++) {
                if (grid.isFilled(r, c)) {
                    count++;
                }
            }
        }
        return count;
    }

    /** 첫 행·마지막 행·첫 열·마지막 열에 채워진 칸이 있어야 빈 가장자리가 없다. */
    private static boolean isTrimmed(ShapeGrid grid) {
        boolean top = false;
        boolean bottom = false;
        boolean left = false;
        boolean right = false;
        for (int c = 0; c < grid.getCols(); c++) {
            top |= grid.isFilled(0, c);
            bottom |= grid.isFilled(grid.getRows() - 1, c);
        }
        for (int r = 0; r < grid.getRows(); r++) {
            left |= grid.isFilled(r, 0);
            right |= grid.isFilled(r, grid.getCols() - 1);
        }
        return top && bottom && left && right;
    }

    /** 시계 방향 90도 회전. 새 격자의 (r, c)는 원래 격자의 (rows - 1 - c, r)이다. */
    private static ShapeGrid rotateOf(ShapeGrid grid) {
        boolean[][] cells = new boolean[grid.getCols()][grid.getRows()];
        for (int r = 0; r < cells.length; r++) {
            for (int c = 0; c < cells[0].length; c++) {
                cells[r][c] = grid.isFilled(grid.getRows() - 1 - c, r);
            }
        }
        return new ShapeGrid(cells);
    }

    private static ShapeGrid mirrorOf(ShapeGrid grid) {
        boolean[][] cells = new boolean[grid.getRows()][grid.getCols()];
        for (int r = 0; r < cells.length; r++) {
            for (int c = 0; c < cells[0].length; c++) {
                cells[r][c] = grid.isFilled(r, grid.getCols() - 1 - c);
            }
        }
        return new ShapeGrid(cells);
    }

    private static List<ShapeGrid> orbitOf(ShapeGrid grid) {
        List<ShapeGrid> orbit = new java.util.ArrayList<>();
        ShapeGrid current = grid;
        for (int i = 0; i < 4; i++) {
            orbit.add(current);
            current = rotateOf(current);
        }
        return orbit;
    }

    private static boolean containsGrid(List<ShapeGrid> grids, ShapeGrid target) {
        for (ShapeGrid grid : grids) {
            if (sameGrid(grid, target)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sameGrids(List<ShapeGrid> a, List<ShapeGrid> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!sameGrid(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean sameGrid(ShapeGrid a, ShapeGrid b) {
        if (a.getRows() != b.getRows() || a.getCols() != b.getCols()) {
            return false;
        }
        for (int r = 0; r < a.getRows(); r++) {
            for (int c = 0; c < a.getCols(); c++) {
                if (a.isFilled(r, c) != b.isFilled(r, c)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** 반복 검사 안에서 쓰며 개수는 세지 않는다. 묶음이 끝나면 require로 한 번 센다. */
    private static void verify(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
        passed++;
    }

    private static void expectInvalid(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            passed++;
            return;
        }
        throw new AssertionError("잘못된 입력이 거부되지 않았습니다.");
    }

    private static void expectUnsupported(Runnable operation) {
        try {
            operation.run();
        } catch (UnsupportedOperationException expected) {
            passed++;
            return;
        }
        throw new AssertionError("UnsupportedOperationException이 발생하지 않았습니다.");
    }
}
