package brainclassroom.frontend;

import brainclassroom.onboarding.NicknameChoices;
import brainclassroom.onboarding.ProfileService;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import javax.swing.JButton;
import javax.swing.JPanel;

final class NicknamePickerCheck {
    private NicknamePickerCheck() { }

    static void verify() {
        check(NicknameChoices.ROLES.size() == 16 && new HashSet<>(NicknameChoices.ROLES).size() == 16, "16 distinct fantasy roles");
        check(NicknameChoices.PREFIXES.size() == 16 && new HashSet<>(NicknameChoices.PREFIXES).size() == 16, "16 distinct prefixes");
        HashSet<String> combinations = new HashSet<>();
        for (String prefix : NicknameChoices.PREFIXES) for (String role : NicknameChoices.ROLES) {
            String name = NicknameChoices.combine(prefix, role);
            check(name.length() <= 20, "every combination fits the persisted name limit");
            new ProfileService().validate(name, 9, "선택 안 함", "곰");
            combinations.add(name);
        }
        check(combinations.size() == 256, "256 usable name combinations");
        check(Ui.nameLabel("상상력이 넘치는 마법사", 19, 180).getText().contains("<br>마법사"),
                "long names wrap between words without splitting the role");
        try { NicknameChoices.combine("없는 접두사", "공주님"); throw new AssertionError("unknown prefix accepted"); }
        catch (IllegalArgumentException expected) { }

        ArrayList<String> chosen = new ArrayList<>();
        NicknamePickerPanel panel = new NicknamePickerPanel("check", chosen::add);
        panel.setSize(1044, 580);
        layout(panel);
        verifyGrid(panel);
        check(!containsTextInput(panel) && chosen.isEmpty(), "no typing or implicit default name");
        JButton firstRole = button(panel, "check-nickname-role-0");
        BufferedImage idle = paint(firstRole);
        check(red(idle) == 0, "idle role has no red border");
        mouse(firstRole, MouseEvent.MOUSE_ENTERED, 0, firstRole.getWidth() / 2, firstRole.getHeight() / 2);
        BufferedImage hover = paint(firstRole);
        check(red(hover) > 30, "role hover uses red corners");
        for (int y = 12; y < firstRole.getHeight() - 12; y++) for (int x = 28; x < firstRole.getWidth() - 28; x++) {
            check(idle.getRGB(x, y) == hover.getRGB(x, y), "hover leaves role text and body unchanged");
        }
        mouse(firstRole, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1, 50, 20);
        mouse(firstRole, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1, 50, 20);
        check(chosen.isEmpty(), "role alone never completes a name");
        layout(panel);
        verifyGrid(panel);
        firstRole.doClick(0);
        JButton firstPrefix = button(panel, "check-nickname-prefix-0");
        check(red(paint(firstPrefix)) == 0, "new step does not retain previous hover");
        firstPrefix.doClick(0); firstPrefix.doClick(0);
        check(chosen.equals(java.util.List.of("반짝반짝 빛나는 공주님")), "prefix completes the name once");
        panel.begin();
        button(panel, "check-nickname-role-3").doClick(0);
        button(panel, "check-nickname-back").doClick(0);
        button(panel, "check-nickname-role-2").doClick(0);
        button(panel, "check-nickname-prefix-15").doClick(0);
        check(chosen.getLast().equals("꿈이 큰 마법사"), "back and reselection use the newly chosen role");
        System.out.println("Nickname picker OK: 16 roles, 16 prefixes, 256 valid names, red-only feedback, back and single completion");
    }

    private static void verifyGrid(Container root) {
        JPanel grid = (JPanel) find(root, "check-nickname-options");
        check(grid.getComponentCount() == 16, "16 visible choices");
        check(grid.getComponent(0).getX() < grid.getComponent(1).getX()
                && grid.getComponent(0).getY() == grid.getComponent(1).getY()
                && grid.getComponent(14).getY() > grid.getComponent(12).getY(), "two columns and eight rows");
        for (Component child : grid.getComponents()) {
            JButton button = (JButton) child;
            var insets = button.getInsets();
            check(button.getWidth() - insets.left - insets.right >= button.getFontMetrics(button.getFont()).stringWidth(button.getText()),
                    "choice text fits at the minimum window size");
            check(button.getHeight() >= 38, "all eight rows have usable click targets");
        }
    }
    private static boolean containsTextInput(Container root) {
        for (Component child : root.getComponents()) {
            if (child instanceof javax.swing.text.JTextComponent) return true;
            if (child instanceof Container container && containsTextInput(container)) return true;
        }
        return false;
    }
    private static JButton button(Container root, String name) { return (JButton) find(root, name); }
    private static Component find(Container root, String name) {
        if (name.equals(root.getName())) return root;
        for (Component child : root.getComponents()) {
            if (name.equals(child.getName())) return child;
            if (child instanceof Container container) {
                Component found = find(container, name); if (found != null) return found;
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
