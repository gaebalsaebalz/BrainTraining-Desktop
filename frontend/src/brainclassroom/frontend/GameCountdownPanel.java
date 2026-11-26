package brainclassroom.frontend;

import brainclassroom.game.GameFonts;
import java.awt.BorderLayout;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** 학습·테스트의 공통 3·2·1 화면. 완료 콜백에서만 실제 게임과 제한시간을 시작한다. */
@SuppressWarnings("serial")
final class GameCountdownPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final JLabel number = new JLabel("3", SwingConstants.CENTER);
    private final Timer timer;
    private final Runnable onComplete;
    private int remaining = 3;
    private boolean started;
    private boolean stopped;

    GameCountdownPanel(String areaId, String title, Runnable onComplete) {
        super(new BorderLayout());
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("카운트다운은 EDT에서 생성해야 합니다.");
        }
        this.onComplete = Objects.requireNonNull(onComplete);
        setName("game-countdown-page");
        var theme = AssessmentTheme.forArea(areaId);
        JPanel body = new AssessmentBackdropPanel(theme);
        body.setLayout(new BorderLayout(12, 12));
        body.setBorder(BorderFactory.createEmptyBorder(80, 80, 80, 80));
        JLabel heading = Ui.label(title + " 시작!", 32, true);
        heading.setHorizontalAlignment(SwingConstants.CENTER);
        body.add(heading, BorderLayout.NORTH);
        number.setName("game-countdown");
        number.setFont(GameFonts.at(190));
        number.setForeground(theme.accentDark());
        body.add(number, BorderLayout.CENTER);
        JLabel instruction = Ui.label("화면을 보고 바로 시작해요", 20, false);
        instruction.setHorizontalAlignment(SwingConstants.CENTER);
        body.add(instruction, BorderLayout.SOUTH);
        add(body, BorderLayout.CENTER);
        updateNumber();
        timer = new Timer(1_000, event -> advanceCountdown());
    }

    void startCountdown() {
        if (started || stopped) return;
        started = true;
        timer.start();
    }

    void advanceCountdown() {
        if (!started || stopped) return;
        if (remaining > 1) {
            remaining--;
            updateNumber();
        } else {
            stopCountdown();
            onComplete.run();
        }
    }

    void stopCountdown() {
        stopped = true;
        timer.stop();
    }

    boolean isCountdownRunning() { return timer.isRunning(); }

    private void updateNumber() {
        number.setText(Integer.toString(remaining));
        number.getAccessibleContext().setAccessibleName("게임 시작까지 " + remaining + "초");
    }

    @Override public void removeNotify() {
        stopCountdown();
        super.removeNotify();
    }
}
