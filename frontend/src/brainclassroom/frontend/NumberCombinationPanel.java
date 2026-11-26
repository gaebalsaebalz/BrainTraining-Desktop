package brainclassroom.frontend;

import brainclassroom.game.GameFonts;

import brainclassroom.game.ClickFeedback;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;
import java.util.StringJoiner;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;

/** 숫자 조합 측정 화면. 어떤 타일을 골랐는지만 관리한다. EDT에서 사용한다. */
public final class NumberCombinationPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final JLabel targetLabel = label("—", 64, FrontendUi.DARK_MINT);
    private final JLabel timeLabel = label("남은 시간  —", 15, FrontendUi.DARK_MUTED);
    private final JLabel progressLabel = label("진행  —", 15, FrontendUi.DARK_MUTED);
    private final JLabel selectionLabel = label("선택한 숫자  —", 18, Color.WHITE);
    private final JPanel choices = new JPanel(new GridLayout(0, 4, 10, 10));

    public NumberCombinationPanel() {
        setLayout(new BorderLayout());
        setBackground(FrontendUi.DARK_BG);
        setBorder(BorderFactory.createEmptyBorder(28, 36, 26, 36));

        JPanel header = Ui.panel(new BorderLayout());
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, FrontendUi.DARK_LINE),
                BorderFactory.createEmptyBorder(0, 0, 14, 0)));
        header.add(label("수학능력  /  측정", 15, FrontendUi.DARK_MUTED), BorderLayout.WEST);
        JPanel status = Ui.panel(new GridLayout(1, 2, 18, 0));
        status.add(timeLabel);
        status.add(progressLabel);
        header.add(status, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel page = new JPanel();
        page.setOpaque(false);
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.add(Box.createVerticalStrut(24));
        page.add(label("둘둘 덧샘", 32, Color.WHITE));
        page.add(Box.createVerticalStrut(6));
        page.add(label("더해서 목표 숫자가 되는 타일 두 개를 골라요.", 17, FrontendUi.DARK_MINT));
        page.add(Box.createVerticalStrut(22));

        JPanel target = new JPanel(new BorderLayout(0, 2));
        target.setBackground(FrontendUi.DARK_BOARD);
        target.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(FrontendUi.DARK_LINE),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)));
        target.setAlignmentX(LEFT_ALIGNMENT);
        target.setMaximumSize(new Dimension(Integer.MAX_VALUE, 125));
        JLabel caption = label("목표 숫자", 15, FrontendUi.DARK_MUTED);
        caption.setHorizontalAlignment(SwingConstants.CENTER);
        targetLabel.setHorizontalAlignment(SwingConstants.CENTER);
        targetLabel.setForeground(FrontendUi.DARK_MINT);
        target.add(caption, BorderLayout.NORTH);
        target.add(targetLabel, BorderLayout.CENTER);
        page.add(target);
        page.add(Box.createVerticalStrut(18));

        choices.setOpaque(false);
        choices.setAlignmentX(LEFT_ALIGNMENT);
        page.add(choices);
        page.add(Box.createVerticalStrut(16));
        page.add(selectionLabel);
        page.add(Box.createVerticalStrut(4));
        page.add(label("선택한 타일을 다시 누르면 취소돼요.", 14, FrontendUi.DARK_MUTED));
        add(page, BorderLayout.CENTER);

        JLabel note = label("답안 제출은 아직 연결되지 않았어요.", 13, FrontendUi.DARK_MUTED);
        note.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
        add(note, BorderLayout.SOUTH);
    }

    /** 문제를 바꾸면 이전 선택도 함께 지운다. 같은 숫자도 서로 다른 타일로 표시한다. */
    public void showProblem(int targetNumber, List<Integer> numbers) {
        List<Integer> values = List.copyOf(numbers);
        if (values.size() < 2) {
            throw new IllegalArgumentException("숫자 타일이 두 개 이상 필요합니다.");
        }
        targetLabel.setText(Integer.toString(targetNumber));
        choices.removeAll();
        for (int value : values) {
            JToggleButton tile = new ClickFeedback.ToggleButton(Integer.toString(value));
            ClickFeedback.setSelectionBorderEnabled(tile, true);
            tile.setContentAreaFilled(false);
            tile.setOpaque(true);
            tile.setFont(GameFonts.at(29f));
            tile.setPreferredSize(new Dimension(80, 62));
            tile.addActionListener(event -> updateSelection());
            choices.add(tile);
        }
        choices.setMaximumSize(new Dimension(Integer.MAX_VALUE, choices.getPreferredSize().height));
        updateSelection();
        revalidate();
        repaint();
    }

    // 타일 자체의 선택 상태를 사용하므로 값이 같은 타일도 독립적으로 고를 수 있다.
    private void updateSelection() {
        StringJoiner picked = new StringJoiner("  +  ");
        int count = 0;
        for (var component : choices.getComponents()) {
            JToggleButton tile = (JToggleButton) component;
            if (tile.isSelected()) {
                picked.add(tile.getText());
                count++;
            }
        }
        for (var component : choices.getComponents()) {
            JToggleButton tile = (JToggleButton) component;
            boolean enabled = count < 2 || tile.isSelected();
            tile.setEnabled(enabled);
            if (enabled) {
                tile.setBackground(FrontendUi.DARK_BOARD);
                tile.setForeground(Color.WHITE);
                tile.setBorder(BorderFactory.createLineBorder(FrontendUi.DARK_LINE, 1));
            } else {
                tile.setBackground(FrontendUi.DARK_BG);
                tile.setForeground(FrontendUi.DARK_MUTED);
                tile.setBorder(BorderFactory.createLineBorder(FrontendUi.DARK_LINE, 1));
            }
        }
        selectionLabel.setText("선택한 숫자   " + (count == 0 ? "—" : picked.toString()));
    }

    /** 표시용 값만 갱신한다. 시간 경과나 문제 진행은 호출 측에서 전달한다. */
    public void showStatus(long remainingMillis, int currentProblem, int totalProblems) {
        String time = remainingMillis < 0 ? "—" : (remainingMillis / 1000) + "초";
        timeLabel.setText("남은 시간  " + time);
        progressLabel.setText("진행  " + currentProblem + " / " + totalProblems);
    }

    private static JLabel label(String text, int size, Color color) {
        JLabel label = Ui.label(text, size, color);
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    /** 팀의 공통 창에 등록하기 전, 이 패널만 독립적으로 확인하는 진입점. */
    public static void main(String[] args) {
        FrontendUi.showPreview("둘둘 덧샘 · 예시 데이터 미리보기", () -> {
            NumberCombinationPanel panel = new NumberCombinationPanel();
            panel.showProblem(12, List.of(5, 7, 8, 2));
            panel.showStatus(35_000L, 2, 5);
            return panel;
        }, 720, 510, null);
    }
}
