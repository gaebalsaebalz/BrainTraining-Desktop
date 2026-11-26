package brainclassroom.frontend;

import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** Run separately on a desktop: checks native mode changes without touching student data. */
public final class WindowDisplayModeDesktopCheck {
    private WindowDisplayModeDesktopCheck() { }

    public static void main(String[] args) throws Exception {
        if (GraphicsEnvironment.isHeadless()) throw new IllegalStateException("Desktop required");
        JFrame[] window = new JFrame[1];
        AtomicInteger detached = new AtomicInteger();
        AtomicInteger ticks = new AtomicInteger();
        Timer timer = new Timer(20, event -> ticks.incrementAndGet());
        try {
            SwingUtilities.invokeAndWait(() -> {
                JFrame frame = new JFrame("화면 모드 확인");
                window[0] = frame;
                JPanel game = new JPanel() {
                    @Override public void removeNotify() { detached.incrementAndGet(); super.removeNotify(); }
                };
                game.setPreferredSize(new Dimension(1220, 940));
                JTextField answer = new JTextField("진행 중인 답안", 20);
                game.add(answer);
                frame.setContentPane(game);
                new WindowDisplayMode(frame).prepareFixedWindow();
                frame.setVisible(true);
                timer.start();
                Rectangle fixed = frame.getBounds();
                var scale = frame.getGraphicsConfiguration().getDefaultTransform();
                check(!frame.isResizable(), "fixed window cannot be resized");
                check(frame.getGraphicsConfiguration().getBounds().contains(fixed), "fixed window fits display");
                var controls = java.util.Arrays.stream(frame.getJMenuBar().getComponents())
                        .filter(JButton.class::isInstance).map(JButton.class::cast).toList();
                check(controls.stream().map(JButton::getName).toList().equals(java.util.List.of(
                        "window-minimize", "window-display-mode", "window-close")),
                        "controls appear in minimize, square, close order");
                check(controls.stream().allMatch(button -> button.getText().isEmpty() && button.getIcon() != null),
                        "all three controls use icons without visible labels");
                var toggle = frame.getRootPane().getActionMap().get("toggle-window-display-mode");
                controls.get(1).doClick(0);
                check(frame.getBounds().equals(frame.getGraphicsConfiguration().getBounds()),
                        "square button fills the current monitor");
                check(frame.isUndecorated(), "full screen has no native title bar");
                frame.getRootPane().getActionMap().get("toggle-window-display-mode")
                        .actionPerformed(new ActionEvent(frame, ActionEvent.ACTION_PERFORMED, "F11"));
                check(frame.getBounds().equals(fixed), "F11 restores original fixed bounds");
                check(frame.getGraphicsConfiguration().getDefaultTransform().equals(scale),
                        "Windows display scaling remains unchanged");
                check(detached.get() == 0 && frame.getContentPane() == game,
                        "mode changes never detach the active game");
                check(answer.getText().equals("진행 중인 답안") && timer.isRunning(),
                        "answer and running game timer survive both transitions");
                toggle.actionPerformed(new ActionEvent(frame, ActionEvent.ACTION_PERFORMED, "F11"));
                JButton minimize = (JButton) frame.getJMenuBar().getComponent(2);
                minimize.doClick(0);
                check(frame.getBounds().equals(fixed), "minimize exits full screen");
                check((frame.getState() & JFrame.ICONIFIED) != 0, "minimize works");
                check(detached.get() == 0, "minimize keeps game attached");
                frame.setState(JFrame.NORMAL);
            });
            Thread.sleep(100);
            check(ticks.get() > 0, "game timer continues after switching");
            System.out.println("PASS: fixed startup, icon-only controls, F11 full screen/restore, minimize and live game preservation");
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                timer.stop();
                if (window[0] != null) {
                    var device = window[0].getGraphicsConfiguration().getDevice();
                    if (device.getFullScreenWindow() == window[0]) device.setFullScreenWindow(null);
                    window[0].dispose();
                }
            });
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
