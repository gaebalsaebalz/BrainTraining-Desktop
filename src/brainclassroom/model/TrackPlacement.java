package brainclassroom.model;

/** 선로 조각 하나를 어느 칸에 어떤 방향으로 놓았는지 나타낸다. */
public final class TrackPlacement {
    private final GridPosition position;
    private final TrackPieceType pieceType;
    private final Rotation rotation;

    /**
     * @throws IllegalArgumentException 값 중 하나라도 null인 경우
     */
    public TrackPlacement(GridPosition position, TrackPieceType pieceType, Rotation rotation) {
        if (position == null || pieceType == null || rotation == null) {
            throw new IllegalArgumentException("position, pieceType, rotation은 null일 수 없습니다.");
        }
        this.position = position;
        this.pieceType = pieceType;
        this.rotation = rotation;
    }

    public GridPosition getPosition() {
        return position;
    }

    public TrackPieceType getPieceType() {
        return pieceType;
    }

    public Rotation getRotation() {
        return rotation;
    }
}
