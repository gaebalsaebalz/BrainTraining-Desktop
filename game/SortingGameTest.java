package brainclassroom.game;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import javax.accessibility.AccessibleContext;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public final class SortingGameTest {
    private SortingGameTest() {
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        AtomicLong now = new AtomicLong(10_000L);
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                runUiChecks(now);
            } catch (Throwable error) {
                failure[0] = error;
            }
        });
        if (failure[0] instanceof AssertionError assertionError) {
            throw assertionError;
        }
        if (failure[0] != null) {
            throw new RuntimeException(failure[0]);
        }
        System.out.println(
                "PASS: sorting rail drag, doll trailer, promotion, timeout and rendering");
    }

    private static void runUiChecks(AtomicLong now) throws Exception {
        TimedTrainingSession session = new TimedTrainingSession(now::get);
        SortingGame game = new SortingGame(session, new Random(772_031L));
        check(game.getTopLevelAncestor() == null, "게임은 단독 JPanel로 생성");
        check("장난감 분류 공장 게임".equals(accessibleName(game)), "게임 접근성 이름");
        check(accessibleName(named(game, "sorting-level")) != null, "난이도 접근성 이름");
        check(accessibleName(named(game, "sorting-start")) != null, "시작 접근성 이름");
        check(accessibleName(named(game, "sorting-rule")) != null, "규칙 접근성 이름");

        game.setSize(game.getPreferredSize());
        layoutTree(game);
        JPanel board = (JPanel) named(game, "sorting-rail-board");
        check(accessibleName(board).contains("레일"), "레일 보드 접근성 이름");
        check(board.getComponentCount() == 0 && namedOrNull(game, "sorting-options") == null,
                "출구는 글자 버튼 없이 그림으로만 표시");
        check(accessibleDescription(board).contains("왼쪽")
                        && accessibleDescription(board).contains("오른쪽"),
                "보이지 않는 출구 접근성 설명");

        dragToExit(board, puzzle(game).correctIndex());
        check(session.correctCount() == 0, "시작 전 드래그 미집계");
        assertRendered(game);

        button(game, "sorting-start").doClick(0);
        check(session.isPlaying() && session.remainingSeconds() == 60, "60초 게임 시작");
        check(((Timer) field(game, "clock")).isRunning(), "제한시간 타이머 시작");
        SortingPuzzle first = puzzle(game);
        check(first.difficulty() == 1 && first.rule() == SortingPuzzle.Rule.COLOR
                        && first.options().size() == 2,
                "쉬움은 그림 출구 두 개의 색깔 규칙");

        beginDrag(board, new Point(24, board.getHeight() - 24));
        check((boolean) field(board, "dragging")
                        && field(board, "dragPoint") instanceof Point,
                "분기점에서 드래그하면 임시 레일 표시 상태");
        release(board, new Point(24, board.getHeight() - 24));
        check(session.correctCount() == 0 && (int) field(game, "selectedIndex") == -1,
                "출구 밖에 놓으면 미제출");
        check(label(game, "sorting-hint").getText().contains("출구"),
                "유효하지 않은 드롭 안내");

        int firstWrong = 1 - first.correctIndex();
        dragToExit(board, firstWrong);
        check(session.correctCount() == 0 && session.levelCorrectCount() == 0,
                "오답 출구는 정답 누적 없음");
        check(label(game, "sorting-hint").getText().contains("다른 출구"),
                "즉시 오답 안내");
        check(((Timer) field(game, "trailerAnimation")).isRunning(),
                "선택 뒤 트레일러 이동 시작");
        int selectedBeforeDuplicate = (int) field(game, "selectedIndex");
        dragToExit(board, first.correctIndex());
        check((int) field(game, "selectedIndex") == selectedBeforeDuplicate
                        && session.correctCount() == 0,
                "트레일러 이동 중 중복 드래그 차단");
        assertRendered(game);
        finishRouteAndAdvance(game);

        answerCorrectAndAdvance(game);
        check(session.levelCorrectCount() == 1, "쉬움 첫 정답 누적");
        answerWrongAndAdvance(game);
        check(session.levelIndex() == 0 && session.levelCorrectCount() == 1,
                "쉬움 오답 뒤에도 첫 정답 유지");
        answerCorrectAndAdvance(game);
        check(session.levelIndex() == 1, "쉬움 비연속 정답 두 개 뒤 보통 승급");
        check(puzzle(game).difficulty() == 2
                        && puzzle(game).rule() == SortingPuzzle.Rule.SHAPE,
                "보통은 곰·로봇 모양 규칙");
        check(accessibleDescription(board).contains("곰인형")
                        && accessibleDescription(board).contains("로봇인형"),
                "보통 출구 접근성 설명에 곰과 로봇 포함");

        for (int answer = 0; answer < 2; answer++) {
            answerCorrectAndAdvance(game);
        }
        check(session.levelIndex() == 2 && puzzle(game).difficulty() == 3,
                "보통 정답 두 개 뒤 어려움 승급");

        for (int answer = 0; answer < 4; answer++) {
            SortingPuzzle.Rule before = puzzle(game).rule();
            answerCorrectAndAdvance(game);
            SortingPuzzle.Rule after = puzzle(game).rule();
            check(after != before, "어려움은 문제마다 색깔·모양 규칙 전환");
            check(session.levelIndex() == 2, "어려움 단계 계속 진행");
        }
        check(session.correctCount() == 8, "정답 수 누적");
        check(label(game, "sorting-stats").getText().contains("어려움"),
                "현재 단계 표시");
        assertRendered(game);

        SortingPuzzle running = puzzle(game);
        dragToExit(board, running.correctIndex());
        check(((Timer) field(game, "trailerAnimation")).isRunning(),
                "종료 검사 전 트레일러 애니메이션 실행");
        game.stopGame();
        check(!((Timer) field(game, "clock")).isRunning()
                        && !((Timer) field(game, "advance")).isRunning()
                        && !((Timer) field(game, "trailerAnimation")).isRunning(),
                "stopGame이 세 타이머 정리");

        game.startGame(0);
        check(session.levelIndex() == 0 && session.levelCorrectCount() == 0,
                "공개 시작 API가 난이도와 단계 정답 초기화");
        boolean invalidLevelRejected = false;
        try {
            game.startGame(3);
        } catch (IllegalArgumentException expected) {
            invalidLevelRejected = true;
        }
        check(invalidLevelRejected, "지원하지 않는 시작 난이도 거부");

        now.set(70_000L);
        invoke(game, "updateClock");
        check(!session.isPlaying(), "정확히 60초 경계에서 만료");
        check(label(game, "sorting-stats").getText().contains("시간 종료"),
                "만료 결과 표시");
        check(button(game, "sorting-start").isEnabled(), "만료 뒤 다시 시작 가능");
        check(((JComboBox<?>) named(game, "sorting-level")).isEnabled(),
                "만료 뒤 난이도 다시 선택 가능");
        int answersAtTimeout = session.correctCount();
        dragToExit(board, puzzle(game).correctIndex());
        check(session.correctCount() == answersAtTimeout, "만료 뒤 드래그 입력 차단");
    }

    private static void answerCorrectAndAdvance(SortingGame game) throws Exception {
        JPanel board = (JPanel) named(game, "sorting-rail-board");
        dragToExit(board, puzzle(game).correctIndex());
        check(label(game, "sorting-hint").getText().contains("정답"), "즉시 정답 안내");
        finishRouteAndAdvance(game);
    }

    private static void answerWrongAndAdvance(SortingGame game) throws Exception {
        JPanel board = (JPanel) named(game, "sorting-rail-board");
        int wrong = 1 - puzzle(game).correctIndex();
        dragToExit(board, wrong);
        check(label(game, "sorting-hint").getText().contains("다른 출구"), "즉시 오답 안내");
        finishRouteAndAdvance(game);
    }

    private static void finishRouteAndAdvance(SortingGame game) throws Exception {
        Timer animation = (Timer) field(game, "trailerAnimation");
        for (int frame = 0; frame < 60 && animation.isRunning(); frame++) {
            invoke(game, "animateTrailer");
        }
        check(!animation.isRunning(), "트레일러가 선택 출구에 도착");
        Timer advance = (Timer) field(game, "advance");
        check(advance.isRunning(), "도착 뒤 다음 문제 전환 예약");
        advance.stop();
        invoke(game, "advancePuzzle");
    }

    private static void dragToExit(JPanel board, int exitIndex) throws Exception {
        Point destination = (Point) invokeResult(board, "exitDropPoint",
                new Class<?>[] {int.class}, exitIndex);
        beginDrag(board, destination);
        release(board, destination);
    }

    private static void beginDrag(JPanel board, Point destination) throws Exception {
        Point junction = (Point) invokeResult(board, "junctionPoint", new Class<?>[0]);
        dispatch(board, MouseEvent.MOUSE_PRESSED, junction, InputEvent.BUTTON1_DOWN_MASK,
                MouseEvent.BUTTON1);
        dispatch(board, MouseEvent.MOUSE_DRAGGED, destination,
                InputEvent.BUTTON1_DOWN_MASK, MouseEvent.NOBUTTON);
    }

    private static void release(JPanel board, Point destination) {
        dispatch(board, MouseEvent.MOUSE_RELEASED, destination, 0, MouseEvent.BUTTON1);
    }

    private static void dispatch(Component component, int id, Point point,
            int modifiers, int button) {
        component.dispatchEvent(new MouseEvent(component, id, System.currentTimeMillis(),
                modifiers, point.x, point.y, 1, false, button));
    }

    private static SortingPuzzle puzzle(SortingGame game) throws Exception {
        return (SortingPuzzle) field(game, "puzzle");
    }

    private static AbstractButton button(Container root, String name) {
        Component component = named(root, name);
        check(component instanceof AbstractButton, name + " 버튼 검색");
        return (AbstractButton) component;
    }

    private static JLabel label(Container root, String name) {
        Component component = named(root, name);
        check(component instanceof JLabel, name + " 레이블 검색");
        return (JLabel) component;
    }

    private static Component named(Container root, String name) {
        Component found = namedOrNull(root, name);
        if (found == null) {
            throw new AssertionError("구성 요소를 찾을 수 없음: " + name);
        }
        return found;
    }

    private static Component namedOrNull(Container root, String name) {
        if (name.equals(root.getName())) {
            return root;
        }
        for (Component child : root.getComponents()) {
            if (name.equals(child.getName())) {
                return child;
            }
            if (child instanceof Container container) {
                Component found = namedOrNull(container, name);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static void layoutTree(Container root) {
        root.doLayout();
        for (Component child : root.getComponents()) {
            if (child instanceof Container container) {
                layoutTree(container);
            }
        }
    }

    private static void assertRendered(SortingGame game) {
        BufferedImage image = new BufferedImage(game.getWidth(), game.getHeight(),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            game.printAll(graphics);
        } finally {
            graphics.dispose();
        }
        Set<Integer> colors = new HashSet<>();
        for (int y = 0; y < image.getHeight(); y += 4) {
            for (int x = 0; x < image.getWidth(); x += 4) {
                colors.add(image.getRGB(x, y));
            }
        }
        check(colors.size() > 100, "인형·트레일러·레일 화면 렌더링");
    }

    private static String accessibleName(Component component) {
        AccessibleContext context = component.getAccessibleContext();
        return context == null ? null : context.getAccessibleName();
    }

    private static String accessibleDescription(Component component) {
        AccessibleContext context = component.getAccessibleContext();
        return context == null ? null : context.getAccessibleDescription();
    }

    private static Object field(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void invoke(Object target, String name) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(target);
    }

    private static Object invokeResult(Object target, String name,
            Class<?>[] parameterTypes, Object... arguments) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name, parameterTypes);
        method.setAccessible(true);
        return method.invoke(target, arguments);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
