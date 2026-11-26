package brainclassroom.frontend;

import brainclassroom.model.GameType;
import brainclassroom.model.MeasurementSubmission;
import brainclassroom.model.MeasurementView;
import brainclassroom.model.RotationAnswer;
import brainclassroom.model.RotationProblemView;
import brainclassroom.model.SessionStatus;
import brainclassroom.model.SessionStatus.Storage.MeasurementResult;
import brainclassroom.model.ShapeGrid;
import brainclassroom.service.MeasurementService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.util.concurrent.ExecutionException;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import javax.swing.Timer;

@SuppressWarnings("serial")
final class SpatialMeasurementPanel extends JPanel {
    private final MeasurementService service;
    private final String userId;
    private final JPanel body = Ui.panel(new BorderLayout(16, 16));
    private final JLabel clock = Ui.label(" ", 19, true);
    private final JLabel feedback = Ui.label(" ", 19, false);
    private final JLabel storage = Ui.label(" ", 16, false);
    private final JButton backButton;
    private final JButton retry = Ui.button("measurement-retry", "저장 다시 시도", this::saveResult);
    private final Timer timer = new Timer(200, event -> refresh());
    private MeasurementView view;
    private boolean stopped;
    private boolean saving;

    SpatialMeasurementPanel(MeasurementService service, String userId, String name, Runnable back) {
        super(new BorderLayout(16, 24));
        this.service = service;
        this.userId = userId;
        setName("spatial-measurement");
        setBackground(Ui.BACKGROUND);
        Ui.padding(this, 32);

        JPanel header = Ui.panel(new BorderLayout(18, 0));
        backButton = Ui.button("measurement-back", "← 나의 교실로", () -> returnToClassroom(back));
        header.add(backButton, BorderLayout.WEST);
        header.add(Ui.label(name + "님의 회전 도형 판별", 24, true), BorderLayout.CENTER);
        clock.setName("measurement-clock");
        header.add(clock, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);

        JPanel footer = Ui.panel(new BorderLayout(12, 8));
        feedback.setName("measurement-feedback");
        storage.setName("measurement-storage");
        footer.add(feedback, BorderLayout.NORTH);
        footer.add(storage, BorderLayout.CENTER);
        retry.setVisible(false);
        footer.add(retry, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    void setPlayer(brainclassroom.onboarding.StudentProfile profile) {
        JPanel side = Ui.panel(new BorderLayout());
        side.add(new PlayerMascotPanel(profile), BorderLayout.SOUTH);
        add(side, BorderLayout.WEST);
    }

    void start() {
        try {
            showView(service.startMeasurement(userId, GameType.ROTATING_SHAPE.getGameId()));
            timer.start();
        } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException failure) {
            feedback.setText("측정을 시작하지 못했어요. 교실로 돌아가 다시 시도해 주세요.");
        }
    }

    void stop() {
        stopped = true;
        timer.stop();
        if (view != null && view.getStatus() == SessionStatus.IN_PROGRESS) {
            try {
                service.cancelMeasurement(view.getSessionId());
            } catch (IllegalStateException alreadyEnded) {
                // The time limit may have elapsed before the Back button was pressed.
            }
        }
    }

    brainclassroom.game.DemoPlayback previewPlayback(java.util.function.IntSupplier answer) {
        return new brainclassroom.game.DemoPlayback(() -> view.getCurrentProblem().getProblemId(),
                () -> view.getCorrectCount(), index -> {
                    var button = brainclassroom.game.DemoPlayback.buttonNamed(body,
                            "measurement-option-" + answer.getAsInt());
                    return button == null ? null : brainclassroom.game.DemoPlayback.Target.button(button);
                }, this::stop);
    }

    private void returnToClassroom(Runnable back) {
        if (view != null && view.getStatus() == SessionStatus.IN_PROGRESS) {
            try {
                view = service.cancelMeasurement(view.getSessionId());
            } catch (IllegalStateException alreadyEnded) {
                refresh();
                return;
            }
        }
        back.run();
    }

    void refresh() {
        if (stopped || view.getStatus() != SessionStatus.IN_PROGRESS) {
            return;
        }
        MeasurementView latest = service.getMeasurementView(view.getSessionId());
        if (latest.getStatus() == SessionStatus.IN_PROGRESS) {
            view = latest;
            updateClock();
        } else {
            showView(latest);
        }
    }

    private void submit(String problemId, int option) {
        if (stopped || view.getStatus() != SessionStatus.IN_PROGRESS
                || !problemId.equals(view.getCurrentProblem().getProblemId())) {
            return;
        }
        try {
            MeasurementSubmission response = service.submitMeasurementInput(
                    view.getSessionId(), new RotationAnswer(problemId, option));
            feedback.setText(response.getJudgement().isCorrect() ? "직전 문제 · 정답이에요!"
                    : "직전 문제 · 정답은 " + response.getJudgement().getCorrectOptionNumber() + "번이에요.");
            showView(response.getView());
        } catch (IllegalStateException | IllegalArgumentException failure) {
            refresh();
            if (view.getStatus() == SessionStatus.IN_PROGRESS) {
                feedback.setText("답안을 처리하지 못했어요. 문제를 확인하고 다시 시도해 주세요.");
            }
        }
    }

    private void showView(MeasurementView updated) {
        view = updated;
        updateClock();
        body.removeAll();
        if (view.getStatus() == SessionStatus.IN_PROGRESS) {
            showProblem(view.getCurrentProblem());
        } else {
            timer.stop();
            showResult();
            if (view.getStatus() == SessionStatus.COMPLETED) {
                saveResult();
            }
        }
        body.revalidate();
        body.repaint();
    }

    private void updateClock() {
        clock.setText(view.getStatus() == SessionStatus.IN_PROGRESS
                ? "남은 시간 " + (view.getRemainingMillis() + 999) / 1_000 + "초" : "측정 종료");
    }

    private void showProblem(RotationProblemView problem) {
        body.setName("measurement-problem");
        body.add(Ui.label("문제 " + (view.getCompletedQuestions() + 1)
                + " · 기준 도형을 돌린 모양을 골라요.", 22, true), BorderLayout.NORTH);
        JLabel base = Ui.label("기준 도형", 18, true);
        base.setIcon(new ShapeIcon(problem.getBaseShape()));
        base.setHorizontalAlignment(JLabel.CENTER);
        base.setHorizontalTextPosition(JLabel.CENTER);
        base.setVerticalTextPosition(JLabel.BOTTOM);
        JPanel question = Ui.panel(new GridLayout(2, 1, 14, 14));
        question.add(base);
        JPanel options = Ui.panel(new GridLayout(1, 0, 14, 0));
        for (int i = 0; i < problem.getOptions().size(); i++) {
            int option = i + 1;
            JButton choice = Ui.button("measurement-option-" + option, option + "번",
                    () -> submit(problem.getProblemId(), option));
            choice.setIcon(new ShapeIcon(problem.getOptions().get(i)));
            choice.setHorizontalTextPosition(JButton.CENTER);
            choice.setVerticalTextPosition(JButton.BOTTOM);
            options.add(choice);
        }
        question.add(options);
        body.add(question, BorderLayout.CENTER);
    }

    private void showResult() {
        body.setName("measurement-result");
        JPanel summary = Ui.panel(new GridLayout(0, 1, 10, 12));
        summary.add(Ui.label("공간지각 측정 결과", 32, true));
        summary.add(Ui.label("정답 " + view.getCorrectCount() + "개 · 오답 " + view.getIncorrectCount() + "개", 24, true));
        String reason = switch (view.getEndReason()) {
            case "QUESTION_LIMIT" -> "준비된 문제를 모두 풀었어요.";
            case "TIME_EXPIRED", "TOTAL_TIME_LIMIT" -> "제한 시간이 끝났어요.";
            default -> "측정이 끝났어요.";
        };
        summary.add(Ui.label(reason, 18, false));
        body.add(summary, BorderLayout.NORTH);
    }

    private void saveResult() {
        if (saving || stopped) {
            return;
        }
        saving = true;
        backButton.setEnabled(false);
        retry.setVisible(false);
        storage.setText("결과를 저장하는 중이에요.");
        String sessionId = view.getSessionId();
        new SwingWorker<MeasurementResult, Void>() {
            @Override
            protected MeasurementResult doInBackground() throws Exception {
                return service.finishMeasurement(sessionId);
            }

            @Override
            protected void done() {
                saving = false;
                backButton.setEnabled(true);
                if (stopped) {
                    return;
                }
                try {
                    MeasurementResult result = get();
                    storage.setText("미응답 " + result.getUnansweredCount()
                            + "개 · 측정 결과를 저장했어요.");
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    showSaveFailure();
                } catch (ExecutionException failed) {
                    showSaveFailure();
                }
            }
        }.execute();
    }

    private void showSaveFailure() {
        storage.setText("결과를 저장하지 못했어요. 다시 시도해 주세요.");
        retry.setVisible(true);
    }

    private record ShapeIcon(ShapeGrid shape) implements Icon {
        private static final int CELL = 26;

        @Override public int getIconWidth() { return shape.getCols() * CELL; }
        @Override public int getIconHeight() { return shape.getRows() * CELL; }

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics grid = graphics.create();
            try {
                for (int row = 0; row < shape.getRows(); row++) {
                    for (int col = 0; col < shape.getCols(); col++) {
                        grid.setColor(shape.isFilled(row, col) ? Ui.GREEN : new Color(226, 233, 224));
                        grid.fillRect(x + col * CELL, y + row * CELL, CELL - 2, CELL - 2);
                    }
                }
            } finally {
                grid.dispose();
            }
        }
    }
}
