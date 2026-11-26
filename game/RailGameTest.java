package brainclassroom.game;

import java.lang.reflect.*;
import javax.swing.*;

public class RailGameTest {
    static Object get(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(o);
    }
    static void set(Object o, String name, Object value) throws Exception {
        Field f = o.getClass().getDeclaredField(name); f.setAccessible(true); f.set(o, value);
    }
    static void call(Object o, String name) throws Exception {
        Method m = o.getClass().getDeclaredMethod(name); m.setAccessible(true); m.invoke(o);
    }
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static void choose(RailGame game, RailPuzzle.Turn answer) throws Exception {
        Method m = RailGame.class.getDeclaredMethod("choose", RailPuzzle.Turn.class);
        m.setAccessible(true); m.invoke(game, answer);
    }
    static void fill(RailGame game, boolean correct) throws Exception {
        RailPuzzle p = (RailPuzzle) get(game, "puzzle");
        int count = ((JComboBox<?>) get(game, "level")).getSelectedIndex() + 1;
        for (int i = 0; i < count; i++) {
            int selected = (int) get(game, "selected");
            RailPuzzle.Turn answer = p.answer(selected);
            if (!correct && i == count - 1) answer = RailPuzzle.Turn.values()[(answer.ordinal() + 1) % 3];
            choose(game, answer);
            check(((RailPuzzle.Turn[]) get(game, "answers"))[selected] == answer);
            check((boolean) get(game, "running") == (i == count - 1));
        }
        check(((RailPuzzle.Journey) get(game, "journey")).success() == correct);
    }
    static void arrive(RailGame game) throws Exception {
        set(game, "trainStartedMillis", System.currentTimeMillis() - 10_000L);
        call(game, "tick"); check((boolean) get(game, "showingResult"));
        check(!(boolean) get(game, "running"));
    }
    static void render(RailGame game) throws Exception {
        JPanel board = (JPanel) get(game, "board"); board.setSize(730, 570);
        var image = new java.awt.image.BufferedImage(730, 570, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics(); board.paint(graphics); graphics.dispose();
    }
    static void checkQuarterView(RailGame game) throws Exception {
        JPanel board = (JPanel) get(game, "board");
        Method shape = board.getClass().getDeclaredMethod("tileShape", int.class); shape.setAccessible(true);
        Method projectionMethod = board.getClass().getDeclaredMethod("projection");
        projectionMethod.setAccessible(true);
        Method edge = board.getClass().getDeclaredMethod("edge", int.class, int.class);
        edge.setAccessible(true);
        Method unitMethod = board.getClass().getDeclaredMethod("unit");
        unitMethod.setAccessible(true);
        RailPuzzle puzzle = (RailPuzzle) get(game, "puzzle");
        for (int[] size : new int[][]{{660, 430}, {730, 570}, {1000, 700}}) {
            board.setSize(size[0], size[1]);
            for (int i = 0; i < 9; i++) {
                java.awt.Shape tile = (java.awt.Shape) shape.invoke(board, i);
                var bounds = tile.getBounds2D();
                check(bounds.getMinX() >= 0 && bounds.getMaxX() <= size[0]);
                check(bounds.getMinY() >= 0 && bounds.getMaxY() <= size[1]);
                check(!tile.contains(bounds.getMinX() + 1, bounds.getMinY() + 1));
                if (puzzle.hidden[i]) {
                    board.dispatchEvent(new java.awt.event.MouseEvent(board, java.awt.event.MouseEvent.MOUSE_PRESSED,
                            0, 0, (int) bounds.getCenterX(), (int) bounds.getCenterY(), 1, false));
                    check((int) get(game, "selected") == i);
                }
            }
            int unit = (int) unitMethod.invoke(board);
            java.awt.geom.Point2D start = (java.awt.geom.Point2D)
                    edge.invoke(board, puzzle.start, puzzle.startSide);
            java.awt.geom.Point2D end = (java.awt.geom.Point2D)
                    edge.invoke(board, puzzle.end, puzzle.endSide);
            RailPuzzle.Turn[] answers = new RailPuzzle.Turn[9];
            for (int cell : puzzle.path) if (puzzle.hidden[cell]) answers[cell] = puzzle.answer(cell);
            var route = puzzle.trace(answers).points();
            var first = route.getFirst(); var last = route.getLast();
            // 실제 이동의 출발·도착이 그려진 선로 경계와 같아야 점프하거나 허공을 달리지 않는다.
            check(start.distance((size[0] - 3 * unit) / 2 + first.x() * unit,
                    (size[1] - 3 * unit) / 2 + first.y() * unit) < 0.001);
            check(end.distance((size[0] - 3 * unit) / 2 + last.x() * unit,
                    (size[1] - 3 * unit) / 2 + last.y() * unit) < 0.001);
            java.awt.geom.AffineTransform projection = (java.awt.geom.AffineTransform)
                    projectionMethod.invoke(board);
            for (java.awt.geom.Point2D point : new java.awt.geom.Point2D[] {start, end}) {
                java.awt.geom.Point2D screen = projection.transform(point, null);
                check(screen.getX() >= 9 && screen.getX() <= size[0] - 9);
                check(screen.getY() >= 9 && screen.getY() <= size[1] - 9);
            }
        }
        board.setSize(730, 570);
        var image = new java.awt.image.BufferedImage(730, 570, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        graphics.setColor(new java.awt.Color(243, 247, 240)); graphics.fillRect(0, 0, 730, 570);
        board.paint(graphics); graphics.dispose();
        java.io.File output = new java.io.File("build/rail-quarter-preview.png");
        java.io.File parent = output.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new java.io.IOException("미리보기 폴더를 만들 수 없습니다: " + parent);
        }
        javax.imageio.ImageIO.write(image, "png", output);
    }
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            java.util.concurrent.atomic.AtomicLong currentTimeMillis = new java.util.concurrent.atomic.AtomicLong();
            RailGameSession session = new RailGameSession(currentTimeMillis::get);
            RailGame game = new RailGame(session);
            try {
                ((java.util.Random) get(game, "random")).setSeed(97);
                call(game, "startGame");
                checkTreesDoNotCoverTracks(game);
                checkQuarterView(game);
                long deadlineMillis = session.deadlineMillis();
                for (int round = 0; round < 11; round++) {
                    render(game); fill(game, true); render(game);
                    choose(game, RailPuzzle.Turn.LEFT); // 이동 중 추가 입력 무시
                    arrive(game); render(game);
                    check(session.correctCount() == round + 1);
                    call(game, "tick"); check(session.correctCount() == round + 1);
                    call(game, "advancePuzzle");
                    check(((JComboBox<?>) get(game, "level")).getSelectedIndex()
                            == Math.min(2, (round + 1) / 2));
                    check(session.deadlineMillis() == deadlineMillis);
                    check(session.isPlaying());
                }
                fill(game, false); arrive(game); render(game);
                check(session.levelCorrectCount() == 7);
                check(session.correctCount() == 11);
                call(game, "advancePuzzle");
                check(((JComboBox<?>) get(game, "level")).getSelectedIndex() == 2);
                fill(game, true);
                currentTimeMillis.set(deadlineMillis); call(game, "tick");
                check(!session.isPlaying());
                check(session.correctCount() == 11);
                check(!((Timer) get(game, "train")).isRunning());
                call(game, "startGame"); fill(game, true); arrive(game);
                currentTimeMillis.set(session.deadlineMillis()); call(game, "advancePuzzle");
                check(!session.isPlaying());
                check(!((Timer) get(game, "advance")).isRunning());
                for (JButton button : (JButton[]) get(game, "choices")) check(button.getIcon() != null && button.getText().isEmpty());
                System.out.println("PASS: icon choices, immediate placement, actual route, O/X, progression, hard continuation, 60s deadline, timeout and rendering");
            } catch (Exception ex) { throw new RuntimeException(ex); }
            finally {
                game.stopGame();
            }
        });
    }

    private static void checkTreesDoNotCoverTracks(RailGame game) throws Exception {
        JPanel board = (JPanel) get(game, "board");
        Method tileShape = board.getClass().getDeclaredMethod("tileShape", int.class);
        tileShape.setAccessible(true);
        RailPuzzle original = (RailPuzzle) get(game, "puzzle");
        try {
            for (int[] size : new int[][] {{660, 430}, {730, 570}}) {
                board.setSize(size[0], size[1]);
                for (int seed = 0; seed < 20; seed++) {
                    RailPuzzle puzzle = new RailPuzzle(3, new java.util.Random(seed));
                    set(game, "puzzle", puzzle);
                    var image = new java.awt.image.BufferedImage(size[0], size[1],
                            java.awt.image.BufferedImage.TYPE_INT_RGB);
                    var graphics = image.createGraphics();
                    board.paint(graphics);
                    graphics.dispose();
                    for (int cell : puzzle.path) {
                        java.awt.Shape shape = (java.awt.Shape) tileShape.invoke(board, cell);
                        var bounds = shape.getBounds();
                        for (int y = bounds.y + 2; y < bounds.y + bounds.height - 2; y++) {
                            for (int x = bounds.x + 2; x < bounds.x + bounds.width - 2; x++) {
                                if (!shape.contains(x + 0.5, y + 0.5)) continue;
                                int rgb = image.getRGB(x, y) & 0xffffff;
                                check(rgb != 0x2a6b44 && rgb != 0x3f8d53 && rgb != 0x745635);
                            }
                        }
                    }
                }
            }
        } finally {
            set(game, "puzzle", original);
        }
    }
}
