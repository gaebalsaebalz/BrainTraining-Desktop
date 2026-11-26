package brainclassroom.game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.function.Function;
import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.SpinnerModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.LineBorder;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.UIResource;
import javax.swing.plaf.basic.BasicBorders;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicSpinnerUI;

/** 모든 버튼·클릭 대상은 실제 호버·누름 때만 빨간 모서리를 표시한다. */
public final class ClickFeedback {
    private static final int RELEASE_MILLIS = 140;
    private static final String SELECTION_BORDER = "brainclassroom.selectionBorder";

    private ClickFeedback() { }

    /** 둘둘 덧샘처럼 여러 답을 고르는 게임에서만 선택 표시를 명시적으로 켠다. */
    public static void setSelectionBorderEnabled(AbstractButton button, boolean enabled) {
        button.putClientProperty(SELECTION_BORDER, enabled);
        button.repaint();
    }

    /** 빨간 모서리 선과 같은 곡률을 사용해 버튼 본체의 바깥 모서리를 자른다. */
    private static Shape buttonShape(double x, double y, double width, double height) {
        double radius = Math.min(Math.min(width, height) / 2,
                Math.min(8, Math.min(width, height) * 0.14) + 4);
        double right = x + width, bottom = y + height;
        Path2D path = new Path2D.Double();
        path.moveTo(x + radius, y);
        path.lineTo(right - radius, y); path.quadTo(right, y, right, y + radius);
        path.lineTo(right, bottom - radius); path.quadTo(right, bottom, right - radius, bottom);
        path.lineTo(x + radius, bottom); path.quadTo(x, bottom, x, bottom - radius);
        path.lineTo(x, y + radius); path.quadTo(x, y, x + radius, y);
        path.closePath();
        return path;
    }

    /** 화면별 테두리 색·두께·여백을 보존하고 사각 선만 공통 둥근 윤곽으로 그린다. */
    private static void paintBorder(Graphics2D g, Component component, Border border,
            int x, int y, int width, int height) {
        if (border == null || width <= 0 || height <= 0) return;
        if (border instanceof CompoundBorder compound) {
            Border outside = compound.getOutsideBorder();
            paintBorder(g, component, outside, x, y, width, height);
            java.awt.Insets insets = outside == null ? new java.awt.Insets(0, 0, 0, 0)
                    : outside.getBorderInsets(component);
            paintBorder(g, component, compound.getInsideBorder(), x + insets.left, y + insets.top,
                    width - insets.left - insets.right, height - insets.top - insets.bottom);
        } else if (border instanceof LineBorder line) {
            int thickness = line.getThickness();
            if (thickness <= 0) return;
            double inset = thickness / 2.0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(line.getLineColor());
            g.setStroke(new BasicStroke(thickness));
            g.draw(buttonShape(x + inset, y + inset, width - thickness, height - thickness));
        } else {
            border.paintBorder(component, g, x, y, width, height);
        }
    }

    public static void paintCorners(Graphics2D graphics, Rectangle bounds) {
        if (bounds.width < 12 || bounds.height < 12) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double length = Math.min(23, Math.min(bounds.width, bounds.height) * 0.28);
            double radius = Math.min(8, length / 2);
            Path2D path = new Path2D.Double();
            for (int horizontal : new int[] {-1, 1}) {
                for (int vertical : new int[] {-1, 1}) {
                    double x = horizontal == 1 ? bounds.x + 4 : bounds.getMaxX() - 4;
                    double y = vertical == 1 ? bounds.y + 4 : bounds.getMaxY() - 4;
                    path.moveTo(x, y + vertical * length);
                    path.lineTo(x, y + vertical * radius);
                    path.quadTo(x, y, x + horizontal * radius, y);
                    path.lineTo(x + horizontal * length, y);
                }
            }
            g.setColor(new Color(244, 64, 38));
            g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(path);
        } finally {
            g.dispose();
        }
    }

    private static Rectangle inset(Rectangle rectangle, double amount) {
        Rectangle bounds = new Rectangle(rectangle);
        bounds.grow(-(int) Math.ceil(bounds.width * 0.0225 * amount),
                -(int) Math.ceil(bounds.height * 0.0225 * amount));
        return bounds;
    }

    /** 네이티브 버튼의 파란 누름 배경·입체 테두리·글자 이동을 사용하지 않는다. */
    private static final class FeedbackUI extends BasicButtonUI {
        @Override protected void installDefaults(AbstractButton button) {
            super.installDefaults(button);
            if (button.getBorder() == null || button.getBorder() instanceof UIResource) {
                button.setBorder(new BorderUIResource.CompoundBorderUIResource(
                        new BorderUIResource.LineBorderUIResource(new Color(190, 195, 188)),
                        new BasicBorders.MarginBorder()));
            }
            button.setOpaque(false);
        }
        @Override protected void paintButtonPressed(Graphics g, AbstractButton button) { }
        @Override protected void paintFocus(Graphics g, AbstractButton button,
                Rectangle view, Rectangle text, Rectangle icon) { }
    }

    private static final class ButtonFeedback {
        private final AbstractButton button;
        private final Timer release;
        private boolean pressed;
        private boolean selected;
        private boolean cancelledSelection;
        private long releasedNanos;
        private final ContainerAdapter children = new ContainerAdapter() {
            @Override public void componentAdded(ContainerEvent event) { watch(event.getChild(), true); }
            @Override public void componentRemoved(ContainerEvent event) { watch(event.getChild(), false); }
        };
        // 자식 그림·글자에 리스너나 툴팁이 있어도 전체 버튼이 하나의 클릭 대상으로 동작한다.
        private final MouseAdapter forward = new MouseAdapter() {
            private void relay(MouseEvent event) {
                MouseEvent translated = SwingUtilities.convertMouseEvent(event.getComponent(), event, button);
                if (event.getID() == MouseEvent.MOUSE_EXITED && button.contains(translated.getPoint())) return;
                button.dispatchEvent(translated);
            }
            @Override public void mouseEntered(MouseEvent event) { relay(event); }
            @Override public void mouseExited(MouseEvent event) { relay(event); }
            @Override public void mouseMoved(MouseEvent event) { relay(event); }
            @Override public void mouseDragged(MouseEvent event) { relay(event); }
            @Override public void mousePressed(MouseEvent event) { relay(event); }
            @Override public void mouseReleased(MouseEvent event) { relay(event); }
        };

        private ButtonFeedback(AbstractButton button) {
            this.button = button;
            selected = button.isSelected();
            button.setRolloverEnabled(true);
            release = new Timer(16, event -> {
                if (releaseAmount() == 0) reset();
                button.repaint();
            });
            button.addChangeListener(event -> {
                if (Boolean.TRUE.equals(button.getClientProperty(SELECTION_BORDER))) {
                    if (selected && !button.isSelected()) cancelledSelection = true;
                    else if (button.isSelected()) cancelledSelection = false;
                }
                selected = button.isSelected();
                boolean next = button.isEnabled() && button.getModel().isPressed() && button.getModel().isArmed();
                if (!button.isEnabled()) reset();
                else if (next) { release.stop(); releasedNanos = 0; }
                else if (pressed && button.getModel().isArmed()) {
                    releasedNanos = System.nanoTime();
                    release.restart();
                }
                pressed = next;
                button.repaint();
            });
            button.addMouseListener(new MouseAdapter() {
                private void resetCancellation() { cancelledSelection = false; button.repaint(); }
                @Override public void mouseEntered(MouseEvent event) { resetCancellation(); }
                @Override public void mouseExited(MouseEvent event) { resetCancellation(); }
            });
            button.addContainerListener(children);
            for (Component child : button.getComponents()) watch(child, true);
            button.addHierarchyListener(event -> {
                if ((event.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0
                        && !button.isShowing()) clearInteraction();
            });
        }

        private void watch(Component component, boolean add) {
            if (component instanceof AbstractButton) return;
            if (add) { component.addMouseListener(forward); component.addMouseMotionListener(forward); }
            else { component.removeMouseListener(forward); component.removeMouseMotionListener(forward); }
            if (component instanceof Container container) {
                if (add) container.addContainerListener(children); else container.removeContainerListener(children);
                for (Component child : container.getComponents()) watch(child, add);
            }
        }

        private double releaseAmount() {
            return releasedNanos == 0 ? 0 : Math.max(0,
                    1 - (System.nanoTime() - releasedNanos) / (RELEASE_MILLIS * 1_000_000.0));
        }
        private void background(Graphics2D g) {
            if (button.isContentAreaFilled()) {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(button.getBackground());
                g.fill(buttonShape(0, 0, button.getWidth(), button.getHeight()));
            }
        }
        private void border(Graphics graphics) {
            if (!button.isBorderPainted()) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try { paintBorder(g, button, button.getBorder(), 0, 0, button.getWidth(), button.getHeight()); }
            finally { g.dispose(); }
        }
        private void paint(Graphics2D g) {
            boolean selectionEnabled = Boolean.TRUE.equals(button.getClientProperty(SELECTION_BORDER));
            boolean retained = selectionEnabled && button.isSelected();
            boolean hovered = button.getModel().isRollover() && !(selectionEnabled && cancelledSelection);
            if (button.isEnabled() && (retained || hovered || pressed)) {
                paintCorners(g, inset(new Rectangle(0, 0, button.getWidth(), button.getHeight()),
                        pressed ? 1 : releaseAmount()));
            }
        }
        private void reset() { release.stop(); releasedNanos = 0; pressed = false; }
        private void clearInteraction() {
            // 화면이 숨겨질 때 mouseExited가 오지 않아도 이전 호버/누름이 남지 않게 한다.
            button.getModel().setArmed(false);
            button.getModel().setPressed(false);
            button.getModel().setRollover(false);
            reset();
            button.repaint();
        }
    }

    @SuppressWarnings({"serial", "this-escape"})
    public static class Button extends JButton {
        private final ButtonFeedback feedback = new ButtonFeedback(this);
        public Button() { super(); }
        public Button(String text) { super(text); }
        public Button(Icon icon) { super(icon); }
        @Override public void updateUI() { setUI(new FeedbackUI()); }
        @Override public void paint(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                feedback.background(g);
                g.clip(buttonShape(0, 0, getWidth(), getHeight()));
                super.paint(g);
            }
            finally { g.dispose(); }
            feedback.paint((Graphics2D) graphics);
        }
        @Override protected void paintBorder(Graphics graphics) { feedback.border(graphics); }
        @Override public void removeNotify() { feedback.clearInteraction(); super.removeNotify(); }
    }

    @SuppressWarnings({"serial", "this-escape"})
    public static class ToggleButton extends JToggleButton {
        private final ButtonFeedback feedback = new ButtonFeedback(this);
        public ToggleButton() { super(); }
        public ToggleButton(String text) { super(text); }
        public ToggleButton(String text, boolean selected) { super(text, selected); }
        public ToggleButton(String text, Icon icon) { super(text, icon); }
        @Override public void updateUI() { setUI(new FeedbackUI()); }
        @Override public void paint(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                feedback.background(g);
                g.clip(buttonShape(0, 0, getWidth(), getHeight()));
                super.paint(g);
            }
            finally { g.dispose(); }
            feedback.paint((Graphics2D) graphics);
        }
        @Override protected void paintBorder(Graphics graphics) { feedback.border(graphics); }
        @Override public void removeNotify() { feedback.clearInteraction(); super.removeNotify(); }
    }

    @SuppressWarnings({"serial", "this-escape"})
    public static class CheckBox extends JCheckBox {
        private final ButtonFeedback feedback = new ButtonFeedback(this);
        public CheckBox(String text) { super(text); }
        @Override public void updateUI() { setUI(new FeedbackUI()); }
        @Override public void paint(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                feedback.background(g);
                g.clip(buttonShape(0, 0, getWidth(), getHeight()));
                super.paint(g);
            }
            finally { g.dispose(); }
            feedback.paint((Graphics2D) graphics);
        }
        @Override protected void paintBorder(Graphics graphics) { feedback.border(graphics); }
        @Override public void removeNotify() { feedback.clearInteraction(); super.removeNotify(); }
    }

    private static JButton arrow(String text) {
        JButton button = new Button();
        // 한컴 글꼴에 없는 삼각형 문자는 벡터로 그려 깨진 글리프를 피한다.
        button.setIcon(new javax.swing.Icon() {
            @Override public int getIconWidth() { return 12; }
            @Override public int getIconHeight() { return 10; }
            @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(component.isEnabled() ? component.getForeground() : new Color(155, 159, 153));
                boolean up = "▴".equals(text);
                g.fillPolygon(new int[] {x + 1, x + 6, x + 11},
                        new int[] {y + (up ? 8 : 2), y + (up ? 1 : 9), y + (up ? 8 : 2)}, 3);
                g.dispose();
            }
        });
        button.setMargin(new java.awt.Insets(0, 0, 0, 0));
        button.setFocusable(false);
        button.setPreferredSize(new java.awt.Dimension(22, 16));
        return button;
    }

    @SuppressWarnings("serial")
    public static class ComboBox<E> extends JComboBox<E> {
        public ComboBox() { super(); }
        public ComboBox(E[] items) { super(items); }
        @Override public void updateUI() {
            setUI(new BasicComboBoxUI() {
                @Override protected JButton createArrowButton() { return arrow("▾"); }
            });
        }
    }

    @SuppressWarnings("serial")
    public static class Spinner extends JSpinner {
        public Spinner(SpinnerModel model) { super(model); }
        @Override public void updateUI() {
            setUI(new BasicSpinnerUI() {
                @Override protected Component createNextButton() {
                    JButton button = arrow("▴");
                    button.setName("Spinner.nextButton");
                    installNextButtonListeners(button);
                    return button;
                }
                @Override protected Component createPreviousButton() {
                    JButton button = arrow("▾");
                    button.setName("Spinner.previousButton");
                    installPreviousButtonListeners(button);
                    return button;
                }
            });
        }
    }

    /** 직접 그린 클릭 대상은 실제 입력 가능한 영역만 전달한다. */
    public static final class Regions extends MouseAdapter {
        private final JComponent owner;
        private final Function<Point, Rectangle> targetAt;
        private final Timer release;
        private Point pointer;
        private Rectangle clicked;
        private long clickedNanos;
        public Regions(JComponent owner, Function<Point, Rectangle> targetAt) {
            this.owner = owner;
            this.targetAt = targetAt;
            release = new Timer(16, event -> {
                if (amount() == 0) { ((Timer) event.getSource()).stop(); clicked = null; }
                owner.repaint();
            });
            owner.addMouseListener(this);
            owner.addMouseMotionListener(this);
            owner.addHierarchyListener(event -> {
                if ((event.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0
                        && !owner.isShowing()) reset();
            });
        }
        @Override public void mouseEntered(MouseEvent event) { mouseMoved(event); }
        @Override public void mouseMoved(MouseEvent event) { pointer = event.getPoint(); owner.repaint(); }
        @Override public void mouseDragged(MouseEvent event) { mouseMoved(event); }
        @Override public void mouseExited(MouseEvent event) { reset(); }
        @Override public void mousePressed(MouseEvent event) {
            if (!SwingUtilities.isLeftMouseButton(event)) return;
            pointer = event.getPoint();
            Rectangle target = targetAt.apply(pointer);
            if (target != null) pulse(target);
        }
        public void pulse(Rectangle bounds) {
            clicked = new Rectangle(bounds); clickedNanos = System.nanoTime(); release.restart(); owner.repaint();
        }
        private double amount() {
            return clicked == null ? 0 : Math.max(0,
                    1 - (System.nanoTime() - clickedNanos) / (RELEASE_MILLIS * 1_000_000.0));
        }
        public void paint(Graphics2D g) {
            Rectangle hovered = pointer == null ? null : targetAt.apply(pointer);
            Rectangle target = amount() > 0 ? inset(clicked, amount()) : hovered;
            if (target != null) paintCorners(g, target);
        }
        public void reset() { release.stop(); pointer = null; clicked = null; owner.repaint(); }
    }
}
