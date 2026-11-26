package brainclassroom.frontend;

import java.util.List;

/** 로컬 미리보기에서 명령 하나가 만드는 움직임. 정식 게임 서비스와 독립된 예시 지도다. */
final class RobotPreview {
    enum Command {
        FORWARD("앞으로 이동"), LEFT("좌회전"), RIGHT("우회전"),
        IF_CLEAR("앞이 비면 이동"), TWICE("앞으로 2회");
        private final String title;
        Command(String title) { this.title = title; }
        @Override public String toString() { return title; }
    }

    enum Step { MOVED, TURNED, SKIPPED, OBSTACLE, EDGE, AT_FLAG }
    private static final List<String> MAP = List.of("#..#.", "..F..", "S.##.", ".#...");
    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DY = {-1, 0, 1, 0};
    private int x, y, direction; // 방향은 북·동·남·서 순서

    RobotPreview() { reset(); }

    void reset() {
        for (int row = 0; row < rows(); row++) {
            int start = MAP.get(row).indexOf('S');
            if (start >= 0) {
                x = start;
                y = row;
                direction = 1;
                return;
            }
        }
        throw new IllegalStateException("예시 지도에 출발 칸이 없습니다.");
    }

    int rows() { return MAP.size(); }
    int columns() { return MAP.getFirst().length(); }
    char cell(int col, int row) { return MAP.get(row).charAt(col); }
    int x() { return x; }
    int y() { return y; }
    int direction() { return direction; }

    // 두 번 이동 블록도 한 칸씩 호출해 중간의 장애물과 목적지를 표현한다.
    Step step(Command command) {
        if (command == Command.LEFT || command == Command.RIGHT) {
            direction = Math.floorMod(direction + (command == Command.RIGHT ? 1 : -1), 4);
            return Step.TURNED;
        }
        int nextX = x + DX[direction];
        int nextY = y + DY[direction];
        boolean outside = nextX < 0 || nextX >= columns() || nextY < 0 || nextY >= rows();
        if (outside || cell(nextX, nextY) == '#') {
            if (command == Command.IF_CLEAR) return Step.SKIPPED;
            return outside ? Step.EDGE : Step.OBSTACLE;
        }
        x = nextX;
        y = nextY;
        return cell(x, y) == 'F' ? Step.AT_FLAG : Step.MOVED;
    }
}
