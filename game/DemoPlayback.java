package brainclassroom.game;

import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.Objects;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

/** 독립 예시 세션에서 실제 입력을 재생한다. 정답 판정·문제 전환은 본 게임이 처리한다. */
public final class DemoPlayback {
    public static final int PROBLEM_COUNT = 3;
    private static final long READ_MILLIS = 1_500;
    private static final long HOVER_MILLIS = 600;
    private static final long PRESS_MILLIS = 150;
    private static final long DRAG_MILLIS = 800;

    public record Target(JComponent component, Supplier<Point> from, Supplier<Point> to) {
        public Target {
            Objects.requireNonNull(component); Objects.requireNonNull(from);
        }
        public static Target button(AbstractButton button) {
            return point(button, () -> new Point(button.getWidth() / 2, button.getHeight() / 2));
        }
        public static Target point(JComponent component, Supplier<Point> point) {
            return new Target(component, point, null);
        }
        public static Target region(JComponent component, Supplier<Rectangle> bounds) {
            return point(component, () -> {
                Rectangle rectangle = bounds.get();
                return new Point((int) rectangle.getCenterX(), (int) rectangle.getCenterY());
            });
        }
    }

    private final Supplier<?> question;
    private final IntSupplier correctCount;
    private final IntFunction<Target> nextInput;
    private final Runnable stopGame;
    private Object visibleQuestion;
    private Object lastAnsweredQuestion;
    private Target target;
    private Point pointer;
    private long readyAt;
    private long actionStarted;
    private long finishedAt = -1;
    private int inputIndex;
    private int previousCorrect;
    private boolean pressed;
    private boolean finished;
    private boolean stopped;

    public DemoPlayback(Supplier<?> question, IntSupplier correctCount,
            IntFunction<Target> nextInput, Runnable stopGame) {
        this.question = Objects.requireNonNull(question);
        this.correctCount = Objects.requireNonNull(correctCount);
        this.nextInput = Objects.requireNonNull(nextInput);
        this.stopGame = Objects.requireNonNull(stopGame);
    }

    public void advance(long elapsedNanos) {
        if (stopped || finished) return;
        long now = elapsedNanos / 1_000_000L;
        Object current = question.get();
        int solved = correctCount.getAsInt();
        if (solved > previousCorrect) {
            lastAnsweredQuestion = visibleQuestion;
            previousCorrect = solved;
        }
        if (!Objects.equals(current, visibleQuestion)) {
            clearTarget();
            visibleQuestion = current;
            inputIndex = 0;
            readyAt = now + READ_MILLIS;
        }
        if (solved >= PROBLEM_COUNT) {
            clearTarget();
            // 세 번째 정답의 본래 애니메이션과 다음 문제 전환까지 기다린다.
            if (!Objects.equals(current, lastAnsweredQuestion)) {
                if (finishedAt < 0) finishedAt = now + READ_MILLIS;
                finished = now >= finishedAt;
            }
            return;
        }
        if (target == null) {
            if (now < readyAt || current == null) return;
            target = nextInput.apply(inputIndex);
            if (target == null) return;
            actionStarted = now;
            pointer = target.from().get();
            mouse(MouseEvent.MOUSE_ENTERED, pointer, false);
        }
        long progress = now - actionStarted;
        if (!pressed) {
            pointer = target.from().get();
            mouse(MouseEvent.MOUSE_MOVED, pointer, false);
            if (progress < HOVER_MILLIS) return;
            pressed = true;
            mouse(MouseEvent.MOUSE_PRESSED, pointer, true);
            return;
        }
        long hold = target.to() == null ? PRESS_MILLIS : DRAG_MILLIS;
        if (target.to() != null) {
            Point start = target.from().get(), end = target.to().get();
            double fraction = Math.min(1, (progress - HOVER_MILLIS) / (double) hold);
            pointer = new Point((int) Math.round(start.x + (end.x - start.x) * fraction),
                    (int) Math.round(start.y + (end.y - start.y) * fraction));
            mouse(MouseEvent.MOUSE_DRAGGED, pointer, true);
        } else {
            pointer = target.from().get();
        }
        if (progress >= HOVER_MILLIS + hold) {
            mouse(MouseEvent.MOUSE_RELEASED, pointer, false);
            pressed = false;
            clearTarget();
            inputIndex++;
            readyAt = now + 450;
        }
    }

    private void mouse(int id, Point point, boolean down) {
        int button = id == MouseEvent.MOUSE_PRESSED || id == MouseEvent.MOUSE_RELEASED
                ? MouseEvent.BUTTON1 : MouseEvent.NOBUTTON;
        target.component().dispatchEvent(new MouseEvent(target.component(), id, System.currentTimeMillis(),
                down ? InputEvent.BUTTON1_DOWN_MASK : 0, point.x, point.y, 1, false, button));
    }

    private void clearTarget() {
        if (target != null) {
            Point outside = new Point(-10, -10);
            mouse(MouseEvent.MOUSE_EXITED, outside, false);
            if (pressed) mouse(MouseEvent.MOUSE_RELEASED, outside, false);
        }
        target = null; pointer = null; pressed = false;
    }

    public Point pointerIn(Component root) {
        return target == null || pointer == null ? null
                : SwingUtilities.convertPoint(target.component(), pointer, root);
    }
    public int completedProblems() { return correctCount.getAsInt(); }
    public boolean finished() { return finished; }
    public void stop() { stopped = true; clearTarget(); stopGame.run(); }

    public static AbstractButton buttonNamed(Container parent, String name) {
        for (Component child : parent.getComponents()) {
            if (child instanceof AbstractButton button && name.equals(button.getName())) return button;
            if (child instanceof Container container) {
                AbstractButton button = buttonNamed(container, name);
                if (button != null) return button;
            }
        }
        return null;
    }
}
