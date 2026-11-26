package brainclassroom.game;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

public final class ClickFeedbackTest {
    private static int checks;
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                verify(new ClickFeedback.Button("시작"));
                verify(new ClickFeedback.ToggleButton("선택지"));
                verify(new ClickFeedback.CheckBox("확장 명령"));
                verify(new ClickFeedback.ToggleButton("학습하기", true));
                verify(new FocusedButton());
                pairSelectionFeedback();
                childEvents();
                hiddenButton();
                regions();
                controls();
            } catch (java.io.IOException error) { throw new IllegalStateException(error); }
        });
        System.out.println(checks + " click feedback checks passed");
    }

    @SuppressWarnings("serial")
    private static final class FocusedButton extends ClickFeedback.Button {
        private FocusedButton() { super("나의 교실로"); }
        @Override public boolean hasFocus() { return true; }
    }

    private static void verify(AbstractButton button) throws java.io.IOException {
        button.setSize(260, 90);
        button.setBackground(new Color(255, 248, 105));
        AtomicInteger actions = new AtomicInteger();
        button.addActionListener(event -> actions.incrementAndGet());
        BufferedImage idle = render(button);
        check(redBounds(idle).isEmpty(), "idle border hidden");
        mouse(button, MouseEvent.MOUSE_ENTERED, 50, 40, MouseEvent.NOBUTTON);
        BufferedImage hover = render(button);
        Rectangle border = redBounds(hover);
        check(border.width > 245 && border.height > 75, "hover shows all four red corners");
        mouse(button, MouseEvent.MOUSE_PRESSED, 50, 40, MouseEvent.BUTTON1);
        BufferedImage pressed = render(button);
        Rectangle smaller = redBounds(pressed);
        check(smaller.width < border.width && smaller.height < border.height, "only border contracts");
        check(sameBody(idle, hover) && sameBody(idle, pressed), "body colors and content never move");
        mouse(button, MouseEvent.MOUSE_RELEASED, 50, 40, MouseEvent.BUTTON1);
        check(actions.get() == 1, "one action per click");
        mouse(button, MouseEvent.MOUSE_EXITED, -1, -1, MouseEvent.NOBUTTON);
        check(redBounds(render(button)).isEmpty(), "exit clears border immediately, even during click animation");
        button.setSelected(true);
        check(button.isSelected() && redBounds(render(button)).isEmpty(),
                "selected state is preserved without a permanent red border");
        button.setEnabled(false);
        check(redBounds(render(button)).isEmpty(), "disabled hover has no border");
        button.setEnabled(true);
        button.setSelected(false);
        mouse(button, MouseEvent.MOUSE_EXITED, -1, -1, MouseEvent.NOBUTTON);
        check(redBounds(render(button)).isEmpty(), "exit removes hover");
        SwingUtilities.updateComponentTreeUI(button);
        mouse(button, MouseEvent.MOUSE_ENTERED, 50, 40, MouseEvent.NOBUTTON);
        check(!redBounds(render(button)).isEmpty(), "hover survives LAF refresh");
        button.setEnabled(false);
        BufferedImage preview = new BufferedImage(540, 110, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = preview.createGraphics();
        g.setColor(new Color(190, 225, 150)); g.fillRect(0, 0, 540, 110);
        g.drawImage(hover, 5, 10, null); g.drawImage(pressed, 275, 10, null); g.dispose();
        ImageIO.write(preview, "png", Path.of("build", "click-feedback-" + button.getClass().getSimpleName() + ".png").toFile());
    }
    private static void hiddenButton() {
        ClickFeedback.ToggleButton button = new ClickFeedback.ToggleButton("학습하기", true);
        button.setSize(260, 90);
        AtomicInteger actions = new AtomicInteger();
        button.addActionListener(event -> actions.incrementAndGet());
        mouse(button, MouseEvent.MOUSE_ENTERED, 50, 40, MouseEvent.NOBUTTON);
        mouse(button, MouseEvent.MOUSE_PRESSED, 50, 40, MouseEvent.BUTTON1);
        check(!redBounds(render(button)).isEmpty(), "pressed hover shown before screen change");
        HierarchyEvent hidden = new HierarchyEvent(button, HierarchyEvent.HIERARCHY_CHANGED,
                button, null, HierarchyEvent.SHOWING_CHANGED);
        for (var listener : button.getHierarchyListeners()) listener.hierarchyChanged(hidden);
        check(!button.getModel().isRollover() && !button.getModel().isPressed()
                && redBounds(render(button)).isEmpty(), "screen change clears hover without a mouse-exit event");
        check(actions.get() == 0 && button.isSelected(), "hiding neither submits nor changes selection");
        mouse(button, MouseEvent.MOUSE_ENTERED, 50, 40, MouseEvent.NOBUTTON);
        check(!redBounds(render(button)).isEmpty(), "hover works again after screen change");
        button.setEnabled(false);
    }
    private static void pairSelectionFeedback() {
        var button = new ClickFeedback.ToggleButton("둘둘 덧샘 보기");
        ClickFeedback.setSelectionBorderEnabled(button, true);
        button.setSize(260, 90);
        button.setBackground(new Color(255, 248, 105));
        BufferedImage idle = render(button);
        mouse(button, MouseEvent.MOUSE_ENTERED, 50, 40, MouseEvent.NOBUTTON);
        mouse(button, MouseEvent.MOUSE_PRESSED, 50, 40, MouseEvent.BUTTON1);
        mouse(button, MouseEvent.MOUSE_RELEASED, 50, 40, MouseEvent.BUTTON1);
        mouse(button, MouseEvent.MOUSE_EXITED, -1, -1, MouseEvent.NOBUTTON);
        check(button.isSelected() && !redBounds(render(button)).isEmpty(), "pair selection retains red corners after pointer leaves");
        check(sameBody(idle, render(button)), "pair selection never changes the button body");
        mouse(button, MouseEvent.MOUSE_ENTERED, 50, 40, MouseEvent.NOBUTTON);
        mouse(button, MouseEvent.MOUSE_PRESSED, 50, 40, MouseEvent.BUTTON1);
        mouse(button, MouseEvent.MOUSE_RELEASED, 50, 40, MouseEvent.BUTTON1);
        check(!button.isSelected() && redBounds(render(button)).isEmpty(), "second click cancels and hides corners even under pointer");
        mouse(button, MouseEvent.MOUSE_MOVED, 60, 40, MouseEvent.NOBUTTON);
        check(redBounds(render(button)).isEmpty(), "cancelled selection stays clear until re-entry");
        mouse(button, MouseEvent.MOUSE_EXITED, -1, -1, MouseEvent.NOBUTTON);
        mouse(button, MouseEvent.MOUSE_ENTERED, 50, 40, MouseEvent.NOBUTTON);
        check(!redBounds(render(button)).isEmpty(), "normal hover returns on re-entry");
        button.doClick(0);
        mouse(button, MouseEvent.MOUSE_EXITED, -1, -1, MouseEvent.NOBUTTON);
        check(button.isSelected() && !redBounds(render(button)).isEmpty(), "a cancelled answer can be selected again");
        button.setEnabled(false);
    }
    private static void childEvents() {
        ClickFeedback.Button button = new ClickFeedback.Button();
        button.setSize(260, 90); button.setLayout(new BorderLayout());
        JPanel nested = new JPanel(new BorderLayout());
        button.add(nested);
        JLabel label = new JLabel("아바타와 글자"); label.setToolTipText("child tooltip");
        nested.add(label); button.doLayout(); nested.doLayout();
        AtomicInteger actions = new AtomicInteger(); button.addActionListener(event -> actions.incrementAndGet());
        mouse(label, MouseEvent.MOUSE_ENTERED, 25, 20, MouseEvent.NOBUTTON);
        check(!redBounds(render(button)).isEmpty(), "nested child with tooltip hovers whole button");
        mouse(label, MouseEvent.MOUSE_PRESSED, 25, 20, MouseEvent.BUTTON1);
        mouse(label, MouseEvent.MOUSE_RELEASED, 25, 20, MouseEvent.BUTTON1);
        check(actions.get() == 1, "nested child click reaches parent exactly once");
        button.setEnabled(false); button.setEnabled(true);
        mouse(label, MouseEvent.MOUSE_EXITED, -100, -100, MouseEvent.NOBUTTON);
        check(redBounds(render(button)).isEmpty(), "child exit clears whole button hover");
        nested.remove(label);
        mouse(label, MouseEvent.MOUSE_ENTERED, 25, 20, MouseEvent.NOBUTTON);
        check(!button.getModel().isRollover(), "removed child has no stale listeners");
    }
    private static void regions() {
        JPanel panel = new JPanel();
        Rectangle target = new Rectangle(20, 20, 150, 90);
        ClickFeedback.Regions feedback = new ClickFeedback.Regions(panel,
                point -> target.contains(point) ? target : null);
        mouse(panel, MouseEvent.MOUSE_MOVED, 50, 40, MouseEvent.NOBUTTON);
        check(!regionImage(feedback).isEmpty(), "painted object hover");
        target.translate(200, 0);
        check(regionImage(feedback).isEmpty(), "moving object leaves stationary pointer");
        target.translate(-200, 0);
        mouse(panel, MouseEvent.MOUSE_PRESSED, 50, 40, MouseEvent.BUTTON1);
        mouse(panel, MouseEvent.MOUSE_EXITED, -1, -1, MouseEvent.NOBUTTON);
        check(regionImage(feedback).isEmpty(), "leaving game board clears its click border immediately");
        feedback.reset();
    }
    private static void controls() {
        int arrows = 0;
        for (JComponent control : new JComponent[] {
                new ClickFeedback.ComboBox<>(new String[] {"쉬움", "보통"}),
                new ClickFeedback.Spinner(new javax.swing.SpinnerNumberModel(8, 6, 13, 1))}) {
            control.setSize(180, 50);
            control.doLayout();
            for (java.awt.Component child : control.getComponents()) {
                if (!(child instanceof AbstractButton arrow)) continue;
                arrows++;
                mouse(arrow, MouseEvent.MOUSE_ENTERED, 5, 5, MouseEvent.NOBUTTON);
                check(!redBounds(render(arrow)).isEmpty(), "dropdown and spinner arrows show red hover");
                control.setEnabled(false);
                check(redBounds(render(arrow)).isEmpty(), "disabled native control hides hover");
                control.setEnabled(true);
            }
        }
        check(arrows == 3, "difficulty and age controls use all three feedback arrows");
    }
    private static Rectangle regionImage(ClickFeedback.Regions feedback) {
        BufferedImage image = new BufferedImage(260, 150, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics(); feedback.paint(g); g.dispose(); return redBounds(image);
    }
    private static BufferedImage render(JComponent button) {
        BufferedImage image = new BufferedImage(button.getWidth(), button.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics(); button.paint(g); g.dispose(); return image;
    }
    private static boolean sameBody(BufferedImage first, BufferedImage second) {
        for (int y = 0; y < first.getHeight(); y++) for (int x = 0; x < first.getWidth(); x++) {
            boolean corner = (x < 40 || x >= first.getWidth() - 40) && (y < 35 || y >= first.getHeight() - 35);
            if (!corner && first.getRGB(x, y) != second.getRGB(x, y)) return false;
        }
        return true;
    }
    private static Rectangle redBounds(BufferedImage image) {
        Rectangle bounds = new Rectangle();
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            Color color = new Color(image.getRGB(x, y));
            if (color.getRed() > 220 && color.getGreen() < 95 && color.getBlue() < 75) {
                if (bounds.isEmpty()) bounds.setBounds(x, y, 1, 1); else bounds.add(x, y);
            }
        }
        return bounds;
    }
    private static void mouse(JComponent component, int id, int x, int y, int button) {
        component.dispatchEvent(new MouseEvent(component, id, System.currentTimeMillis(), 0, x, y, 1, false, button));
    }
    private static void check(boolean condition, String message) {
        checks++; if (!condition) throw new AssertionError(message);
    }
}
