package brainclassroom.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 기차 선로 건설 게임의 스테이지 하나. 격자 크기, 출발역·도착역, 장애물, 사용할 수 있는 조각 수를 담는다.
 * 숨겨야 하는 정답이 없으므로 화면에도 이 객체를 그대로 전달한다.
 * 성공 조건은 출발역과 도착역이 선로로 이어지는 것이며, 시간 제한은 없다.
 * 여러 개의 도착역 같은 상위 난이도 조건은 이후 단계에서 확장한다.
 */
public final class TrackStage {
    private final String stageId;
    private final int stageNumber;
    private final Difficulty difficulty;
    private final int rows;
    private final int cols;
    private final GridPosition start;
    private final GridPosition end;
    private final List<GridPosition> obstacles;
    private final Map<TrackPieceType, Integer> availablePieces;

    /**
     * @param stageId 비어 있지 않은 고정 스테이지 ID. 답을 제출할 때 입력 식별자로 그대로 돌려보낸다.
     * @param stageNumber 화면에 표시할 스테이지 번호 (1부터)
     * @param difficulty 이 스테이지의 난이도
     * @param rows 격자의 행 수 (1 이상)
     * @param cols 격자의 열 수 (1 이상)
     * @param start 출발역 칸
     * @param end 도착역 칸 (출발역과 달라야 한다)
     * @param obstacles 선로를 놓을 수 없는 칸. 없으면 빈 목록
     * @param availablePieces 조각 모양별 사용 가능 개수. 합계가 1 이상이어야 한다.
     * @throws IllegalArgumentException 필수 값이 없거나, 칸이 격자를 벗어나거나 서로 겹치는 경우
     */
    public TrackStage(String stageId, int stageNumber, Difficulty difficulty, int rows, int cols,
            GridPosition start, GridPosition end, List<GridPosition> obstacles,
            Map<TrackPieceType, Integer> availablePieces) {
        if (stageId == null || stageId.trim().isEmpty()) {
            throw new IllegalArgumentException("stageId는 비어 있을 수 없습니다.");
        }
        if (stageNumber < 1) {
            throw new IllegalArgumentException("stageNumber는 1 이상이어야 합니다.");
        }
        if (difficulty == null) {
            throw new IllegalArgumentException("difficulty는 null일 수 없습니다.");
        }
        if (rows < 1 || cols < 1) {
            throw new IllegalArgumentException("rows와 cols는 1 이상이어야 합니다.");
        }
        if (start == null || end == null || start.equals(end)) {
            throw new IllegalArgumentException("start와 end는 서로 다른 칸이어야 합니다.");
        }
        if (isOutside(start, rows, cols) || isOutside(end, rows, cols)) {
            throw new IllegalArgumentException("start와 end는 격자 안에 있어야 합니다.");
        }
        if (obstacles == null) {
            throw new IllegalArgumentException("obstacles는 null일 수 없습니다.");
        }
        // List.of(...)처럼 contains(null)을 허용하지 않는 목록도 받을 수 있도록 요소를 직접 확인한다.
        for (GridPosition obstacle : obstacles) {
            if (obstacle == null) {
                throw new IllegalArgumentException("obstacles는 null을 포함할 수 없습니다.");
            }
            if (isOutside(obstacle, rows, cols) || obstacle.equals(start) || obstacle.equals(end)) {
                throw new IllegalArgumentException("장애물은 격자 안에 있고 역과 겹치지 않아야 합니다.");
            }
        }
        if (availablePieces == null) {
            throw new IllegalArgumentException("availablePieces는 null일 수 없습니다.");
        }
        int total = 0;
        Map<TrackPieceType, Integer> piecesCopy = new EnumMap<>(TrackPieceType.class);
        for (Map.Entry<TrackPieceType, Integer> entry : availablePieces.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null || entry.getValue() < 0) {
                throw new IllegalArgumentException("조각 개수는 0 이상이어야 합니다.");
            }
            piecesCopy.put(entry.getKey(), entry.getValue());
            total += entry.getValue();
        }
        if (total < 1) {
            throw new IllegalArgumentException("사용할 수 있는 조각이 1개 이상 있어야 합니다.");
        }
        this.stageId = stageId;
        this.stageNumber = stageNumber;
        this.difficulty = difficulty;
        this.rows = rows;
        this.cols = cols;
        this.start = start;
        this.end = end;
        this.obstacles = Collections.unmodifiableList(new ArrayList<>(obstacles));
        this.availablePieces = Collections.unmodifiableMap(piecesCopy);
    }

    private static boolean isOutside(GridPosition position, int rows, int cols) {
        return position.getRow() >= rows || position.getCol() >= cols;
    }

    public String getStageId() {
        return stageId;
    }

    public int getStageNumber() {
        return stageNumber;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public int getRows() {
        return rows;
    }

    public int getCols() {
        return cols;
    }

    public GridPosition getStart() {
        return start;
    }

    public GridPosition getEnd() {
        return end;
    }

    /** 수정할 수 없는 목록을 반환한다. */
    public List<GridPosition> getObstacles() {
        return obstacles;
    }

    /** 수정할 수 없는 맵을 반환한다. 맵에 없는 모양은 0개로 본다. */
    public Map<TrackPieceType, Integer> getAvailablePieces() {
        return availablePieces;
    }
}
