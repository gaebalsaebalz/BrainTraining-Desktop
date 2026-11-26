package brainclassroom.frontend;

import brainclassroom.game.GameFonts;

import brainclassroom.game.ClickFeedback;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** 기억한 숫자를 보기에서 고르지 않고 숫자패드로 직접 입력한다. */
@SuppressWarnings("serial")
public final class MemoryKeypadPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final Color[] DIGIT_COLORS = {
        new Color(66, 164, 125), new Color(222, 91, 152), new Color(58, 158, 209),
        new Color(125, 91, 190), new Color(234, 169, 46), new Color(54, 177, 139),
        new Color(232, 87, 142), new Color(47, 158, 211), new Color(123, 95, 196)
    };
    private final int expectedLength;
    private final Consumer<List<Integer>> onChange;
    private final List<Integer> digits = new ArrayList<>();
    private final List<String> previewDigits;
    private final JPanel display = new RoundedPanel(new Color(42, 40, 47), 24,
            new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 10, 17));

    public MemoryKeypadPanel(int expectedLength, Consumer<List<Integer>> onChange) {
        this(expectedLength, "", onChange);
    }

    public MemoryKeypadPanel(int expectedLength, String stimulus, Consumer<List<Integer>> onChange) {
        if (expectedLength < 1) {
            throw new IllegalArgumentException("입력할 숫자 개수가 필요합니다.");
        }
        this.expectedLength = expectedLength;
        this.onChange = java.util.Objects.requireNonNull(onChange);
        String normalizedStimulus = stimulus == null ? "" : stimulus.trim();
        previewDigits = normalizedStimulus.isEmpty() ? List.of()
                : List.of(normalizedStimulus.split("\\s*→\\s*"));
        if (!previewDigits.isEmpty() && (previewDigits.size() != expectedLength
                || previewDigits.stream().anyMatch(value -> !value.matches("[0-9]")))) {
            throw new IllegalArgumentException("보여 줄 한 자리 숫자를 확인해 주세요.");
        }
        setName("memory-keypad");
        setOpaque(false);
        setLayout(new BorderLayout(18, 18));
        setPreferredSize(new Dimension(640, 480));
        display.setName(previewDigits.isEmpty() ? "memory-input-display" : "memory-stimulus");
        display.setPreferredSize(new Dimension(600, 86));
        add(display, BorderLayout.NORTH);

        JPanel keypad = Ui.panel(new GridLayout(4, 3, 12, 12));
        for (int digit = 1; digit <= 9; digit++) {
            keypad.add(digitButton(digit));
        }
        JButton clear = controlButton("memory-clear", "처음부터", this::clear);
        clear.setEnabled(previewDigits.isEmpty());
        keypad.add(clear);
        keypad.add(digitButton(0));
        JButton backspace = controlButton("memory-backspace", "← 하나 지우기", this::backspace);
        backspace.setEnabled(previewDigits.isEmpty());
        keypad.add(backspace);
        add(keypad, BorderLayout.CENTER);
        refreshDisplay();
        getAccessibleContext().setAccessibleName(previewDigits.isEmpty()
                ? "기억 숫자 입력 패드" : "기억할 숫자와 숫자 입력 패드");
        getAccessibleContext().setAccessibleDescription(previewDigits.isEmpty()
                ? "표시된 숫자가 사라졌습니다. 기억한 순서대로 입력하세요."
                : "기억할 숫자: " + normalizedStimulus);
    }

    public List<Integer> value() {
        return List.copyOf(digits);
    }

    public boolean isComplete() {
        return digits.size() == expectedLength;
    }

    private JButton digitButton(int digit) {
        JButton button = new ClickFeedback.Button(Integer.toString(digit));
        button.setName("memory-digit-" + digit);
        button.setFont(GameFonts.at(31));
        button.setForeground(digit == 0 ? new Color(91, 96, 94) : DIGIT_COLORS[digit - 1]);
        button.setBackground(new Color(255, 252, 247));
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(213, 202, 220), 2),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        button.setEnabled(previewDigits.isEmpty());
        button.addActionListener(event -> addDigit(digit));
        return button;
    }

    private static JButton controlButton(String name, String text, Runnable action) {
        JButton button = new ClickFeedback.Button(text);
        button.setName(name);
        button.setFont(GameFonts.at(15));
        button.setBackground(new Color(228, 218, 240));
        button.setFocusPainted(false);
        button.addActionListener(event -> action.run());
        return button;
    }

    private void addDigit(int digit) {
        if (previewDigits.isEmpty() && digits.size() < expectedLength) {
            digits.add(digit);
            changed();
        }
    }

    private void clear() {
        if (!digits.isEmpty()) {
            digits.clear();
            changed();
        }
    }

    private void backspace() {
        if (!digits.isEmpty()) {
            digits.removeLast();
            changed();
        }
    }

    private void changed() {
        refreshDisplay();
        onChange.accept(value());
    }

    private void refreshDisplay() {
        display.removeAll();
        for (int index = 0; index < expectedLength; index++) {
            boolean previewing = !previewDigits.isEmpty();
            String text = previewing ? previewDigits.get(index)
                    : index < digits.size() ? Integer.toString(digits.get(index)) : "·";
            JLabel digit = Ui.label(text, 34, true);
            digit.setName(previewing ? "memory-preview-" + index : "memory-entry-" + index);
            digit.setForeground(previewing || index < digits.size()
                    ? Color.WHITE : new Color(145, 142, 152));
            digit.setPreferredSize(new Dimension(44, 48));
            digit.setHorizontalAlignment(JLabel.CENTER);
            display.add(digit);
        }
        display.revalidate();
        display.repaint();
    }
}
