package brainclassroom.frontend;

import brainclassroom.model.BirthDates;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import javax.swing.JButton;
import javax.swing.JLabel;

final class BirthDatePickerCheck {
    private BirthDatePickerCheck() { }

    static void verify() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-22T03:00:00Z"), ZoneOffset.UTC);
        BirthDatePicker picker = new BirthDatePicker("check", clock);
        picker.setConfirmation("check-confirm", "확인 →", () -> { });
        check(picker.date().equals(LocalDate.of(2018, 1, 1)), "default birthday is 2018-01-01");
        check(((JLabel) find(picker, "check-birth-age")).getText().equals("8세"), "age matches the selected birthday");
        picker.setDate(LocalDate.of(2024, 1, 31));
        click(picker, "month-up");
        check(picker.date().equals(LocalDate.of(2024, 2, 29)), "leap-year February clamps the 31st to the 29th");
        click(picker, "year-up");
        check(picker.date().equals(LocalDate.of(2025, 2, 28)), "ordinary-year February clamps leap day");
        click(picker, "day-up");
        check(picker.date().equals(LocalDate.of(2025, 2, 1)), "day wraps to the first without changing February");
        click(picker, "day-down");
        check(picker.date().equals(LocalDate.of(2025, 2, 28)), "day wraps back to the last day of the same month");
        picker.setDate(LocalDate.of(2024, 2, 29));
        click(picker, "day-up");
        check(picker.date().equals(LocalDate.of(2024, 2, 1)), "leap day wraps within February");
        click(picker, "day-down");
        check(picker.date().equals(LocalDate.of(2024, 2, 29)), "February wraps back to leap day");
        picker.setDate(LocalDate.of(2024, 4, 30));
        click(picker, "day-up");
        check(picker.date().equals(LocalDate.of(2024, 4, 1)), "30-day month wraps independently");
        click(picker, "day-down");
        check(picker.date().equals(LocalDate.of(2024, 4, 30)), "30-day month reverses independently");
        picker.setDate(LocalDate.of(2024, 12, 31));
        click(picker, "day-up");
        check(picker.date().equals(LocalDate.of(2024, 12, 1)), "31st wraps without changing month or year");
        click(picker, "day-down");
        check(picker.date().equals(LocalDate.of(2024, 12, 31)), "first wraps back without changing month or year");
        click(picker, "month-up");
        check(picker.date().equals(LocalDate.of(2024, 1, 31)), "December wraps to January without changing year or day");
        click(picker, "month-down");
        check(picker.date().equals(LocalDate.of(2024, 12, 31)), "January wraps back to December in the same year");
        picker.setDate(BirthDates.MINIMUM);
        check(!((JButton) find(picker, "check-birth-year-down")).isEnabled(), "year cannot move below 1900");
        click(picker, "year-down");
        check(picker.date().equals(BirthDates.MINIMUM), "disabled year arrow preserves the full date");
        click(picker, "month-down");
        check(picker.date().equals(LocalDate.of(1900, 12, 1)), "minimum year still allows independent month wrapping");
        click(picker, "day-down");
        check(picker.date().equals(LocalDate.of(1900, 12, 31)), "minimum year still allows independent day wrapping");
        picker.setDate(LocalDate.of(2025, 12, 31));
        check(!((JButton) find(picker, "check-birth-year-up")).isEnabled(), "year increase that would create a future birthday is disabled");
        click(picker, "year-up");
        check(picker.date().equals(LocalDate.of(2025, 12, 31)), "future boundary must not replace other fields with today's month and day");
        picker.setDate(LocalDate.now(clock));
        for (String field : new String[] {"year", "month", "day"}) {
            JButton arrow = (JButton) find(picker, "check-birth-" + field + "-up");
            check(!arrow.isEnabled(), "future birthday boundary");
            arrow.doClick(0);
            check(picker.date().equals(LocalDate.now(clock)), "disabled arrow cannot select a future birthday");
        }
        picker.setDate(BirthDates.DEFAULT);
        picker.setSize(980, 380);
        layout(picker);
        JButton arrow = (JButton) find(picker, "check-birth-year-up");
        BufferedImage normal = paint(arrow);
        check(red(normal) == 0, "date arrow does not show a resting red border");
        mouse(arrow, MouseEvent.MOUSE_ENTERED, 0, 32, 24);
        BufferedImage hover = paint(arrow);
        check(red(hover) > 30, "hovering a date arrow shows red corners");
        for (int y = 12; y < 35; y++) for (int x = 23; x < 42; x++) {
            check(normal.getRGB(x, y) == hover.getRGB(x, y), "hover keeps the arrow artwork unchanged");
        }
        mouse(arrow, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1, 32, 24);
        mouse(arrow, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1, 32, 24);
        check(picker.date().equals(LocalDate.of(2019, 1, 1)), "real mouse click advances one year exactly once");
        mouse(arrow, MouseEvent.MOUSE_EXITED, 0, -10, -10);
        check(red(paint(arrow)) == 0, "date arrow clears red feedback on exit");
        System.out.println("Birthday picker OK: default, age, leap days, month/year boundaries, limits and red-only mouse input");
    }

    private static void click(Container root, String suffix) { ((JButton) find(root, "check-birth-" + suffix)).doClick(0); }
    private static Component find(Container root, String name) {
        if (name.equals(root.getName())) return root;
        for (Component child : root.getComponents()) {
            if (name.equals(child.getName())) return child;
            if (child instanceof Container container) {
                Component found = find(container, name);
                if (found != null) return found;
            }
        }
        return null;
    }
    private static void layout(Container root) {
        root.doLayout();
        for (Component child : root.getComponents()) if (child instanceof Container container) layout(container);
    }
    private static BufferedImage paint(JButton button) {
        BufferedImage image = new BufferedImage(button.getWidth(), button.getHeight(), BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics(); button.paint(graphics); graphics.dispose(); return image;
    }
    private static int red(BufferedImage image) {
        int count = 0;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            int rgb = image.getRGB(x, y);
            if ((rgb >>> 24) > 0 && ((rgb >>> 16) & 255) > 220 && ((rgb >>> 8) & 255) < 110 && (rgb & 255) < 90) count++;
        }
        return count;
    }
    private static void mouse(JButton button, int id, int key, int x, int y) {
        button.dispatchEvent(new MouseEvent(button, id, System.currentTimeMillis(),
                id == MouseEvent.MOUSE_PRESSED ? MouseEvent.BUTTON1_DOWN_MASK : 0, x, y, 1, false, key));
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
