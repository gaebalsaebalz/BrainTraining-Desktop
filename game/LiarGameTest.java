package brainclassroom.game;

import java.awt.GridLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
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

public final class LiarGameTest {
    private LiarGameTest() {
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        AtomicLong nowMillis = new AtomicLong();
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                runChecks(nowMillis);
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
        System.out.println("PASS: liar UI bear/robot dolls, answers, promotion, timeout and rendering");
    }

    private static void runChecks(AtomicLong nowMillis) throws Exception {
        TimedTrainingSession session = new TimedTrainingSession(nowMillis::get);
        LiarGame game = new LiarGame(session, new Random(18_021L));
        try {
            check(game.getTopLevelAncestor() == null, "게임은 임베딩 가능한 JPanel");
            check("거짓말쟁이 찾기 게임".equals(accessibleName(game)), "게임 접근성 이름");
            check(label(game, "liar-instruction").getText().contains("한 인형만"),
                    "한 인형만 거짓말한다는 전제 표시");
            check(accessibleName(label(game, "liar-instruction")).contains("같은 줄"),
                    "접근성 안내에 위치 기준 포함");
            check(dolls(game).getComponentCount() == 2, "쉬움은 인형 2개");
            check(!doll(game, 0).isEnabled() && !doll(game, 1).isEnabled(),
                    "시작 전 인형 선택 차단");
            assertDollsAccessible(game);
            assertRendered(game);

            button(game, "liar-start").doClick(0);
            check(session.isPlaying() && session.remainingSeconds() == 60, "60초 게임 시작");
            check(accessibleName(label(game, "liar-stats")).contains("남은 시간 60초"),
                    "남은 시간 접근성 정보 갱신");
            check(((Timer) field(game, "clock")).isRunning(), "제한시간 타이머 시작");
            check(!button(game, "liar-start").isEnabled(), "진행 중 중복 시작 차단");

            LiarPuzzle first = puzzle(game);
            int wrong = first.correctIndex() == 0 ? 1 : 0;
            doll(game, wrong).doClick(0);
            check(session.correctCount() == 0 && session.levelCorrectCount() == 0,
                    "오답은 점수와 단계 정답을 늘리지 않음");
            check(label(game, "liar-message").getText().contains("다시"), "즉시 오답 안내");
            check(accessibleName(label(game, "liar-message")).contains("다시"),
                    "오답 결과 접근성 정보 갱신");
            check(accessibleName(doll(game, first.correctIndex())).contains("정답인"),
                    "정답 인형 접근성 상태 표시");
            check(accessibleName(doll(game, wrong)).contains("선택한 오답"),
                    "선택한 오답 인형 접근성 상태 표시");
            check(!doll(game, wrong).isEnabled(), "판정 중 중복 입력 차단");
            advanceNow(game);

            answerCorrectAndAdvance(game);
            check(session.levelCorrectCount() == 1, "쉬움 첫 정답 누적");
            answerWrongAndAdvance(game);
            check(session.levelIndex() == 0 && session.levelCorrectCount() == 1,
                    "쉬움 오답 뒤에도 첫 정답 누적 유지");
            answerCorrectAndAdvance(game);
            check(session.levelIndex() == 1, "쉬움 비연속 정답 2개 뒤 보통 승급");
            check(dolls(game).getComponentCount() == 3, "보통은 인형 3개");
            assertDollsAccessible(game);

            for (int answer = 0; answer < 2; answer++) {
                answerCorrectAndAdvance(game);
            }
            check(session.levelIndex() == 2, "보통 정답 2개 뒤 어려움 승급");
            check(dolls(game).getComponentCount() == 4, "어려움은 인형 4개");
            GridLayout hardLayout = (GridLayout) dolls(game).getLayout();
            check(hardLayout.getRows() == 2 && hardLayout.getColumns() == 2,
                    "어려움은 인형을 2x2로 배치");
            assertDollsAccessible(game);
            check(accessibleName(doll(game, 0)).contains("윗줄 왼쪽")
                            && accessibleName(doll(game, 1)).contains("윗줄 오른쪽")
                            && accessibleName(doll(game, 2)).contains("아랫줄 왼쪽")
                            && accessibleName(doll(game, 3)).contains("아랫줄 오른쪽"),
                    "2x2 인형의 행과 열 접근성 위치 표시");

            answerCorrectAndAdvance(game);
            check(session.levelIndex() == 2 && session.levelCorrectCount() == 1,
                    "어려움에서 계속 문제 풀이");
            LiarPuzzle hard = puzzle(game);
            doll(game, hard.correctIndex() == 0 ? 1 : 0).doClick(0);
            check(session.levelCorrectCount() == 1, "어려움 오답도 정답 누적을 유지");
            assertRendered(game);

            nowMillis.set(TimedTrainingSession.SESSION_DURATION_MILLIS);
            invoke(game, "updateClock");
            check(!session.isPlaying(), "정확히 60초 경계에서 종료");
            check(label(game, "liar-stats").getText().contains("시간 종료"), "종료 결과 표시");
            check(accessibleName(label(game, "liar-stats")).contains("시간 종료"),
                    "종료 결과 접근성 정보 갱신");
            check(button(game, "liar-start").isEnabled(), "종료 뒤 다시 시작 가능");
            check(((JComboBox<?>) named(game, "liar-level")).isEnabled(),
                    "종료 뒤 난이도 선택 가능");
            for (int index = 0; index < dolls(game).getComponentCount(); index++) {
                check(!doll(game, index).isEnabled(), "시간 종료 후 인형 선택 차단");
            }
            check(!((Timer) field(game, "clock")).isRunning()
                            && !((Timer) field(game, "advance")).isRunning(),
                    "시간 종료 시 타이머 정리");
        } finally {
            game.stopGame();
            check(!((Timer) field(game, "clock")).isRunning()
                            && !((Timer) field(game, "advance")).isRunning(),
                    "stopGame으로 모든 타이머 정리");
        }
    }

    private static void answerCorrectAndAdvance(LiarGame game) throws Exception {
        LiarPuzzle current = puzzle(game);
        doll(game, current.correctIndex()).doClick(0);
        check(label(game, "liar-message").getText().contains("정답"), "즉시 정답 안내");
        advanceNow(game);
    }

    private static void answerWrongAndAdvance(LiarGame game) throws Exception {
        LiarPuzzle current = puzzle(game);
        int wrong = current.correctIndex() == 0 ? 1 : 0;
        doll(game, wrong).doClick(0);
        check(label(game, "liar-message").getText().contains("다시"), "즉시 오답 안내");
        advanceNow(game);
    }

    private static void advanceNow(LiarGame game) throws Exception {
        ((Timer) field(game, "advance")).stop();
        invoke(game, "advancePuzzle");
    }

    private static void assertDollsAccessible(LiarGame game) throws Exception {
        LiarPuzzle current = puzzle(game);
        for (int index = 0; index < current.dolls().size(); index++) {
            AbstractButton dollButton = doll(game, index);
            String accessible = accessibleName(dollButton);
            check(dollButton.getText() == null || dollButton.getText().isBlank(),
                    "인형 카드에 이름 텍스트 없음");
            check(accessible.contains(current.dolls().get(index).type().displayName()),
                    "인형 종류 접근성 설명");
            check(accessible.contains(current.dolls().get(index).dialogue()),
                    "대사 접근성 설명");
            for (String oldName : Set.of(
                    "나리", "도리", "마루", "보미", "하니", "누리", "다미", "소라")) {
                check(!accessible.contains(oldName), "개인 이름 제거");
            }
            check(accessible.contains(index == 0 ? "왼쪽" : "쪽")
                            || current.dolls().size() == 3 && index == 1
                                    && accessible.contains("가운데"),
                    "이름 대신 화면 위치 접근성 설명");
            check(current.dolls().get(index).dialogue().codePointCount(
                    0, current.dolls().get(index).dialogue().length()) <= 15,
                    "화면 대사 15자 이하");
        }
    }

    private static void assertRendered(LiarGame game) {
        game.setSize(game.getPreferredSize());
        layoutTree(game);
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
        check(colors.size() > 80, "곰·로봇 인형과 말풍선 화면 렌더링");
    }

    private static LiarPuzzle puzzle(LiarGame game) throws Exception {
        return (LiarPuzzle) field(game, "puzzle");
    }

    private static JPanel dolls(LiarGame game) {
        return (JPanel) named(game, "liar-dolls");
    }

    private static AbstractButton doll(LiarGame game, int index) {
        return button(game, "liar-doll-" + index);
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
            if (child instanceof Container nested) {
                Component found = namedOrNull(nested, name);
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
            if (child instanceof Container nested) {
                layoutTree(nested);
            }
        }
    }

    private static String accessibleName(Component component) {
        AccessibleContext context = component.getAccessibleContext();
        return context == null ? null : context.getAccessibleName();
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

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
