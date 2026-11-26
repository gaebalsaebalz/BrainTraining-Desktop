package brainclassroom.game;

import java.util.*;

/** 방향: 위=0, 오른쪽=1, 아래=2, 왼쪽=3. 답은 기차 진행 방향 기준. */
public final class RailPuzzle {
    public enum Turn {
        LEFT("좌회전", -1), STRAIGHT("직진", 0), RIGHT("우회전", 1);
        public final String label;
        final int delta;
        Turn(String label, int delta) { this.label = label; this.delta = delta; }
    }
    private static final int[] DR = {-1, 0, 1, 0}, DC = {0, 1, 0, -1};
    public final int[] entry = new int[9], exit = new int[9];
    public final boolean[] hidden = new boolean[9];
    public final java.util.List<Integer> path;
    public final int startSide, endSide;
    public final int start, end;

    public RailPuzzle(int hiddenCount, Random random) {
        if (hiddenCount < 1 || hiddenCount > 3) throw new IllegalArgumentException("hiddenCount");
        Arrays.fill(entry, -1); Arrays.fill(exit, -1);
        startSide = random.nextInt(4); endSide = (startSide + 2) % 4;
        int slot = random.nextInt(3);
        start = switch (startSide) { case 0 -> slot; case 1 -> slot * 3 + 2; case 2 -> 6 + slot; default -> slot * 3; };
        java.util.List<Integer> route = new ArrayList<>();
        if (!build(start, route, random)) throw new IllegalStateException("No route");
        path = List.copyOf(route); end = path.get(path.size() - 1);
        for (int i = 0; i < path.size(); i++) {
            int cell = path.get(i);
            entry[cell] = i == 0 ? startSide : direction(cell, path.get(i - 1));
            exit[cell] = i == path.size() - 1 ? endSide : direction(cell, path.get(i + 1));
        }
        // 숨길 위치 후보 중 정답이 하나뿐인 조합을 선택한다.
        java.util.List<Integer> masks = new ArrayList<>();
        for (int mask = 1; mask < 512; mask++) {
            if (Integer.bitCount(mask) != hiddenCount) continue;
            boolean valid = true;
            for (int c = 0; c < 9; c++) if ((mask & (1 << c)) != 0 && entry[c] < 0) valid = false;
            if (valid) masks.add(mask);
        }
        Collections.shuffle(masks, random);
        boolean found = false;
        for (int mask : masks) {
            for (int c = 0; c < 9; c++) hidden[c] = (mask & (1 << c)) != 0;
            if (solutionCount() == 1) { found = true; break; }
        }
        if (!found) throw new IllegalStateException("No unique mask");
    }
    private boolean build(int cell, java.util.List<Integer> route, Random random) {
        route.add(cell);
        if (route.size() >= 5 && neighbor(cell, endSide) == -1) return true;
        if (route.size() < 8) {
            java.util.List<Integer> dirs = new ArrayList<>(List.of(0, 1, 2, 3));
            Collections.shuffle(dirs, random);
            for (int d : dirs) {
                int n = neighbor(cell, d);
                if (n >= 0 && !route.contains(n) && build(n, route, random)) return true;
            }
        }
        route.remove(route.size() - 1); return false;
    }
    static int neighbor(int cell, int dir) {
        int r = cell / 3 + DR[dir], c = cell % 3 + DC[dir];
        return r < 0 || r > 2 || c < 0 || c > 2 ? -1 : r * 3 + c;
    }
    private static int direction(int a, int b) {
        for (int d = 0; d < 4; d++) if (neighbor(a, d) == b) return d;
        throw new IllegalArgumentException("Not adjacent");
    }
    public Turn answer(int cell) {
        int incoming = (entry[cell] + 2) % 4;
        int delta = (exit[cell] - incoming + 4) % 4;
        return delta == 0 ? Turn.STRAIGHT : delta == 1 ? Turn.RIGHT : Turn.LEFT;
    }
    public record Position(double x, double y) {}
    public record Journey(java.util.List<Position> points, boolean success) {}
    public int chosenExit(int cell, Turn[] choices) {
        return hidden[cell] && choices[cell] != null
                ? (entry[cell] + 2 + choices[cell].delta + 4) % 4 : exit[cell];
    }
    private Position edge(int cell, int side) {
        return new Position(cell % 3 + 0.5 + DC[side] * 0.5,
                cell / 3 + 0.5 + DR[side] * 0.5);
    }
    public Journey trace(Turn[] choices) {
        java.util.List<Position> points = new ArrayList<>();
        points.add(edge(start, startSide));
        boolean[] visited = new boolean[9];
        int cell = start, incoming = startSide, count = 0;
        while (cell >= 0) {
            if (visited[cell] || entry[cell] < 0 || (hidden[cell] && choices[cell] == null)) break;
            int outgoing = chosenExit(cell, choices);
            if (incoming == entry[cell]) { /* 기차가 원래 입구로 진입 */ }
            else if (incoming == outgoing) outgoing = entry[cell];
            else break;
            visited[cell] = true;
            if (hidden[cell]) count++;
            points.add(new Position(cell % 3 + 0.5, cell / 3 + 0.5));
            points.add(edge(cell, outgoing));
            int next = neighbor(cell, outgoing);
            if (next < 0) {
                int total = 0; for (boolean h : hidden) if (h) total++;
                return new Journey(List.copyOf(points), cell == end && outgoing == endSide && count == total);
            }
            cell = next; incoming = (outgoing + 2) % 4;
        }
        return new Journey(List.copyOf(points), false);
    }
    public boolean accepts(Turn[] choices) { return trace(choices).success(); }
    public int solutionCount() { return countSolutions(0, new Turn[9]); }
    private int countSolutions(int cell, Turn[] choices) {
        if (cell == 9) return accepts(choices) ? 1 : 0;
        if (!hidden[cell]) return countSolutions(cell + 1, choices);
        int total = 0;
        for (Turn t : Turn.values()) { choices[cell] = t; total += countSolutions(cell + 1, choices); }
        return total;
    }
}
