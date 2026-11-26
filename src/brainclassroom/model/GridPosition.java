package brainclassroom.model;

/** 격자 위의 한 칸. row는 위에서부터, col은 왼쪽에서부터 0으로 시작한다. */
public final class GridPosition {
    private final int row;
    private final int col;

    /**
     * @throws IllegalArgumentException row 또는 col이 음수인 경우
     */
    public GridPosition(int row, int col) {
        if (row < 0 || col < 0) {
            throw new IllegalArgumentException("row와 col은 0 이상이어야 합니다.");
        }
        this.row = row;
        this.col = col;
    }

    public int getRow() {
        return row;
    }

    public int getCol() {
        return col;
    }

    /** 같은 row·col이면 같은 칸으로 본다. */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof GridPosition)) {
            return false;
        }
        GridPosition that = (GridPosition) other;
        return row == that.row && col == that.col;
    }

    @Override
    public int hashCode() {
        return 31 * row + col;
    }

    @Override
    public String toString() {
        return "(" + row + ", " + col + ")";
    }
}
