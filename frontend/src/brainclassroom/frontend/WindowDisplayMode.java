package brainclassroom.frontend;

import java.awt.Color;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.Icon;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.KeyStroke;

/** Keeps the same live game attached while switching between fixed and full-screen modes. */
final class WindowDisplayMode {
    private enum ControlIcon { MINIMIZE, MAXIMIZE, CLOSE }

    private final JFrame frame;
    private final JButton modeButton;
    private boolean fullScreen;
    private Rectangle fixedBounds;

    WindowDisplayMode(JFrame frame) {
        this.frame = frame;
        // One undecorated peer avoids dispose/removeNotify, which would stop an active game.
        frame.setUndecorated(true);
        frame.setResizable(false);
        JMenuBar bar = new JMenuBar();
        bar.setBackground(Ui.GREEN);
        bar.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 8));
        JLabel title = Ui.label("두뇌성장교실", 18, new Color(255, 251, 220));
        bar.add(title);
        bar.add(Box.createHorizontalGlue());
        bar.add(windowButton("window-minimize", "최소화", ControlIcon.MINIMIZE, () -> {
            leaveFullScreen();
            frame.setState(JFrame.ICONIFIED);
        }));
        bar.add(Box.createHorizontalStrut(8));
        modeButton = windowButton("window-display-mode", "전체 화면", ControlIcon.MAXIMIZE, this::toggle);
        bar.add(modeButton);
        bar.add(Box.createHorizontalStrut(8));
        bar.add(windowButton("window-close", "닫기", ControlIcon.CLOSE, () -> {
            leaveFullScreen();
            frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
        }));
        frame.setJMenuBar(bar);
        frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke("F11"), "toggle-window-display-mode");
        frame.getRootPane().getActionMap().put("toggle-window-display-mode", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { toggle(); }
        });
        MouseAdapter drag = new MouseAdapter() {
            private Point pressedAt;
            private Point windowAt;
            @Override public void mousePressed(MouseEvent event) {
                pressedAt = event.getLocationOnScreen();
                windowAt = frame.getLocation();
            }
            @Override public void mouseDragged(MouseEvent event) {
                if (!fullScreen && pressedAt != null) {
                    Point now = event.getLocationOnScreen();
                    frame.setLocation(windowAt.x + now.x - pressedAt.x, windowAt.y + now.y - pressedAt.y);
                }
            }
            @Override public void mouseReleased(MouseEvent event) { pressedAt = null; }
        };
        bar.addMouseListener(drag);
        bar.addMouseMotionListener(drag);
        title.addMouseListener(drag);
        title.addMouseMotionListener(drag);
    }

    void prepareFixedWindow() {
        frame.pack();
        Rectangle area = workingArea(frame.getGraphicsConfiguration());
        int width = Math.min(frame.getWidth(), area.width);
        int height = Math.min(frame.getHeight(), area.height);
        fixedBounds = new Rectangle(area.x + (area.width - width) / 2,
                area.y + (area.height - height) / 2, width, height);
        frame.setBounds(fixedBounds);
    }

    private void toggle() {
        if (fullScreen) {
            leaveFullScreen();
        } else {
            fixedBounds = frame.getBounds();
            fullScreen = true;
            // Borderless full screen keeps Windows DPI scaling stable on return to the fixed window.
            frame.setBounds(frame.getGraphicsConfiguration().getBounds());
            frame.toFront();
        }
        updateModeDescription();
        frame.revalidate();
        frame.repaint();
    }

    private void leaveFullScreen() {
        if (!fullScreen) return;
        fullScreen = false;
        frame.setBounds(fixedBounds);
        updateModeDescription();
    }

    private void updateModeDescription() {
        String description = fullScreen ? "고정 창" : "전체 화면";
        modeButton.setToolTipText(description);
        modeButton.getAccessibleContext().setAccessibleName(description);
    }

    private static JButton windowButton(String name, String description, ControlIcon icon, Runnable action) {
        JButton button = Ui.button(name, "", action);
        button.setIcon(new Icon() {
            @Override public int getIconWidth() { return 16; }
            @Override public int getIconHeight() { return 16; }
            @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Ui.INK);
                g.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                switch (icon) {
                    case MINIMIZE -> g.drawLine(x + 2, y + 12, x + 14, y + 12);
                    case MAXIMIZE -> g.drawRect(x + 3, y + 3, 10, 10);
                    case CLOSE -> {
                        g.drawLine(x + 3, y + 3, x + 13, y + 13);
                        g.drawLine(x + 13, y + 3, x + 3, y + 13);
                    }
                }
                g.dispose();
            }
        });
        button.getAccessibleContext().setAccessibleName(description);
        button.setToolTipText(description);
        button.setMargin(new Insets(5, 12, 5, 12));
        button.setPreferredSize(new Dimension(42, 34));
        button.setMaximumSize(button.getPreferredSize());
        button.setFocusable(false);
        button.setBackground(new Color(255, 251, 220));
        button.setForeground(Ui.INK);
        return button;
    }

    private static Rectangle workingArea(GraphicsConfiguration configuration) {
        Rectangle area = new Rectangle(configuration.getBounds());
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);
        area.x += insets.left;
        area.y += insets.top;
        area.width -= insets.left + insets.right;
        area.height -= insets.top + insets.bottom;
        return area;
    }
}
