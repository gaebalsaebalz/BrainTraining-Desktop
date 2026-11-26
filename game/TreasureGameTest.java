package brainclassroom.game;

import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public final class TreasureGameTest {
    private TreasureGameTest() {
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicLong timeMillis = new AtomicLong();
            TimedTrainingSession session = new TimedTrainingSession(timeMillis::get);
            TreasureGame game = new TreasureGame(session, new Random(450L));
            try {
                game.setSize(780, 850);
                layoutTree(game);
                check("움직이는 도형 찾기 게임".equals(
                        game.getAccessibleContext().getAccessibleName()), "게임 접근성 이름");
                call(game, "startGame");
                check(session.isPlaying(), "UI에서 60초 공유 세션 시작");
                check(!((JButton) get(game, "start")).isEnabled(), "진행 중 중복 시작 차단");
                check(((Timer) get(game, "motion")).isRunning(), "시작하면 도형 이동 타이머 실행");

                JPanel board = board(game);
                check(shapeCount(board) == 6, "쉬움은 움직이는 도형 6개");
                check("움직이는 도형 판".equals(
                                board.getAccessibleContext().getAccessibleName())
                                && board.getAccessibleContext().getAccessibleDescription()
                                        .contains("도형이 움직이며 선택할 수 있습니다"),
                        "움직이는 판 접근성 이름과 상태 설명");

                TreasurePuzzle firstPuzzle = puzzle(game);
                Point before = shapeCenter(board, firstPuzzle.correctIndex());
                call(game, "advanceMotion");
                call(game, "advanceMotion");
                Point after = shapeCenter(board, firstPuzzle.correctIndex());
                check(!before.equals(after), "도형이 프레임마다 이동");
                verifyWallBounce(game, board);

                clickCorrect(game);
                check(session.correctCount() == 1 && session.score() == 10,
                        "쉬움 정답과 점수 반영");
                check((boolean) get(game, "showingResult"), "클릭 즉시 정오답 표시");
                check(!((Timer) get(game, "motion")).isRunning(), "결과 중 도형 이동 일시 정지");
                clickBoard(board, shapeCenter(board, puzzle(game).correctIndex()));
                check(session.correctCount() == 1, "결과 표시 중 중복 입력 차단");
                advance(game);

                clickWrong(game);
                check(session.levelIndex() == 0 && session.levelCorrectCount() == 1,
                        "쉬움 오답 뒤에도 첫 정답 누적 유지");
                advance(game);
                clickCorrect(game);
                check(session.levelIndex() == 1, "쉬움 비연속 정답 2개 뒤 보통 승급");
                check(((JComboBox<?>) get(game, "level")).getSelectedIndex() == 1,
                        "화면 난이도도 보통으로 변경");
                advance(game);
                check(shapeCount(board) == 9, "보통은 움직이는 도형 9개");
                check(puzzle(game).rule() == TreasurePuzzle.Rule.SHAPE,
                        "보통은 모양 조건");

                for (int round = 0; round < 2; round++) {
                    clickCorrect(game);
                    if (round < 1) {
                        advance(game);
                    }
                }
                check(session.levelIndex() == 2, "보통 정답 2개 뒤 어려움 승급");
                advance(game);
                check(shapeCount(board) == 12, "어려움은 움직이는 도형 12개");
                check(puzzle(game).rule() == TreasurePuzzle.Rule.COLOR
                                || puzzle(game).rule() == TreasurePuzzle.Rule.SHAPE,
                        "어려움도 색 또는 모양 하나만 제시");

                clickCorrect(game);
                check(session.levelIndex() == 2 && session.levelCorrectCount() == 1,
                        "어려움에서 계속 문제 풀이");
                advance(game);
                clickWrong(game);
                check(session.levelCorrectCount() == 1, "오답 뒤에도 어려움 정답 누적 유지");
                check((boolean) get(game, "showingResult"), "오답도 즉시 결과 표시");

                render(game);

                timeMillis.set(TimedTrainingSession.SESSION_DURATION_MILLIS);
                call(game, "updateClock");
                check(!session.isPlaying(), "정확히 60초 경계에서 종료");
                check(!((Timer) get(game, "clock")).isRunning()
                                && !((Timer) get(game, "advance")).isRunning()
                                && !((Timer) get(game, "motion")).isRunning(),
                        "시간 종료 시 모든 타이머 정리");
                game.stopGame();
                check(!((Timer) get(game, "clock")).isRunning()
                                && !((Timer) get(game, "advance")).isRunning()
                                && !((Timer) get(game, "motion")).isRunning(),
                        "stopGame으로 모든 타이머 정리");
                System.out.println("PASS: moving-shape click, wall bounce, promotion, timeout, "
                        + "rendering and accessibility");
            } catch (Exception error) {
                throw new RuntimeException(error);
            } finally {
                game.stopGame();
            }
        });
    }

    private static void verifyWallBounce(TreasureGame game, JPanel board) throws Exception {
        @SuppressWarnings("unchecked")
        List<Object> movingShapes = (List<Object>) get(board, "movingShapes");
        Object moving = movingShapes.getFirst();
        set(moving, "centerX", 0.0);
        set(moving, "velocityX", -Math.abs((double) get(moving, "velocityX")));
        call(game, "advanceMotion");
        check((double) get(moving, "centerX") > 0
                        && (double) get(moving, "velocityX") > 0,
                "도형이 왼쪽 벽에서 반사");
    }

    private static void clickCorrect(TreasureGame game) throws Exception {
        TreasurePuzzle puzzle = puzzle(game);
        JPanel board = board(game);
        clickBoard(board, shapeCenter(board, puzzle.correctIndex()));
        check((boolean) get(game, "showingResult"), "정답 결과 표시");
    }

    private static void clickWrong(TreasureGame game) throws Exception {
        TreasurePuzzle puzzle = puzzle(game);
        int wrongIndex = puzzle.correctIndex() == 0 ? 1 : 0;
        JPanel board = board(game);
        clickBoard(board, shapeCenter(board, wrongIndex));
    }

    private static void clickBoard(JPanel board, Point point) {
        board.dispatchEvent(new MouseEvent(board, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, point.x, point.y, 1, false,
                MouseEvent.BUTTON1));
    }

    private static void advance(TreasureGame game) throws Exception {
        ((Timer) get(game, "advance")).stop();
        call(game, "advancePuzzle");
        check(!(boolean) get(game, "showingResult"), "다음 움직이는 도형 문제 제시");
        check(((Timer) get(game, "motion")).isRunning(), "다음 문제에서 이동 재개");
    }

    private static TreasurePuzzle puzzle(TreasureGame game) throws Exception {
        return (TreasurePuzzle) get(game, "puzzle");
    }

    private static JPanel board(TreasureGame game) throws Exception {
        return (JPanel) get(game, "board");
    }

    private static int shapeCount(JPanel board) throws Exception {
        return (int) callWithResult(board, "shapeCount", new Class<?>[0]);
    }

    private static Point shapeCenter(JPanel board, int index) throws Exception {
        return (Point) callWithResult(board, "shapeCenter", new Class<?>[] {int.class}, index);
    }

    private static void render(TreasureGame game) {
        game.setSize(780, 850);
        layoutTree(game);
        BufferedImage image = new BufferedImage(780, 850, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        game.paint(graphics);
        graphics.dispose();
        int opaqueSamples = 0;
        for (int y = 20; y < image.getHeight(); y += 41) {
            for (int x = 20; x < image.getWidth(); x += 41) {
                if ((image.getRGB(x, y) >>> 24) != 0) {
                    opaqueSamples++;
                }
            }
        }
        check(opaqueSamples > 100, "헤드리스 움직이는 도형 화면 렌더링");
    }

    private static void layoutTree(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container nested) {
                layoutTree(nested);
            }
        }
    }

    private static Object get(Object target, String fieldName) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void set(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void call(Object target, String methodName) throws Exception {
        callWithResult(target, methodName, new Class<?>[0]);
    }

    private static Object callWithResult(Object target, String methodName,
            Class<?>[] parameterTypes, Object... arguments) throws Exception {
        Method method = target.getClass().getDeclaredMethod(methodName, parameterTypes);
        method.setAccessible(true);
        return method.invoke(target, arguments);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
