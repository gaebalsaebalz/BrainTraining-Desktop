package brainclassroom.game;

import brainclassroom.game.ReverseMemoryPuzzle.MemoryIcon;
import java.awt.Component;
import java.awt.Container;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public final class ReverseMemoryGameTest {
    private ReverseMemoryGameTest() {
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicLong time = new AtomicLong();
            TimedTrainingSession session = new TimedTrainingSession(time::get);
            ReverseMemoryGame game = new ReverseMemoryGame(session, new Random(91L));
            try {
                call(game, "startGame");
                check(session.isPlaying(), "UI에서 공유 세션 시작");
                check((boolean) get(game, "presenting"), "새 문제 아이콘 제시 시작");
                check((int) get(game, "revealedIconCount") == 1,
                        "첫 아이콘은 왼쪽에서 즉시 제시");
                Timer presentation = (Timer) get(game, "presentation");
                check(presentation.getDelay() == 1_000 && presentation.isRepeats(),
                        "아이콘을 1초 간격으로 차례대로 제시");
                JButton[] choiceButtons = (JButton[]) get(game, "choiceButtons");
                check(choiceButtons.length == 6, "최대 아이콘 선택 버튼 6개");
                check(visibleChoiceCount(choiceButtons) == 4,
                        "쉬움 아이콘 선택 버튼 4개 표시");
                check(((JPanel) get(game, "choicesPanel")).getComponentCount() == 4,
                        "쉬움 선택판에 버튼 4개만 배치");
                ReverseMemoryPuzzle easyPuzzle = (ReverseMemoryPuzzle) get(game, "puzzle");
                check(easyPuzzle.answer().size() == 3,
                        "쉬움에서 사용자가 채우는 입력칸 3개");
                check(!choiceButtons[0].isEnabled(), "순차 제시 중 아이콘 입력 차단");
                check(findNamed(game, "reverse-memory-submit") == null,
                        "거꾸로 입력 완료 버튼 제거");

                reveal(game);
                check(choiceButtons[0].isEnabled(), "전체 아이콘이 사라진 뒤 선택지 활성화");
                ReverseMemoryPuzzle first = (ReverseMemoryPuzzle) get(game, "puzzle");
                buttonFor(game, first.answer().getFirst()).doClick();
                ((JButton) get(game, "backspace")).doClick();
                check(((List<?>) get(game, "entered")).isEmpty(), "한 아이콘 지우기");
                buttonFor(game, first.answer().getFirst()).doClick();
                ((JButton) get(game, "clear")).doClick();
                check(((List<?>) get(game, "entered")).isEmpty(), "전체 입력 초기화");

                solve(game);
                check(session.correctCount() == 1 && session.levelCorrectCount() == 1,
                        "쉬움 첫 역순 정답 누적");
                advance(game);
                reveal(game);
                solveWrong(game);
                check(session.levelIndex() == 0 && session.levelCorrectCount() == 1,
                        "쉬움 오답 뒤에도 첫 정답 누적 유지");
                advance(game);
                reveal(game);
                solve(game);
                advance(game);
                check(session.levelIndex() == 1, "쉬움 비연속 정답 2개 뒤 보통 승급");
                check(((javax.swing.JComboBox<?>) get(game, "level")).getSelectedIndex() == 1,
                        "화면 난이도도 보통으로 갱신");

                for (int round = 0; round < 2; round++) {
                    reveal(game);
                    solve(game);
                    advance(game);
                }
                check(session.levelIndex() == 2, "보통 정답 2개 뒤 어려움 승급");
                check(visibleChoiceCount(choiceButtons) == 6,
                        "어려움 아이콘 선택 버튼 6개 표시");
                JPanel choicesPanel = (JPanel) get(game, "choicesPanel");
                check(choicesPanel.getComponentCount() == 6
                                && choicesPanel.getLayout() instanceof GridLayout layout
                                && layout.getRows() == 2 && layout.getColumns() == 3,
                        "어려움 아이콘 선택 버튼 3열 2행 배치");
                for (int round = 0; round < 2; round++) {
                    reveal(game);
                    solve(game);
                    advance(game);
                }
                check(session.levelIndex() == 2 && session.levelCorrectCount() == 2,
                        "어려움에서는 계속 어려운 문제 제공");

                reveal(game);
                solveWrong(game);
                check(session.levelCorrectCount() == 2, "어려움 오답 뒤에도 정답 누적 유지");
                advance(game);

                JPanel board = (JPanel) get(game, "board");
                board.setSize(710, 380);
                BufferedImage image = new BufferedImage(710, 380, BufferedImage.TYPE_INT_ARGB);
                var graphics = image.createGraphics();
                board.paint(graphics);
                graphics.dispose();
                check(board.getAccessibleContext().getAccessibleDescription() != null,
                        "기억판 접근성 설명");
                check(game.getAccessibleContext().getAccessibleName() != null
                                && ((javax.swing.JComboBox<?>) get(game, "level"))
                                        .getAccessibleContext().getAccessibleName() != null,
                        "게임과 난이도 선택 접근성 이름");

                reveal(game);
                time.set(TimedTrainingSession.SESSION_DURATION_MILLIS);
                call(game, "updateClock");
                check(!session.isPlaying() && !choiceButtons[0].isEnabled(),
                        "60초 경계에서 입력 차단");
                check(!((Timer) get(game, "clock")).isRunning()
                                && !((Timer) get(game, "presentation")).isRunning()
                                && !((Timer) get(game, "advance")).isRunning(),
                        "시간 종료 시 모든 타이머 정리");
                call(game, "startGame");
                check(((Timer) get(game, "clock")).isRunning()
                                && ((Timer) get(game, "presentation")).isRunning(),
                        "재시작 시 시계와 제시 타이머 시작");
                game.stopGame();
                check(!((Timer) get(game, "clock")).isRunning()
                                && !((Timer) get(game, "presentation")).isRunning()
                                && !((Timer) get(game, "advance")).isRunning(),
                        "stopGame은 모든 타이머 정리");
                System.out.println("PASS: reverse-memory icon presentation, level choices, "
                        + "automatic judging, promotion, timeout and rendering");
            } catch (Exception error) {
                throw new RuntimeException(error);
            } finally {
                game.stopGame();
            }
        });
    }

    private static void reveal(ReverseMemoryGame game) throws Exception {
        Timer timer = (Timer) get(game, "presentation");
        timer.stop();
        ReverseMemoryPuzzle puzzle = (ReverseMemoryPuzzle) get(game, "puzzle");
        int previousCount = (int) get(game, "revealedIconCount");
        check(previousCount == 1, "새 문제의 첫 아이콘만 먼저 표시");
        check(!((JButton[]) get(game, "choiceButtons"))[0].isEnabled(),
                "첫 아이콘 공개 중 입력 차단");
        while ((int) get(game, "revealedIconCount") < puzzle.sequence().size()) {
            call(game, "advancePresentation");
            int currentCount = (int) get(game, "revealedIconCount");
            check(currentCount == previousCount + 1,
                    "1초 간격마다 왼쪽부터 아이콘 하나 추가");
            check((boolean) get(game, "presenting"),
                    "마지막 아이콘을 공개한 직후에도 제시 유지");
            check(!((JButton[]) get(game, "choiceButtons"))[0].isEnabled(),
                    "마지막 아이콘의 1초 기억 시간까지 입력 차단");
            previousCount = currentCount;
        }
        timer.restart();
        check(timer.isRunning(), "마지막 아이콘의 1초 표시 타이머 실행");
        call(game, "advancePresentation");
        check(!(boolean) get(game, "presenting"), "제시 종료 뒤 입력 단계");
        check(!timer.isRunning(), "마지막 아이콘 표시 1초 뒤 제시 타이머 종료");
        JPanel board = (JPanel) get(game, "board");
        check(board.getAccessibleContext().getAccessibleDescription()
                        .contains("오른쪽에서 왼쪽"),
                "입력 방향 접근성 안내");
    }

    private static void solve(ReverseMemoryGame game) throws Exception {
        ReverseMemoryPuzzle puzzle = (ReverseMemoryPuzzle) get(game, "puzzle");
        for (MemoryIcon memoryIcon : puzzle.answer()) {
            buttonFor(game, memoryIcon).doClick();
        }
        int expectedSize = puzzle.answer().size();
        ((JButton[]) get(game, "choiceButtons"))[0].doClick();
        check(((List<?>) get(game, "entered")).size() == expectedSize,
                "정답 길이를 넘는 아이콘 입력 차단");
        check((boolean) get(game, "showingResult"), "마지막 입력 직후 정답 결과 표시");
    }

    private static void solveWrong(ReverseMemoryGame game) throws Exception {
        ReverseMemoryPuzzle puzzle = (ReverseMemoryPuzzle) get(game, "puzzle");
        MemoryIcon wrongFirst = puzzle.choices().stream()
                .filter(memoryIcon -> memoryIcon != puzzle.answer().getFirst())
                .findFirst().orElseThrow();
        buttonFor(game, wrongFirst).doClick();
        for (int index = 1; index < puzzle.answer().size(); index++) {
            buttonFor(game, puzzle.answer().get(index)).doClick();
        }
        check((boolean) get(game, "showingResult"), "마지막 입력 직후 오답 결과 표시");
    }

    private static JButton buttonFor(ReverseMemoryGame game, MemoryIcon memoryIcon)
            throws Exception {
        ReverseMemoryPuzzle puzzle = (ReverseMemoryPuzzle) get(game, "puzzle");
        int choiceIndex = puzzle.choices().indexOf(memoryIcon);
        check(choiceIndex >= 0, "정답 아이콘이 현재 선택지에 포함됨");
        return ((JButton[]) get(game, "choiceButtons"))[choiceIndex];
    }

    private static int visibleChoiceCount(JButton[] choiceButtons) {
        int visible = 0;
        for (JButton button : choiceButtons) {
            if (button.isVisible()) {
                visible++;
            }
        }
        return visible;
    }

    private static Component findNamed(Component component, String name) {
        if (name.equals(component.getName())) {
            return component;
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                Component found = findNamed(child, name);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static void advance(ReverseMemoryGame game) throws Exception {
        Timer timer = (Timer) get(game, "advance");
        timer.stop();
        call(game, "advancePuzzle");
        check((boolean) get(game, "presenting"), "다음 문제 아이콘 제시");
    }

    private static Object get(Object target, String fieldName) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void call(Object target, String methodName) throws Exception {
        Method method = target.getClass().getDeclaredMethod(methodName);
        method.setAccessible(true);
        method.invoke(target);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
