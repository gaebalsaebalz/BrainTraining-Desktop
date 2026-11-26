package brainclassroom.frontend;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;

public final class MathLogicUiCheck {
    private static int checkCount;

    private MathLogicUiCheck() {
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            checkCount = 0;
            checkNumberCombinationPanel();
            checkNumberBlockHammerPanel();
            checkScaleReasoningPanel();
            checkRuleRobotPanel();
        });
        System.out.println(checkCount + " UI checks passed");
    }

    private static void checkNumberCombinationPanel() {
        NumberCombinationPanel panel = new NumberCombinationPanel();
        panel.showProblem(12, List.of(5, 7, 8, 2));
        panel.showStatus(35_000L, 2, 5);
        List<JToggleButton> tiles = findAll(panel, JToggleButton.class);
        check(tiles.size() == 4, "숫자 조합 타일 4개 생성");
        tiles.get(0).doClick();
        tiles.get(1).doClick();
        check(hasLabelText(panel, "5  +  7"), "숫자 조합 타일 2개 선택 표시");
        check(!tiles.get(2).isEnabled() && !tiles.get(3).isEnabled(), "숫자 조합 2개 선택 시 나머지 타일 비활성화");
        renderPanel(panel, 720, 510);
        check(panel.getWidth() == 720, "NumberCombinationPanel headless 렌더링");
    }

    private static void checkNumberBlockHammerPanel() {
        NumberBlockHammerPanel panel = new NumberBlockHammerPanel();
        panel.showStage(1, 7, List.of(3, 4, 6));
        List<JToggleButton> blocks = findAll(panel, JToggleButton.class);
        check(blocks.size() == 3, "숫자 블록 망치 블록 3개 생성");
        blocks.get(2).doClick();
        check(blocks.get(2).getText().contains("제거") && hasLabelText(panel, "3  +  4"),
                "숫자 블록 망치 블록 제거 및 남은 블록 갱신");
        renderPanel(panel, 720, 510);
        check(panel.getWidth() == 720, "NumberBlockHammerPanel headless 렌더링");
    }

    private static void checkScaleReasoningPanel() {
        ScaleReasoningPanel panel = new ScaleReasoningPanel();
        panel.showProblem("저울을 보고 가장 무거운 물체 하나를 골라요.", List.of(
                new ScaleReasoningPanel.Clue(
                        List.of(ScaleReasoningPanel.Piece.BLOCK),
                        List.of(ScaleReasoningPanel.Piece.BALL, ScaleReasoningPanel.Piece.BALL),
                        ScaleReasoningPanel.Side.LEVEL),
                new ScaleReasoningPanel.Clue(
                        List.of(ScaleReasoningPanel.Piece.TRIANGLE),
                        List.of(ScaleReasoningPanel.Piece.BLOCK, ScaleReasoningPanel.Piece.BLOCK),
                        ScaleReasoningPanel.Side.RIGHT_DOWN)), 1, 7);
        List<JToggleButton> options = findAll(panel, JToggleButton.class);
        check(options.size() == 4, "저울 추리 4지선다 보기 생성");
        options.get(0).doClick();
        check(options.get(0).isSelected(), "저울 추리 보기 선택 동작");
        renderPanel(panel, 640, 700);
        check(panel.getWidth() == 640, "ScaleReasoningPanel headless 렌더링");
    }

    private static void checkRuleRobotPanel() {
        RuleRobotPanel panel = new RuleRobotPanel();
        findButton(panel, "앞으로 이동").doClick();
        var sequence = findFirst(panel, JList.class);
        check(sequence.getModel().getSize() == 1, "규칙 로봇 명령 추가 동작");

        findButton(panel, "삭제").doClick();
        check(sequence.getModel().getSize() == 0, "규칙 로봇 명령 삭제 동작");

        findFirst(panel, JCheckBox.class).doClick();
        check(findAll(panel, JButton.class).stream()
                .anyMatch(button -> button.getText().equals("앞이 비면 이동")),
                "규칙 로봇 확장 명령 토글");
        renderPanel(panel, 840, 650);
        check(panel.getWidth() == 840, "RuleRobotPanel headless 렌더링");
    }

    private static boolean hasLabelText(Container root, String text) {
        return findAll(root, JLabel.class).stream()
                .anyMatch(label -> label.getText().contains(text));
    }

    private static JButton findButton(Container root, String text) {
        return findAll(root, JButton.class).stream()
                .filter(button -> button.getText().equals(text))
                .findFirst()
                .orElseThrow();
    }

    private static <T extends Component> T findFirst(Container root, Class<T> type) {
        return findAll(root, type).stream().findFirst().orElseThrow();
    }

    private static <T extends Component> List<T> findAll(Container root, Class<T> type) {
        List<T> result = new ArrayList<>();
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) {
                result.add(type.cast(child));
            }
            if (child instanceof Container container) {
                result.addAll(findAll(container, type));
            }
        }
        return result;
    }

    private static void renderPanel(JPanel panel, int width, int height) {
        panel.setSize(width, height);
        panel.doLayout();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            panel.printAll(graphics);
        } finally {
            graphics.dispose();
        }
    }

    private static void check(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
        checkCount++;
        System.out.println("PASS: " + label);
    }
}
