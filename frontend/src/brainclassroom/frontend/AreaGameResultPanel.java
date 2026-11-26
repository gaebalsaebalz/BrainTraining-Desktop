package brainclassroom.frontend;

import brainclassroom.model.AreaGameRecord;
import brainclassroom.model.StarterAssessmentRecord;
import brainclassroom.onboarding.StarterAssessmentService;
import brainclassroom.onboarding.StudentProfile;
import brainclassroom.service.ClassroomService;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.concurrent.ExecutionException;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingWorker;

/** 한 분야를 마친 결과를 별도 기록으로 저장한다. 재시도는 같은 완료 ID를 사용한다. */
@SuppressWarnings("serial")
final class AreaGameResultPanel extends ChalkboardPanel {
    private final ClassroomService records;
    private final AreaGameRecord record;
    private final JLabel status = Ui.label(" ", 17, false);
    private final JButton retrySave = Ui.button("area-game-save-retry", "저장 다시 시도", this::save);
    private final JButton again;
    private final JButton back;
    private boolean busy;

    AreaGameResultPanel(StudentProfile player, LearningArea area, StarterAssessmentService.AreaSummary summary,
            ClassroomService records, Runnable replay, Runnable toLibrary) {
        super(new BorderLayout(20, 20));
        this.records = records;
        setName("area-game-result");
        var result = summary.result();
        record = records == null ? null : records.prepareAreaGame(player.id(), new StarterAssessmentRecord.Area(
                result.areaId(), result.title(), result.correctCount(), result.attemptedCount(), result.totalCorrectResponseMillis(),
                result.reachedDifficulty(), result.score(), result.scoreMethod()));
        add(ChalkboardPanel.label(area.measurementGame() + " · 도전 결과", 29), BorderLayout.NORTH);
        JPanel side = Ui.panel(new BorderLayout()); side.add(new PlayerMascotPanel(player), BorderLayout.SOUTH);
        add(side, BorderLayout.WEST);
        JPanel card = new RoundedPanel(CHALK, 48, new GridLayout(0, 1, 0, 12));
        Ui.padding(card, 28);
        JLabel finalScore = Ui.label("최종 점수 " + result.finalScore() + "점", 42, true);
        finalScore.setName("area-game-final-score"); card.add(finalScore);
        card.add(Ui.label("정답 " + result.correctCount() + "개 · 제출 " + result.attemptedCount() + "개", 23, true));
        card.add(Ui.label("도달 단계 · " + result.reachedDifficulty() + "단계", 21, false));
        card.add(Ui.label(summary.reason() == StarterAssessmentService.AreaEndReason.TIME_EXPIRED ? "30초 도전을 마쳤어요" : "이번 도전을 마쳤어요", 19, false));
        status.setName("area-game-save-status"); card.add(status);
        add(card, BorderLayout.CENTER);
        JPanel controls = Ui.panel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 12, 0));
        again = Ui.button("area-game-again", "한 번 더 하기", replay);
        back = Ui.button("area-game-library", "게임 목록으로", toLibrary);
        retrySave.setVisible(false); controls.add(retrySave); controls.add(again); controls.add(back);
        add(controls, BorderLayout.SOUTH);
        if (records == null) status.setText("이번 결과는 저장되지 않아요."); else save();
    }

    private void save() {
        if (records == null || busy) return;
        busy = true; again.setEnabled(false); back.setEnabled(false); retrySave.setEnabled(false);
        status.setText("이번 게임 기록을 저장하는 중…");
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception { records.saveAreaGame(record); return null; }
            @Override protected void done() {
                busy = false;
                try {
                    get(); status.setText("이번 게임 기록을 저장했어요.");
                    retrySave.setVisible(false); again.setEnabled(true); back.setEnabled(true);
                } catch (InterruptedException error) { Thread.currentThread().interrupt(); failed(); }
                catch (ExecutionException error) { failed(); }
            }
            private void failed() {
                status.setText("저장하지 못했어요. 다시 시도해 주세요.");
                retrySave.setVisible(true); retrySave.setEnabled(true);
            }
        }.execute();
    }
}
