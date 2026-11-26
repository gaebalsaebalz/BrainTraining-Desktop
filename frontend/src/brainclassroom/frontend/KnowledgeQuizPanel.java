package brainclassroom.frontend;

import brainclassroom.model.PracticeSession;
import brainclassroom.model.QuestionType;
import brainclassroom.model.QuestionView;
import brainclassroom.model.SessionStatus;
import brainclassroom.model.SessionStatus.Storage.KnowledgeResult;
import brainclassroom.service.PracticeService;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

@SuppressWarnings("serial")
final class KnowledgeQuizPanel extends JPanel {
    private static final int QUESTION_COUNT = 5;
    private static final DateTimeFormatter HISTORY_DATE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final PracticeService service;
    private final String userId;
    private final JPanel body = Ui.panel(new BorderLayout(0, 24));
    private final JLabel status = Ui.label(" ", 17, false);
    private final JButton back;
    private final JButton start = Ui.button("knowledge-start", "퀴즈 시작", this::startQuiz);
    private final JButton history = Ui.button("knowledge-history", "지난 결과", this::loadHistory);
    private final JButton retry = Ui.button("knowledge-save-retry", "저장 다시 시도", this::saveResult);
    private PracticeSession session;
    private boolean busy;

    KnowledgeQuizPanel(PracticeService service, String userId, Runnable goBack) {
        super(new BorderLayout(0, 24));
        this.service = service;
        this.userId = userId;
        setBackground(Ui.BACKGROUND);
        Ui.padding(this, 32);

        JPanel header = Ui.panel(new BorderLayout(18, 0));
        back = Ui.button("knowledge-back", "← 나의 교실로", () -> {
            if (session != null && session.getStatus() == SessionStatus.IN_PROGRESS) {
                service.cancel(session);
            }
            goBack.run();
        });
        header.add(back, BorderLayout.WEST);
        header.add(Ui.label("지식퀴즈", 28, true), BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        body.add(Ui.label("상식 문제를 풀어 보세요.", 23, true), BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);

        JPanel actions = Ui.panel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(start);
        actions.add(history);
        actions.add(retry);
        retry.setVisible(false);
        JPanel footer = Ui.panel(new BorderLayout(12, 0));
        status.setName("knowledge-status");
        footer.add(status, BorderLayout.CENTER);
        footer.add(actions, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    private void startQuiz() {
        runTask("문제를 불러오는 중이에요.", "문제를 열지 못했어요. 문제 파일을 확인해 주세요.",
                () -> service.startQuiz(userId, QUESTION_COUNT), opened -> {
                    session = opened;
                    status.setText(" ");
                    showQuestion(service.getCurrentQuestion(session));
                });
    }

    private void showQuestion(QuestionView question) {
        var progress = service.getProgress(session);
        JLabel prompt = Ui.paragraph("문제 " + progress.getCurrentQuestionNumber()
                + " / " + progress.getTotalQuestions() + "    " + question.getPrompt(), 680);
        prompt.setName("knowledge-question");
        body.removeAll();
        body.add(prompt, BorderLayout.NORTH);
        JPanel inputs = Ui.panel(new GridLayout(0, 1, 8, 12));
        if (question.getQuestionType() == QuestionType.CHOICE) {
            for (int i = 0; i < question.getOptions().size(); i++) {
                String answer = Integer.toString(i + 1);
                JButton option = Ui.button("knowledge-option-" + answer, question.getOptions().get(i),
                        () -> submit(question, answer));
                option.putClientProperty("html.disable", true);
                inputs.add(option);
            }
        } else {
            JTextField input = new JTextField(24);
            input.setName("knowledge-input");
            input.getAccessibleContext().setAccessibleName("퀴즈 답안");
            input.addActionListener(event -> submit(question, input.getText()));
            inputs.add(input);
            inputs.add(Ui.label("답을 모두 입력한 뒤 Enter를 눌러 주세요.", 15, false));
        }
        JPanel form = Ui.panel(new BorderLayout());
        form.add(inputs, BorderLayout.NORTH);
        body.add(form, BorderLayout.CENTER);
        refreshBody();
    }

    private void submit(QuestionView question, String answer) {
        if (busy || session == null) {
            return;
        }
        try {
            service.submitAnswer(session, question.getId(), answer);
        } catch (IllegalArgumentException invalid) {
            status.setText("답안 형식을 확인하고 다시 제출해 주세요.");
            return;
        }
        QuestionView next = service.getCurrentQuestion(session);
        if (next != null) {
            status.setText(" ");
            showQuestion(next);
            return;
        }
        var result = service.getResult(session);
        body.removeAll();
        JLabel summary = Ui.label(summary(result.getCorrectCount(), result.getTotalQuestions(),
                result.getAnsweredQuestions()), 24, true);
        summary.setName("knowledge-result");
        body.add(summary, BorderLayout.NORTH);
        refreshBody();
        saveResult();
    }

    private void saveResult() {
        PracticeSession completed = session;
        retry.setVisible(false);
        runTask("결과를 저장하는 중이에요.", "저장하지 못했어요. 저장을 다시 시도해 주세요.", () -> {
            service.saveResult(completed);
            return null;
        }, saved -> {
            session = null;
            status.setText("퀴즈 결과를 저장했어요.");
        });
    }

    private void loadHistory() {
        runTask("지난 결과를 불러오는 중이에요.", "지난 결과를 불러오지 못했어요.",
                () -> service.getSavedTests(userId), this::showHistory);
    }

    private void showHistory(List<KnowledgeResult> results) {
        body.removeAll();
        body.add(Ui.label("지난 지식퀴즈 결과", 24, true), BorderLayout.NORTH);
        String[] lines = results.stream().map(result -> HISTORY_DATE.format(result.getEndedAt()) + "  ·  "
                + summary(result.getCorrectCount(), result.getAssignedCount(), result.getAnsweredCount()))
                .toArray(String[]::new);
        JList<String> list = new JList<>(lines);
        list.setName("knowledge-results");
        list.getAccessibleContext().setAccessibleName("지난 지식퀴즈 결과");
        body.add(new JScrollPane(list), BorderLayout.CENTER);
        status.setText(results.isEmpty() ? "아직 저장된 결과가 없어요." : " ");
        refreshBody();
    }

    private static String summary(int correct, int total, int answered) {
        return "정답 " + correct + " / " + total + "개 · 오답 " + (answered - correct)
                + "개 · 미응답 " + (total - answered) + "개";
    }

    private <T> void runTask(String loading, String failure, Callable<T> work, Consumer<T> onSuccess) {
        busy = true;
        updateButtons();
        status.setText(loading);
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.call();
            }

            @Override
            protected void done() {
                try {
                    onSuccess.accept(get());
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    showFailure(failure);
                } catch (ExecutionException failed) {
                    showFailure(failure);
                } finally {
                    busy = false;
                    updateButtons();
                }
            }
        }.execute();
    }

    private void showFailure(String failure) {
        status.setText(failure);
        retry.setVisible(session != null && session.getStatus() == SessionStatus.COMPLETED);
    }

    private void updateButtons() {
        back.setEnabled(!busy);
        start.setEnabled(!busy && session == null);
        history.setEnabled(!busy && session == null);
        retry.setEnabled(!busy);
    }

    private void refreshBody() {
        body.revalidate();
        body.repaint();
    }
}
