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

/** 숫자 블록 망치 훈련 화면. 스테이지 표시와 블록 제거·복원은 EDT에서 처리한다. */
public final class NumberBlockHammerPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final JLabel stageLabel = label("스테이지  —", 15, FrontendUi.DARK_MUTED);
    private final JLabel targetLabel = label("—", 60, FrontendUi.DARK_MINT);
    private final JPanel blocks = new JPanel(new GridLayout(0, 3, 12, 12));
    private final JLabel remainingLabel = label("—", 18, Color.WHITE);

    public NumberBlockHammerPanel() {
        super(new BorderLayout(0, 20));
        setBackground(FrontendUi.DARK_BG);
        setBorder(BorderFactory.createEmptyBorder(28, 36, 24, 36));

        JPanel header = Ui.panel(new BorderLayout());
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, FrontendUi.DARK_LINE),
                BorderFactory.createEmptyBorder(0, 0, 13, 0)));
        header.add(label("수학능력  /  훈련", 15, FrontendUi.DARK_MUTED), BorderLayout.WEST);
        header.add(stageLabel, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel page = new JPanel();
        page.setOpaque(false);
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.add(label("숫자 블록 망치", 32, Color.WHITE));
        page.add(Box.createVerticalStrut(6));
        page.add(label("필요 없는 블록을 눌러서, 남은 숫자의 합을 목표에 맞춰요.", 17, FrontendUi.DARK_MINT));
        page.add(Box.createVerticalStrut(20));

        JPanel target = new JPanel(new BorderLayout());
        target.setBackground(FrontendUi.DARK_BOARD);
        target.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(FrontendUi.DARK_LINE),
                BorderFactory.createEmptyBorder(12, 16, 10, 16)));
        target.setAlignmentX(LEFT_ALIGNMENT);
        JLabel caption = label("목표 숫자", 15, FrontendUi.DARK_MUTED);
        caption.setHorizontalAlignment(SwingConstants.CENTER);
        targetLabel.setForeground(FrontendUi.DARK_MINT);
        targetLabel.setHorizontalAlignment(SwingConstants.CENTER);
        target.add(caption, BorderLayout.NORTH);
        target.add(targetLabel, BorderLayout.CENTER);
        target.setMaximumSize(new Dimension(Integer.MAX_VALUE, target.getPreferredSize().height));
        page.add(target);
        page.add(Box.createVerticalStrut(18));
        blocks.setAlignmentX(LEFT_ALIGNMENT);
        blocks.setOpaque(false);
        page.add(blocks);
        page.add(Box.createVerticalStrut(16));
        JPanel summary = Ui.panel(new BorderLayout(12, 0));
        summary.setAlignmentX(LEFT_ALIGNMENT);
        summary.add(label("남은 블록", 18, FrontendUi.DARK_MUTED), BorderLayout.WEST);
        summary.add(remainingLabel, BorderLayout.CENTER);
        summary.setMaximumSize(new Dimension(Integer.MAX_VALUE, summary.getPreferredSize().height));
        page.add(summary);
        page.add(Box.createVerticalStrut(4));
        page.add(label("제거한 블록을 다시 누르면 되돌릴 수 있어요.", 14, FrontendUi.DARK_MUTED));
        page.add(Box.createVerticalGlue());
        add(page, BorderLayout.CENTER);
        add(label("답안 제출은 아직 연결되지 않았어요.", 13, FrontendUi.DARK_MUTED), BorderLayout.SOUTH);
    }

    /** 화면에 보여줄 데이터만 받아 새 스테이지를 구성한다. */
    public void showStage(int stageNumber, int targetNumber, List<Integer> numbers) {
        List<Integer> values = List.copyOf(numbers);
        if (stageNumber < 1 || values.isEmpty()) {
            throw new IllegalArgumentException("스테이지 번호는 1 이상이고 블록은 하나 이상이어야 합니다.");
        }
        stageLabel.setText("스테이지  " + stageNumber);
        targetLabel.setText(Integer.toString(targetNumber));
        blocks.removeAll();
        for (int value : values) {
            String number = Integer.toString(value);
            JToggleButton block = new ClickFeedback.ToggleButton(number);
            block.setContentAreaFilled(false);
            block.setOpaque(true);
            block.setActionCommand(number);
            block.setFont(GameFonts.at(24f));
            block.setPreferredSize(new Dimension(132, 60));
            Runnable refresh = () -> {
                boolean removed = block.isSelected();
                block.setText(removed ? number + " · 제거" : number);
                block.setForeground(removed ? FrontendUi.DARK_MUTED : Color.WHITE);
                block.setBackground(removed ? FrontendUi.DARK_BG : FrontendUi.DARK_BOARD);
                block.setBorder(BorderFactory.createLineBorder(removed ? FrontendUi.DARK_LINE : FrontendUi.DARK_MINT, 1));
            };
            refresh.run();
            block.addActionListener(event -> {
                refresh.run();
                updateRemaining();
            });
            blocks.add(block);
        }
        blocks.setMaximumSize(new Dimension(Integer.MAX_VALUE, blocks.getPreferredSize().height));
        updateRemaining();
        revalidate();
        repaint();
    }

    private void updateRemaining() {
        StringJoiner remaining = new StringJoiner("  +  ").setEmptyValue("없음");
        for (var component : blocks.getComponents()) {
            JToggleButton block = (JToggleButton) component;
            if (!block.isSelected()) {
                remaining.add(block.getActionCommand());
            }
        }
        remainingLabel.setText(remaining.toString());
    }

    private static JLabel label(String text, int size, Color color) {
        JLabel label = Ui.label(text, size, color);
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    public static void main(String[] args) {
        FrontendUi.showPreview("숫자 블록 망치 · 예시 데이터 미리보기", () -> {
            NumberBlockHammerPanel panel = new NumberBlockHammerPanel();
            panel.showStage(1, 7, List.of(3, 4, 6));
            return panel;
        }, 720, 510, null);
    }
}
