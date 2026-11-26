package brainclassroom.model;

/**
 * 격자 칸을 채워서 표현한 2차원 도형. true인 칸이 도형의 일부이다.
 * 회전·반전 계산은 게임 규칙(RotatingShapeGame)이 처리한다.
 */
public final class ShapeGrid {
    private final boolean[][] cells;

    /**
     * @param cells 행마다 길이가 같은 직사각형 배열. 채워진 칸이 1개 이상 있어야 한다.
     * @throws IllegalArgumentException 배열이 없거나 비었거나, 행 길이가 다르거나, 채워진 칸이 없는 경우
     */
    public ShapeGrid(boolean[][] cells) {
        if (cells == null || cells.length == 0 || cells[0] == null || cells[0].length == 0) {
            throw new IllegalArgumentException("cells는 1행 1열 이상이어야 합니다.");
        }
        int cols = cells[0].length;
        boolean anyFilled = false;
        boolean[][] copy = new boolean[cells.length][];
        for (int r = 0; r < cells.length; r++) {
            if (cells[r] == null || cells[r].length != cols) {
                throw new IllegalArgumentException("모든 행의 길이가 같아야 합니다.");
            }
            copy[r] = cells[r].clone();
            for (boolean filled : copy[r]) {
                anyFilled = anyFilled || filled;
            }
        }
        if (!anyFilled) {
            throw new IllegalArgumentException("채워진 칸이 1개 이상 있어야 합니다.");
        }
        // 원본 배열이 나중에 바뀌어도 영향받지 않도록 복사본을 보관한다.
        this.cells = copy;
    }

    public int getRows() {
        return cells.length;
    }

    public int getCols() {
        return cells[0].length;
    }

    /**
     * @throws IllegalArgumentException 격자 범위를 벗어난 칸을 조회한 경우
     */
    public boolean isFilled(int row, int col) {
        if (row < 0 || row >= getRows() || col < 0 || col >= getCols()) {
            throw new IllegalArgumentException("격자 범위를 벗어났습니다.");
        }
        return cells[row][col];
    }
}
