package brainclassroom.frontend;

import brainclassroom.game.GameFonts;
import brainclassroom.onboarding.NicknameChoices;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** 사진처럼 2열×8행에서 호칭 → 접두사를 하나씩 고르는 이름 선택 카드. */
@SuppressWarnings("serial")
final class NicknamePickerPanel extends JPanel {
    private static final Color INK = new Color(103, 76, 43);
    private final String prefix;
    private final Consumer<String> chosen;
    private final JLabel question = Ui.label(" ", 30, true);
    private final JLabel hint = Ui.label(" ", 17, false);
    private final JLabel step = Ui.label(" ", 16, false);
    private final JPanel options = Ui.panel(new GridLayout(8, 2, 30, 10));
    private final JButton back;
    private String role;
    private boolean choosingPrefix;
    private boolean completed;

    NicknamePickerPanel(String prefix, Consumer<String> chosen) {
        super(new BorderLayout(0, 18));
        this.prefix = prefix;
        this.chosen = chosen;
        setName(prefix + "-nickname-picker");
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(22, 38, 20, 38));
        JPanel heading = Ui.panel(new BorderLayout(0, 8));
        question.setName(prefix + "-nickname-question");
        question.setForeground(INK);
        question.setHorizontalAlignment(JLabel.CENTER);
        hint.setName(prefix + "-nickname-hint");
        hint.setForeground(INK);
        hint.setHorizontalAlignment(JLabel.CENTER);
        heading.add(question, BorderLayout.NORTH);
        heading.add(hint, BorderLayout.SOUTH);
        add(heading, BorderLayout.NORTH);
        options.setName(prefix + "-nickname-options");
        add(options, BorderLayout.CENTER);
        JPanel footer = Ui.panel(new BorderLayout(16, 0));
        back = Ui.button(prefix + "-nickname-back", "← 호칭 다시 고르기", this::begin);
        back.setMargin(new Insets(6, 16, 6, 16));
        footer.add(back, BorderLayout.WEST);
        step.setForeground(INK);
        step.setHorizontalAlignment(JLabel.RIGHT);
        footer.add(step, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
        begin();
    }

    void begin() {
        completed = false;
        choosingPrefix = false;
        render();
    }

    private void render() {
        question.setText(choosingPrefix ? "나를 표현하는 말을 골라 주세요" : "당신은 누구인가요?");
        hint.setText(choosingPrefix ? "선택한 호칭 · " + role : "마음에 드는 호칭을 하나 골라 주세요");
        step.setText(choosingPrefix ? "2 / 2 · 나를 표현하는 말" : "1 / 2 · 나의 호칭");
        back.setEnabled(choosingPrefix);
        options.removeAll();
        boolean prefixStep = choosingPrefix;
        List<String> choices = prefixStep ? NicknameChoices.PREFIXES : NicknameChoices.ROLES;
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 2; column++) {
                int index = column * 8 + row;
                String text = choices.get(index);
                JButton button = Ui.button(prefix + (prefixStep ? "-nickname-prefix-" : "-nickname-role-") + index,
                        text, () -> select(prefixStep, text));
                button.setFont(GameFonts.at(prefixStep ? 22 : 24));
                button.setMargin(new Insets(5, 16, 5, 16));
                button.setBackground(Color.WHITE);
                button.setForeground(INK);
                button.getAccessibleContext().setAccessibleName(text);
                options.add(button);
            }
        }
        revalidate();
        repaint();
    }

    private void select(boolean prefixStep, String value) {
        if (completed || prefixStep != choosingPrefix) return;
        if (!prefixStep) {
            role = value;
            choosingPrefix = true;
            render();
        } else {
            String nickname = NicknameChoices.combine(value, role);
            completed = true;
            chosen.accept(nickname);
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(255, 253, 227));
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 52, 52);
        g.dispose();
        super.paintComponent(graphics);
    }
}
