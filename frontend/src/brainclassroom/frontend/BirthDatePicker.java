package brainclassroom.frontend;

import brainclassroom.game.ClickFeedback;
import brainclassroom.game.GameFonts;
import brainclassroom.model.BirthDates;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** 큰 숫자와 위·아래 화살표로 선택하는 달력 날짜. */
@SuppressWarnings("serial")
final class BirthDatePicker extends JPanel {
    private static final Color PAPER = new Color(255, 253, 227);
    private static final Color INK = new Color(103, 76, 43);
    private final Clock clock;
    private final JLabel[] values = new JLabel[3];
    private final JButton[] up = new JButton[3];
    private final JButton[] down = new JButton[3];
    private final JLabel age = Ui.label(" ", 48, true);
    private final JPanel confirmation = Ui.panel(new GridLayout(1, 1));
    private LocalDate date = BirthDates.DEFAULT;

    BirthDatePicker(String prefix) {
        this(prefix, Clock.systemDefaultZone());
    }

    BirthDatePicker(String prefix, Clock clock) {
        super(new BorderLayout(16, 18));
        this.clock = clock;
        setName(prefix + "-birthday");
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
        setPreferredSize(new Dimension(950, 370));
        JLabel heading = Ui.label("생년월일을 입력해 주세요", 25, true);
        heading.setForeground(INK);
        heading.setHorizontalAlignment(JLabel.CENTER);
        add(heading, BorderLayout.NORTH);

        JPanel row = Ui.panel(new GridBagLayout());
        String[] keys = {"year", "month", "day"};
        String[] titles = {"태어난 연도", "월", "일"};
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridy = 0;
        constraints.fill = GridBagConstraints.BOTH;
        constraints.weighty = 1;
        for (int part = 0; part < 3; part++) {
            final int field = part;
            JPanel column = Ui.panel(new BorderLayout(0, 8));
            JPanel controls = Ui.panel(new BorderLayout(0, 8));
            values[part] = Ui.label(" ", 64, true);
            values[part].setName(prefix + "-birth-" + keys[part]);
            values[part].setForeground(INK);
            values[part].setHorizontalAlignment(JLabel.CENTER);
            values[part].setPreferredSize(new Dimension(part == 0 ? 154 : 108, 80));
            up[part] = arrow(prefix, keys[part], titles[part], true, () -> setDate(shift(field, 1)));
            down[part] = arrow(prefix, keys[part], titles[part], false, () -> setDate(shift(field, -1)));
            controls.add(centered(up[part]), BorderLayout.NORTH);
            controls.add(values[part], BorderLayout.CENTER);
            controls.add(centered(down[part]), BorderLayout.SOUTH);
            column.add(controls, BorderLayout.CENTER);
            JLabel caption = Ui.label(titles[part], 18, false);
            caption.setForeground(INK);
            caption.setHorizontalAlignment(JLabel.CENTER);
            column.add(caption, BorderLayout.SOUTH);
            constraints.gridx = part * 2;
            constraints.weightx = part == 0 ? 1.4 : 1;
            row.add(column, constraints);
            if (part < 2) {
                JLabel slash = Ui.label(" / ", 44, false);
                slash.setForeground(INK);
                slash.setBorder(BorderFactory.createEmptyBorder(0, 0, caption.getPreferredSize().height + 8, 0));
                constraints.gridx++;
                constraints.weightx = 0;
                row.add(slash, constraints);
            }
        }
        JPanel side = Ui.panel(new GridBagLayout());
        side.setBorder(BorderFactory.createEmptyBorder(0, 24, 18, 0));
        JPanel stack = Ui.panel(null);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        age.setName(prefix + "-birth-age");
        age.setForeground(new Color(148, 137, 107));
        age.setAlignmentX(CENTER_ALIGNMENT);
        JLabel ageCaption = Ui.label("만 나이", 16, false);
        ageCaption.setForeground(new Color(148, 137, 107));
        ageCaption.setAlignmentX(CENTER_ALIGNMENT);
        confirmation.setMaximumSize(new Dimension(190, 58));
        confirmation.setPreferredSize(new Dimension(190, 58));
        confirmation.setAlignmentX(CENTER_ALIGNMENT);
        stack.add(ageCaption);
        stack.add(Box.createVerticalStrut(4));
        stack.add(age);
        stack.add(Box.createVerticalStrut(24));
        stack.add(confirmation);
        side.add(stack);
        constraints.gridx = 5;
        constraints.weightx = 1.3;
        row.add(side, constraints);
        add(row, BorderLayout.CENTER);
        JLabel hint = Ui.label("위아래 화살표로 연도, 월, 일을 바꿔 주세요", 16, false);
        hint.setForeground(new Color(148, 137, 107));
        hint.setHorizontalAlignment(JLabel.CENTER);
        add(hint, BorderLayout.SOUTH);
        refresh();
    }

    void setConfirmation(String name, String text, Runnable action) {
        JButton button = Ui.button(name, text, action);
        button.setFont(GameFonts.at(25));
        button.setBackground(new Color(255, 246, 174));
        button.setForeground(INK);
        confirmation.removeAll();
        confirmation.add(button);
    }

    LocalDate date() { return date; }

    void setDate(LocalDate selected) {
        BirthDates.ageOn(selected, LocalDate.now(clock));
        LocalDate old = date;
        date = selected;
        refresh();
        firePropertyChange("birthDate", old, selected);
    }

    private LocalDate shift(int field, int direction) {
        // 월·일은 해당 항목 안에서 순환한다. 짧은 달·평년으로 바꿀 때만 일을 보정한다.
        LocalDate candidate = switch (field) {
            case 0 -> date.plusYears(direction);
            case 1 -> date.withMonth(Math.floorMod(date.getMonthValue() - 1 + direction, 12) + 1);
            case 2 -> date.withDayOfMonth(Math.floorMod(date.getDayOfMonth() - 1 + direction, date.lengthOfMonth()) + 1);
            default -> throw new IllegalArgumentException("생년월일 항목");
        };
        LocalDate today = LocalDate.now(clock);
        // 범위를 벗어나면 다른 항목을 바꾸어 맞추지 않고 해당 방향의 이동을 막는다.
        return candidate.isBefore(BirthDates.MINIMUM) || candidate.isAfter(today) ? date : candidate;
    }

    private void refresh() {
        values[0].setText(Integer.toString(date.getYear()));
        values[1].setText(String.format(Locale.ROOT, "%02d", date.getMonthValue()));
        values[2].setText(String.format(Locale.ROOT, "%02d", date.getDayOfMonth()));
        age.setText(BirthDates.ageOn(date, LocalDate.now(clock)) + "세");
        for (int i = 0; i < 3; i++) {
            up[i].setEnabled(!shift(i, 1).equals(date));
            down[i].setEnabled(!shift(i, -1).equals(date));
        }
        getAccessibleContext().setAccessibleName("생년월일 " + date + " · 만 " + age.getText());
    }

    private static JPanel centered(JButton button) {
        JPanel panel = Ui.panel(new GridBagLayout());
        panel.add(button);
        return panel;
    }

    private static JButton arrow(String prefix, String key, String title, boolean up, Runnable action) {
        JButton button = new ClickFeedback.Button() {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Path2D triangle = new Path2D.Double();
                triangle.moveTo(16, up ? 31 : 15);
                triangle.lineTo(32, up ? 12 : 34);
                triangle.lineTo(48, up ? 31 : 15);
                triangle.closePath();
                g.setStroke(new java.awt.BasicStroke(5, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255, 255, 247));
                g.draw(triangle);
                g.setColor(INK);
                g.fill(triangle);
                g.dispose();
            }
        };
        button.setName(prefix + "-birth-" + key + (up ? "-up" : "-down"));
        button.getAccessibleContext().setAccessibleName(title + (up ? " 늘리기" : " 줄이기"));
        button.setContentAreaFilled(false);
        button.setBorder(BorderFactory.createEmptyBorder());
        button.setPreferredSize(new Dimension(64, 48));
        button.addActionListener(event -> action.run());
        return button;
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(5, 72, 44, 40));
        g.fillRoundRect(3, 6, getWidth() - 6, getHeight() - 6, 52, 52);
        g.setColor(PAPER);
        g.fillRoundRect(0, 0, getWidth(), getHeight() - 5, 52, 52);
        g.dispose();
        super.paintComponent(graphics);
    }
}
