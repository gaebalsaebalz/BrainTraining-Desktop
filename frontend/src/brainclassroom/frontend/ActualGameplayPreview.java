package brainclassroom.frontend;

import brainclassroom.game.DemoPlayback;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Objects;
import java.util.function.LongConsumer;
import java.util.function.Supplier;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.Timer;

/** 실제 플레이 패널을 원래 크기로 배치하고 비율을 유지해 보여 주는 읽기 전용 미리보기. */
@SuppressWarnings("serial")
abstract class ActualGameplayPreview extends JPanel {
    static final Dimension PLAY_SIZE = new Dimension(1120, 820);
    record Playback(JComponent view, DemoPlayback demo, LongConsumer advanceClock) {
        Playback {
            Objects.requireNonNull(view); Objects.requireNonNull(demo); Objects.requireNonNull(advanceClock);
        }
    }

    private final Supplier<Playback> factory;
    private final Timer frames;
    private Playback playback;
    private long startedNanos;

    ActualGameplayPreview(String name, String title, Supplier<Playback> factory) {
        this.factory = Objects.requireNonNull(factory);
        setName(name);
        setBackground(new Color(238, 242, 236));
        setPreferredSize(new Dimension(760, 560));
        setMinimumSize(new Dimension(0, 200));
        getAccessibleContext().setAccessibleName(title + " · 실제 플레이 화면 미리보기");
        frames = new Timer(50, event -> refreshPreview());
        frames.setCoalesce(true);
        // 실제 패널은 자식으로 붙이지 않는다. 미리보기의 입력·포커스가 게임을 조작하지 않게 한다.
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (isShowing()) startDemo(); else stopDemo();
            }
        });
        startDemo();
    }

    final void startDemo() {
        if (frames.isRunning()) return;
        replacePlayback();
        frames.start();
    }

    final void stopDemo() {
        frames.stop();
        if (playback != null) playback.demo().stop();
    }

    final boolean isDemoRunning() { return frames.isRunning(); }
    final JComponent gameplayView() { return playback.view(); }
    final int completedDemoProblems() { return playback.demo().completedProblems(); }

    private void replacePlayback() {
        if (playback != null) playback.demo().stop();
        playback = factory.get();
        playback.view().setSize(PLAY_SIZE);
        startedNanos = System.nanoTime();
        layoutGameplay(playback.view());
        playback.advanceClock().accept(0);
        playback.demo().advance(0);
    }

    private void refreshPreview() {
        advancePreview(System.nanoTime() - startedNanos);
    }

    final void advancePreview(long elapsedNanos) {
        if (!frames.isRunning()) return;
        playback.advanceClock().accept(elapsedNanos);
        layoutGameplay(playback.view());
        playback.demo().advance(elapsedNanos);
        if (playback.demo().finished()) replacePlayback();
        repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (playback == null) return;
        JComponent game = playback.view();
        layoutGameplay(game);
        double scale = Math.min(getWidth() / (double) PLAY_SIZE.width, getHeight() / (double) PLAY_SIZE.height);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate((getWidth() - PLAY_SIZE.width * scale) / 2, (getHeight() - PLAY_SIZE.height * scale) / 2);
            g.scale(scale, scale);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            game.printAll(g);
            java.awt.Point pointer = playback.demo().pointerIn(game);
            if (pointer != null) {
                g.translate(pointer.x, pointer.y);
                java.awt.geom.Path2D cursor = new java.awt.geom.Path2D.Double();
                cursor.moveTo(0, 0); cursor.lineTo(0, 27); cursor.lineTo(7, 21);
                cursor.lineTo(12, 32); cursor.lineTo(17, 30); cursor.lineTo(12, 19);
                cursor.lineTo(23, 19); cursor.closePath();
                g.setColor(Color.WHITE); g.fill(cursor);
                g.setColor(new Color(40, 45, 42)); g.setStroke(new java.awt.BasicStroke(2)); g.draw(cursor);
            }
        } finally { g.dispose(); }
    }

    static void layoutGameplay(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) layoutGameplay(container);
        }
    }

    @Override public void removeNotify() { stopDemo(); super.removeNotify(); }
}
