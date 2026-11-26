package brainclassroom.frontend;

import brainclassroom.model.SessionStatus.Storage.AnswerOutcome;
import brainclassroom.model.SessionStatus.Storage.FileRepository;
import brainclassroom.model.SessionStatus.Storage.TextFileRepository;
import brainclassroom.model.User;
import brainclassroom.model.StudentCard;
import brainclassroom.model.StarterAssessmentRecord;
import brainclassroom.onboarding.AssessmentResult;
import brainclassroom.onboarding.StarterAssessmentStore;
import brainclassroom.onboarding.StarterAssessmentService;
import brainclassroom.onboarding.StudentProfile;
import brainclassroom.service.PracticeService;
import brainclassroom.service.RotatingShapeGame;
import brainclassroom.service.UserService;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JList;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public final class UserIntegrationCheck {
    private UserIntegrationCheck() {
    }

    public static void main(String[] args) throws Exception {
        var saved = new LinkedHashMap<String, User>();
        var cards = new LinkedHashMap<String, StudentCard>();
        var writes = new ArrayList<String>();
        var assessmentWrites = new ArrayList<String>();
        var assessmentRecords = new LinkedHashMap<String, StarterAssessmentRecord>();
        var loadFailures = new java.util.concurrent.atomic.AtomicInteger();
        var repository = (FileRepository) Proxy.newProxyInstance(FileRepository.class.getClassLoader(),
                new Class<?>[] {FileRepository.class}, (proxy, method, arguments) -> {
                    check(!SwingUtilities.isEventDispatchThread(), "repository calls run off the EDT");
                    return switch (method.getName()) {
                        case "loadUsers" -> List.copyOf(saved.values());
                        case "loadStudentCards" -> List.copyOf(cards.values());
                        case "loadStarterAssessments" -> {
                            if (loadFailures.getAndUpdate(value -> Math.max(0, value - 1)) > 0) {
                                throw new IOException("Simulated load failure");
                            }
                            yield assessmentRecords.values().stream().filter(record -> record.userId().equals(arguments[0])).toList();
                        }
                        case "saveStarterAssessment" -> {
                            StarterAssessmentRecord record = (StarterAssessmentRecord) arguments[0];
                            assessmentRecords.put(record.id(), record);
                            assessmentWrites.add(record.id());
                            if (assessmentWrites.size() == 1) throw new IOException("Simulated failure after writing result");
                            yield null;
                        }
                        case "saveStudentCard" -> {
                            StudentCard card = (StudentCard) arguments[0];
                            User user = card.user();
                            saved.putIfAbsent(user.getUserId(), user);
                            cards.put(user.getUserId(), card);
                            writes.add(user.getUserId());
                            if (writes.size() == 1) {
                                throw new IOException("Simulated failure after writing");
                            }
                            yield null;
                        }
                        default -> throw new UnsupportedOperationException(method.getName());
                    };
                });

        JComponent firstApp = onEdt(() -> FrontendApp.createContent(repository));
        waitFor(() -> named(firstApp, "student-slot-5", JButton.class).isEnabled());
        onEdt(() -> {
            render(firstApp, "student-selection-empty.png", 1220, 940);
            for (int i = 0; i < 8; i++) {
                JButton slot = named(firstApp, "student-slot-" + i, JButton.class);
                check(redPixels(paint(slot)) == 0, "idle slots have no red corners");
            }
            JLabel label = named(firstApp, "empty-slot-label-5", JLabel.class);
            check(label.getForeground().getAlpha() < 255, "empty slot text is translucent");
            clickChild(label, named(firstApp, "student-slot-5", JButton.class));
            check(find(firstApp, "student-registration") != null, "empty label opens registration");
            named(firstApp, "registration-cancel", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> named(firstApp, "student-slot-5", JButton.class).isEnabled());
        check(saved.isEmpty() && cards.isEmpty(), "cancelled registration leaves the slot empty");
        onEdt(() -> {
            named(firstApp, "student-slot-5", JButton.class).doClick(0);
            render(firstApp, "student-nickname-roles.png", 1120, 900);
            named(firstApp, "register-nickname-role-0", JButton.class).doClick(0);
            render(firstApp, "student-nickname-prefixes.png", 1120, 900);
            named(firstApp, "register-nickname-prefix-0", JButton.class).doClick(0);
            check(named(firstApp, "register-birthday", BirthDatePicker.class).date()
                    .equals(java.time.LocalDate.of(2018, 1, 1)), "new registration starts at 2018-01-01");
            render(firstApp, "student-registration-birthday.png", 1120, 900);
            render(firstApp, "student-registration-birthday-wide.png", 1440, 900);
            named(firstApp, "register-next", JButton.class).doClick(0);
            check(named(firstApp, "user-register", JButton.class).isVisible(),
                    "birthday alone is enough to continue to customization");
            named(firstApp, "register-back", JButton.class).doClick(0);
            check(find(firstApp, "register-name") == null && find(firstApp, "register-grade") == null
                    && find(firstApp, "register-gender") == null, "birthday page has no name, grade or gender fields");
            fillRegistration(firstApp);
            named(firstApp, "register-back", JButton.class).doClick(0);
            check(named(firstApp, "register-birthday", BirthDatePicker.class).date()
                    .equals(java.time.LocalDate.now().minusYears(11)), "back navigation preserves the chosen birthday");
            named(firstApp, "register-next", JButton.class).doClick(0);
            render(firstApp, "student-registration-avatar.png", 1120, 900);
            check(named(firstApp, "mascot-glasses-round", javax.swing.JToggleButton.class).getHeight() >= 90,
                    "avatar cards remain large at the minimum window size");
            return null;
        });
        JButton register = named(firstApp, "user-register", JButton.class);
        JLabel status = named(firstApp, "registration-status", JLabel.class);
        onEdt(() -> {
            register.doClick(0);
            check(!register.isEnabled(), "registration is disabled while a save is pending");
            register.doClick(0);
            return null;
        });

        waitFor(() -> register.isEnabled() && status.getText().contains("저장하지 못했어요"));
        onEdt(() -> {
            check(!named(firstApp, "register-back", JButton.class).isEnabled(), "retry keeps the original registration");
            register.doClick(0);
            return null;
        });

        waitFor(() -> find(firstApp, "page-intro") != null);
        StudentProfile firstProfile = onEdt(() -> selectedProfile(firstApp));
        check(firstProfile.name().equals("상상력이 넘치는 마법사"), "chosen prefix and role become the saved user name");
        check(writes.size() == 2 && writes.get(0).equals(writes.get(1)), "retry uses the same ID");
        check(saved.size() == 1 && saved.containsKey(firstProfile.id()), "one registered user with the profile ID");
        java.util.UUID.fromString(firstProfile.id());
        AssessmentResult firstResult = onEdt(() -> finishStarter(firstApp));
        waitFor(() -> named(firstApp, "starter-save-retry", JButton.class).isEnabled()
                && named(firstApp, "starter-save-retry", JButton.class).isVisible());
        onEdt(() -> {
            check(!named(firstApp, "result-home", JButton.class).isEnabled(), "save failure is not hidden by entering home");
            named(firstApp, "starter-save-retry", JButton.class).doClick(0);
            named(firstApp, "starter-save-retry", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> named(firstApp, "result-home", JButton.class).isEnabled());
        check(assessmentWrites.size() == 2 && assessmentWrites.get(0).equals(assessmentWrites.get(1)),
                "result retry reuses the completion ID and blocks double clicks");
        check(assessmentRecords.size() == 1, "result retry creates one completion record");
        check(new StarterAssessmentStore(repository).latest(firstProfile.id()).orElseThrow().equals(firstResult),
                "all result values survive the service boundary");

        var service = new UserService(repository);
        check(service.findUser(firstProfile.id()).orElseThrow().getGrade()
                == (java.time.LocalDate.now().getMonthValue() < 3 ? 4 : 5), "grade derived from birthday for legacy storage");
        check(service.findUser("missing").isEmpty(), "missing user");
        try {
            service.getUsers().clear();
            throw new AssertionError("user list must be immutable");
        } catch (UnsupportedOperationException expected) {
            // The service exposes a read-only snapshot.
        }

        JComponent secondApp = onEdt(() -> FrontendApp.createContent(repository));
        waitFor(() -> find(secondApp, "student-name-5") != null);
        onEdt(() -> {
            check(named(secondApp, "student-name-5", JLabel.class).getAccessibleContext().getAccessibleName().equals(firstProfile.name()),
                    "the name returns to the clicked sixth slot");
            check(find(secondApp, "empty-slot-label-0") != null, "earlier empty slots stay empty");
            AvatarBadge badge = named(secondApp, "student-avatar-5", AvatarBadge.class);
            check(badge.getAccessibleContext().getAccessibleName().contains("베레모"), "saved avatar is shown");
            render(secondApp, "student-selection-saved.png", 1220, 940);
            render(secondApp, "student-selection-minimum.png", 1120, 900);
            check(named(secondApp, "student-slot-5", JButton.class).getHeight() >= 190
                    && badge.getHeight() >= 100, "saved avatars stay readable at the minimum window size");
            clickChild(badge, named(secondApp, "student-slot-5", JButton.class));
            return null;
        });
        waitFor(() -> find(secondApp, "page-home") != null);
        StudentProfile selectedProfile = onEdt(() -> selectedProfile(secondApp));
        check(firstProfile.equals(selectedProfile), "existing user's full profile is preserved");
        check(selectedProfile.age() == 11 && selectedProfile.gender().equals("선택 안 함")
                && selectedProfile.avatar().equals("mascot-v2|yellow|parted|beret|round"), "chosen profile details are saved");
        check(selectedProfile.birthDate().equals(java.time.LocalDate.now().minusYears(11)), "exact birthday survives registration and reopening");
        check(writes.size() == 2, "selecting an existing user doesn't save a new registration");
        onEdt(() -> {
            check(find(secondApp, "profile-name") == null && find(secondApp, "register-name") == null,
                    "registered students have no registration/profile screens");
            check(savedHomeResult(secondApp).orElseThrow().equals(firstResult), "reopened home uses saved results");
            named(secondApp, "home-users", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> named(secondApp, "student-slot-5", JButton.class).isEnabled());
        check(find(secondApp, "student-name-5") != null, "returning to selection refreshes saved cards");
        loadFailures.set(1);
        onEdt(() -> { named(secondApp, "student-slot-5", JButton.class).doClick(0); return null; });
        waitFor(() -> named(secondApp, "starter-load-retry", JButton.class).isEnabled());
        onEdt(() -> {
            check(find(secondApp, "page-home") == null, "read errors do not pretend results are missing");
            named(secondApp, "starter-load-retry", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> find(secondApp, "page-home") != null);
        check(onEdt(() -> savedHomeResult(secondApp)).orElseThrow().equals(firstResult), "retry restores saved results");
        verifyPresentationStorage(secondApp, repository, firstProfile, saved.get(firstProfile.id()),
                firstResult, assessmentWrites, assessmentRecords);
        checkDefaultApp();
        AreaGameIntegrationCheck.verify();
        ScoreStorageCheck.verify();
        BirthDateStorageCheck.verify();
        System.out.println("UserIntegrationCheck OK: slots, hover, cancellation, retry, disk persistence and existing profile selection");
    }

    /** 발표 평가를 모두 건너뛰어도 기존 사용자 평가와 추천 기록을 보존한다. */
    private static void verifyPresentationStorage(JComponent app, FileRepository repository,
            StudentProfile profile, User user, AssessmentResult baseline,
            List<String> assessmentWrites, java.util.Map<String, StarterAssessmentRecord> records) throws Exception {
        int writesBefore = assessmentWrites.size();
        int recordsBefore = records.size();
        onEdt(() -> {
            named(app, "open-starter-test", JButton.class).doClick(0);
            named(app, "presentation-begin", JButton.class).doClick(0);
            OnboardingPanel panel = onboarding(app);
            check(panel.isPresentation(), "등록 사용자도 발표 세션 상태를 공유");
            for (int area = 1; area <= 6; area++) {
                named(app, "practice-skip", JButton.class).doClick(0);
                named(app, "practice-begin-evaluation", JButton.class).doClick(0);
                named(app, "presentation-skip-area", JButton.class).doClick(0);
                named(app, "area-continue", JButton.class).doClick(0);
            }
            check(panel.getName().equals("page-result") && panel.isPresentation(),
                    "6분야 연습·평가 전체 스킵 후 시연 결과 화면");
            check(named(app, "starter-storage-status", JLabel.class).getText().contains("저장하지 않아요")
                    && named(app, "result-home", JButton.class).isEnabled(),
                    "시연은 저장 작업 없이 결과 확인과 교실 이동 가능");
            return null;
        });
        check(records.size() == recordsBefore && assessmentWrites.size() == writesBefore,
                "발표 결과가 실제 평가 기록에 추가되지 않음");
        AssessmentResult original = new StarterAssessmentStore(repository).latest(profile.id()).orElseThrow();
        check(original.equals(baseline) && original.practiceTitles().equals(baseline.practiceTitles()),
                "기존 정상 평가와 추천 내용을 변경하지 않음");

        JComponent reopened = onEdt(() -> FrontendApp.createContent(repository));
        waitFor(() -> find(reopened, "student-name-5") != null);
        onEdt(() -> {
            named(reopened, "student-slot-5", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> find(reopened, "page-home") != null);
        check(onEdt(() -> savedHomeResult(reopened)).orElseThrow().equals(baseline),
                "발표 후 재실행해도 이전 정상 평가 그래프와 추천이 복원됨");
        check(records.size() == recordsBefore && assessmentWrites.size() == writesBefore,
                "재실행 뒤에도 발표 평가 기록이 없음");

        java.util.concurrent.atomic.AtomicLong time = new java.util.concurrent.atomic.AtomicLong();
        OnboardingPanel normal = onEdt(() -> new OnboardingPanel(
                () -> new StarterAssessmentService(time::get, new java.util.Random(20261123L)),
                null, user, null, profile, null, new StarterAssessmentStore(repository), false, null));
        onEdt(() -> {
            named(normal, "assessment-begin", JButton.class).doClick(0);
            check(!normal.isPresentation(), "일반 재평가는 발표 상태가 아님");
            for (int area = 1; area <= 6; area++) {
                time.addAndGet(31_000_000_000L);
                normal.refreshPhase();
                check(normal.getName().equals("page-area-summary"), "일반 평가 30초 시간 종료 " + area);
                named(normal, "area-continue", JButton.class).doClick(0);
            }
            check(normal.getName().equals("page-result"), "일반 평가 시간 종료 결과 화면");
            return null;
        });
        waitFor(() -> named(normal, "result-home", JButton.class).isEnabled()
                && named(normal, "starter-storage-status", JLabel.class).getText().contains("저장했어요"));
        check(assessmentWrites.size() == writesBefore + 1 && records.size() == recordsBefore + 1,
                "일반 평가 30초 종료 결과는 새 사용자 평가 기록으로 저장됨");
        check(new StarterAssessmentStore(repository).latest(profile.id()).orElseThrow().areas().stream()
                .allMatch(area -> area.attemptedCount() == 0),
                "일반 평가의 시간 만료 기록을 재조회할 수 있음");
    }

    private static void checkDefaultApp() throws Exception {
        Path directory = Files.createTempDirectory("brainclassroom-app-check-");
        try {
            checkDefaultApp(directory);
        } finally {
            List<Path> files;
            try (var entries = Files.list(directory)) {
                files = entries.toList();
            }
            for (Path file : files) {
                Files.deleteIfExists(file);
            }
            Files.delete(directory);
        }
    }

    private static void checkDefaultApp(Path directory) throws Exception {
        JComponent originalApp = onEdt(() -> FrontendApp.createDefaultContent(directory));
        waitFor(() -> named(originalApp, "student-slot-5", JButton.class).isEnabled());
        onEdt(() -> {
            named(originalApp, "student-slot-5", JButton.class).doClick(0);
            fillRegistration(originalApp);
            named(originalApp, "user-register", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> find(originalApp, "page-intro") != null);

        var repository = new TextFileRepository(directory);
        User selected = repository.loadUsers().getFirst();
        StudentCard card = repository.loadStudentCards().getFirst();
        check(card.slot() == 5 && card.avatar().equals("mascot-v2|yellow|parted|beret|round"), "slot and avatar survive a new repository instance");
        JComponent unfinished = reopenClassroom(directory, selected);
        check(onEdt(() -> savedHomeResult(unfinished)).isEmpty(), "registered students enter home before completing a test");
        check(repository.loadStarterAssessments(selected.getUserId()).isEmpty(), "incomplete tests are not saved as completed");
        AssessmentResult completed = onEdt(() -> finishStarter(originalApp));
        waitFor(() -> named(originalApp, "result-home", JButton.class).isEnabled());
        check(new StarterAssessmentStore(new TextFileRepository(directory)).latest(selected.getUserId())
                .orElseThrow().equals(completed), "completed result survives a fresh disk repository");
        List<String> feedbackMessages = new ArrayList<>();
        JComponent app = reopenClassroom(directory, selected);
        check(onEdt(() -> savedHomeResult(app)).orElseThrow().equals(completed), "fresh app restores the same six-area graph");
        onEdt(() -> {
            check(find(app, "mode-measurement") == null && find(app, "mode-training") == null, "home has no mode toggle buttons");
            named(app, "area-math", JButton.class).doClick(0);
            check(named(app, "library-play", JButton.class).isEnabled(), "starter test game is playable from home");
            named(app, "library-back", JButton.class).doClick(0);
            named(app, "area-spatial", JButton.class).doClick(0);
            named(app, "library-rotation", javax.swing.AbstractButton.class).doClick(0);
            check(named(app, "library-play", JButton.class).isEnabled(), "spatial measurement is available in the default app");
            named(app, "library-play", JButton.class).doClick(0);
            check(find(app, "measurement-problem") != null, "measurement displays a real service problem view");
            JLabel feedback = named(app, "measurement-feedback", JLabel.class);
            check(find(app, "measurement-option-3") != null, "real rotation game has at least three choices");
            for (int question = 0; question < 15; question++) {
                named(app, "measurement-option-1", JButton.class).doClick(0);
                feedbackMessages.add(feedback.getText());
            }
            check(find(app, "measurement-result") != null, "measurement displays its result");
            return null;
        });
        waitFor(() -> named(app, "measurement-storage", JLabel.class).getText().contains("저장했어요"));
        var results = repository.loadMeasurementResults(selected.getUserId());
        check(results.size() == 1, "one result saved for the selected user");
        var result = results.getFirst();
        check(result.getEndReason().equals("QUESTION_LIMIT"), "normal completion saves the limit reason");
        check(result.getUserId().equals(selected.getUserId()), "measurement result retains the selected ID");
        var answers = repository.loadMeasurementAnswers(result.getSessionId());
        check(answers.size() == 15, "all answers recorded");
        var game = new RotatingShapeGame();
        int correctCount = 0;
        for (int i = 0; i < answers.size(); i++) {
            var answer = answers.get(i);
            String id = answer.getProblemId();
            check(id.matches("rot-v1-L[1-5]-[0-9a-f]{16}"), "real rotation game problem ID");
            long seed = Long.parseUnsignedLong(id.substring(id.lastIndexOf('-') + 1), 16);
            var problem = game.createProblem(answer.getDifficultyAtPresentation(), seed);
            boolean correct = problem.getCorrectOptionNumber() == 1;
            correctCount += correct ? 1 : 0;
            check(answer.getOutcome() == (correct ? AnswerOutcome.CORRECT : AnswerOutcome.INCORRECT),
                    "stored outcome matches the regenerated problem");
            check(feedbackMessages.get(i).contains(correct ? "정답이에요"
                    : problem.getCorrectOptionNumber() + "번"), "feedback matches the real judgment");
        }
        check(result.getCorrectCount() == correctCount && result.getIncorrectCount() == answers.size() - correctCount,
                "result counts match submissions");
        onEdt(() -> {
            named(app, "measurement-back", JButton.class).doClick();
            check(find(app, "page-home") != null, "return to the same classroom");
            named(app, "area-spatial", JButton.class).doClick(0);
            named(app, "library-rotation", javax.swing.AbstractButton.class).doClick(0);
            named(app, "library-play", JButton.class).doClick(0);
            named(app, "measurement-back", JButton.class).doClick();
            return null;
        });
        check(repository.loadMeasurementResults(selected.getUserId()).size() == 1, "cancelled attempt is not saved");
        System.out.println("Default spatial measurement OK: user reopened from disk, feedback, saved result and cancellation");
        checkKnowledgeQuiz(directory, selected);
        checkResultHistory(directory, selected);
        checkMascotAndScores(directory, selected);
        checkLegacyAndCapacity(directory, selected);
    }

    private static JComponent reopenClassroom(Path directory, User selected) throws Exception {
        JComponent app = onEdt(() -> FrontendApp.createDefaultContent(directory));
        waitFor(() -> find(app, "student-name-5") != null);
        onEdt(() -> {
            named(app, "student-slot-5", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> find(app, "page-home") != null);
        onEdt(() -> {
            check(selectedProfile(app).id().equals(selected.getUserId()), "selected user directly enters their classroom");
            check(find(app, "open-knowledge-quiz") == null, "classroom has no knowledge quiz button");
            return null;
        });
        return app;
    }

    private static void checkKnowledgeQuiz(Path directory, User selected) throws Exception {
        Path blocker = Files.createDirectory(directory.resolve("knowledge-results.txt"));
        var repository = new TextFileRepository(directory);
        var practice = new PracticeService(repository);
        KnowledgeQuizPanel app = onEdt(() -> new KnowledgeQuizPanel(practice, selected.getUserId(), () -> { }));
        onEdt(() -> {
            named(app, "knowledge-start", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> find(app, "knowledge-question") != null);
        onEdt(() -> {
            for (int i = 0; i < 5; i++) {
                String prompt = named(app, "knowledge-question", JLabel.class).getText();
                if (find(app, "knowledge-input") instanceof JTextField input) {
                    input.postActionEvent();
                    check(named(app, "knowledge-status", JLabel.class).getText().contains("답안 형식"),
                            "empty answers are rejected without advancing");
                    input.setText(prompt.contains("수도") ? "서울" : "1, 2, 3");
                    input.postActionEvent();
                } else {
                    String option = prompt.contains("별은") ? "2" : "1";
                    named(app, "knowledge-option-" + option, JButton.class).doClick(0);
                }
            }
            check(named(app, "knowledge-result", JLabel.class).getText().contains("정답 4 / 5개 · 오답 1개"),
                    "final grading reflects the submitted answers");
            return null;
        });
        waitFor(() -> named(app, "knowledge-save-retry", JButton.class).isVisible()
                && named(app, "knowledge-save-retry", JButton.class).isEnabled());
        Files.delete(blocker);
        onEdt(() -> {
            named(app, "knowledge-save-retry", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> named(app, "knowledge-status", JLabel.class).getText().contains("저장했어요"));

        var history = practice.getSavedTests(selected.getUserId());
        check(history.size() == 1 && history.getFirst().getCorrectCount() == 4, "same-user result persisted after retry");
        var result = history.getFirst();
        var answers = repository.loadKnowledgeAnswers(result.getSessionId());
        check(answers.size() == 5 && answers.stream().filter(answer -> answer.isCorrect()).count() == 4,
                "five answers and their grades are stored");
        repository.saveKnowledgeResult(result, answers);
        check(practice.getSavedTests(selected.getUserId()).size() == 1, "saving again does not duplicate the result");

        var reopenedPractice = new PracticeService(new TextFileRepository(directory));
        KnowledgeQuizPanel reopened = onEdt(() -> new KnowledgeQuizPanel(reopenedPractice, selected.getUserId(), () -> { }));
        onEdt(() -> {
            named(reopened, "knowledge-history", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> find(reopened, "knowledge-results") != null);
        onEdt(() -> {
            var model = named(reopened, "knowledge-results", JList.class).getModel();
            check(model.getSize() == 1 && model.getElementAt(0).toString().contains("정답 4 / 5개"),
                    "reopened app displays the same user's test history");
            return null;
        });
        User other = new User("other-user", "다른 사용자", 3);
        repository.saveUser(other);
        check(practice.getSavedTests(other.getUserId()).isEmpty(), "different users cannot see this result");

        Files.writeString(directory.resolve("knowledge-questions.txt"),
                "#brainclassroom\tknowledge-questions\t1\n"
                        + "custom-01\t상식\t1\t맞춤 문제\tSHORT_ANSWER\t~\t답\t해설\n");
        var custom = repository.loadQuestionBank(selected.getUserId());
        check(custom.size() == 1 && custom.getFirst().getId().equals("custom-01"), "local question bank takes priority");
        check(practice.startQuiz(selected.getUserId(), 5).getCurrentQuestion().getId().equals("custom-01"),
                "quizzes can start with a smaller local bank");
        System.out.println("Knowledge quiz panel OK: bundled questions, grading, retry, saved answers and history");
    }

    private static void fillRegistration(JComponent app) {
        named(app, "register-name-back", JButton.class).doClick(0);
        named(app, "register-nickname-role-2", JButton.class).doClick(0);
        named(app, "register-nickname-prefix-2", JButton.class).doClick(0);
        named(app, "register-birthday", BirthDatePicker.class).setDate(java.time.LocalDate.now().minusYears(11));
        named(app, "register-next", JButton.class).doClick(0);
        named(app, "mascot-tab-hair", javax.swing.JToggleButton.class).doClick(0);
        named(app, "mascot-hair-parted", javax.swing.JToggleButton.class).doClick(0);
        named(app, "mascot-tab-hat", javax.swing.JToggleButton.class).doClick(0);
        named(app, "mascot-hat-beret", javax.swing.JToggleButton.class).doClick(0);
        named(app, "mascot-tab-glasses", javax.swing.JToggleButton.class).doClick(0);
        named(app, "mascot-glasses-round", javax.swing.JToggleButton.class).doClick(0);
    }

    private static void checkMascotAndScores(Path directory, User selected) throws Exception {
        var repository = new TextFileRepository(directory);
        var costumeWrites = new java.util.concurrent.atomic.AtomicInteger();
        var scoreWrites = new ArrayList<String>();
        var proxy = (FileRepository) Proxy.newProxyInstance(FileRepository.class.getClassLoader(),
                new Class<?>[] {FileRepository.class}, (object, method, arguments) -> {
                    check(!SwingUtilities.isEventDispatchThread(), "mascot and score storage stays off the EDT");
                    try {
                        Object value = method.invoke(repository, arguments);
                        if (method.getName().equals("saveStudentCard") && costumeWrites.incrementAndGet() == 1) {
                            throw new IOException("Simulated outfit save failure after commit");
                        }
                        if (method.getName().equals("saveLocalTrainingRecord")) {
                            scoreWrites.add(((brainclassroom.model.LocalTrainingRecord) arguments[0]).id());
                            if (scoreWrites.size() == 1) throw new IOException("Simulated score save failure after commit");
                        }
                        return value;
                    } catch (java.lang.reflect.InvocationTargetException error) { throw error.getCause(); }
                });
        JComponent app = onEdt(() -> FrontendApp.createContent(proxy));
        waitFor(() -> find(app, "student-name-5") != null);
        onEdt(() -> { named(app, "student-slot-5", JButton.class).doClick(0); return null; });
        waitFor(() -> find(app, "page-home") != null);
        String original = repository.loadStudentCards().getFirst().avatar();
        onEdt(() -> {
            named(app, "customize-mascot", JButton.class).doClick(0);
            named(app, "mascot-clothes-black", javax.swing.JToggleButton.class).doClick(0);
            named(app, "mascot-cancel", JButton.class).doClick(0);
            return null;
        });
        check(repository.loadStudentCards().getFirst().avatar().equals(original), "cancelled customization does not change the outfit");
        String outfit = "mascot-v2|black|long-wavy|flower|sun-square";
        onEdt(() -> {
            named(app, "customize-mascot", JButton.class).doClick(0);
            named(app, "mascot-clothes-black", javax.swing.JToggleButton.class).doClick(0);
            named(app, "mascot-tab-hair", javax.swing.JToggleButton.class).doClick(0);
            named(app, "mascot-hair-long-wavy", javax.swing.JToggleButton.class).doClick(0);
            named(app, "mascot-tab-hat", javax.swing.JToggleButton.class).doClick(0);
            named(app, "mascot-hat-flower", javax.swing.JToggleButton.class).doClick(0);
            named(app, "mascot-tab-glasses", javax.swing.JToggleButton.class).doClick(0);
            named(app, "mascot-glasses-sun-square", javax.swing.JToggleButton.class).doClick(0);
            render(app, "student-mascot-editor.png", 1120, 900);
            named(app, "mascot-save", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> named(app, "mascot-save-status", JLabel.class).getText().contains("저장하지 못했어요"));
        onEdt(() -> {
            check(!named(app, "mascot-glasses-sun-square", javax.swing.JToggleButton.class).isEnabled(), "retry retains the chosen outfit");
            named(app, "mascot-save", JButton.class).doClick(0);
            named(app, "mascot-save", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> find(app, "page-home") != null);
        check(costumeWrites.get() == 2 && repository.loadStudentCards().getFirst().avatar().equals(outfit),
                "four customization categories persist together without duplicate users");
        JComponent restarted = reopenClassroom(directory, selected);
        check(onEdt(() -> selectedProfile(restarted)).avatar().equals(outfit), "saved outfit survives a fresh app and repository");
        onEdt(() -> {
            render(restarted, "student-home-mascot.png", 1220, 940);
            named(app, "area-math", JButton.class).doClick(0);
            named(app, "library-play", JButton.class).doClick(0);
            TrainingGameFlowPanel flow = named(app, "training-game-flow", TrainingGameFlowPanel.class);
            flow.advanceCountdown(); flow.advanceCountdown(); flow.advanceCountdown();
            JPanel play = named(app, "game-play", JPanel.class);
            JComponent game = (JComponent) play.getComponent(0);
            game.putClientProperty(brainclassroom.game.TrainingSummary.PROPERTY, new brainclassroom.game.TrainingSummary(4, "시간 종료", 70));
            game.putClientProperty(brainclassroom.game.TrainingSummary.PROPERTY, new brainclassroom.game.TrainingSummary(5, "시간 종료", 90));
            return null;
        });
        waitFor(() -> named(app, "training-save-retry", JButton.class).isVisible()
                && named(app, "training-save-retry", JButton.class).isEnabled());
        onEdt(() -> {
            check(!named(app, "training-result-home", JButton.class).isEnabled(), "score save failure remains visible");
            named(app, "training-save-retry", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> named(app, "training-result-home", JButton.class).isEnabled());
        check(scoreWrites.size() == 2 && scoreWrites.get(0).equals(scoreWrites.get(1)), "score retry reuses the same completion ID");
        var saved = repository.loadLocalTrainingRecords(selected.getUserId());
        check(saved.size() == 1 && saved.getFirst().score() == 70, "duplicate completion cannot replace the actual score");
        var classroom = new brainclassroom.service.ClassroomService(repository);
        classroom.saveTraining(classroom.prepareTraining(selected.getUserId(), "math", 30, 3, "시간 종료"));
        classroom.saveTraining(classroom.prepareTraining("other-user", "math", 999, 99, "시간 종료"));
        classroom.saveTraining(classroom.prepareTraining(selected.getUserId(), "spatial", null, 6, "시간 종료"));
        check(classroom.bestRecords(selected.getUserId()).get("training:math").score() == 70,
                "highest score is not replaced by a lower score or another student's score");
        onEdt(() -> {
            named(app, "training-result-home", JButton.class).doClick(0);
            named(app, "area-math", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> named(app, "game-best-training", JLabel.class).getText().contains("70점"));
        onEdt(() -> {
            render(app, "student-game-library.png", 1120, 900);
            named(app, "library-play", JButton.class).doClick(0);
            named(app, "game-back", JButton.class).doClick(0);
            named(app, "area-spatial", JButton.class).doClick(0);

            return null;
        });
        waitFor(() -> named(app, "game-best-training", JLabel.class).getText().contains("최고 정답 6개"));
        check(repository.loadLocalTrainingRecords(selected.getUserId()).size() == 3, "cancelled games do not add a completion");
        onEdt(() -> { named(app, "library-back", JButton.class).doClick(0); return null; });
        JComponent again = reopenClassroom(directory, selected);
        onEdt(() -> { named(again, "area-math", JButton.class).doClick(0); return null; });
        waitFor(() -> named(again, "game-best-training", JLabel.class).getText().contains("70점"));
        onEdt(() -> { named(again, "library-back", JButton.class).doClick(0); return null; });
        System.out.println("Mascot and records OK: clothes/hair/hat/glasses customization, cancellation, retry, restart, real completion and per-user best scores");
    }

    private static void checkLegacyAndCapacity(Path directory, User original) throws Exception {
        var repository = new TextFileRepository(directory);
        var service = new UserService(repository);
        var legacy = service.getStudentSlots().stream().filter(slot -> slot.user().getUserId().equals("other-user"))
                .findFirst().orElseThrow();
        check(legacy.index() == 0 && legacy.card() == null, "legacy users occupy an available slot");
        try {
            service.saveStudent(new StudentCard(service.prepareRegistration("충돌", 2), 0, 8, "선택 안 함", "곰"));
            throw new AssertionError("legacy user's slot must not be overwritten");
        } catch (IOException expected) {
            check(repository.loadUsers().size() == 2, "rejected registration does not leave an orphan user");
        }
        JComponent app = onEdt(() -> FrontendApp.createDefaultContent(directory));
        waitFor(() -> find(app, "student-name-0") != null);
        onEdt(() -> {
            named(app, "student-slot-0", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> find(app, "page-home") != null);
        check(onEdt(() -> selectedProfile(app)).id().equals("other-user"), "legacy registration retains its ID");
        check(find(app, "register-name") == null && find(app, "profile-name") == null,
                "legacy users are never forced to register again");
        check(repository.loadUsers().size() == 2, "legacy classroom entry does not add another user");
        for (int index : new int[] {1, 2, 3, 4, 6, 7}) {
            service.saveStudent(new StudentCard(service.prepareRegistration("같은 이름", 2), index, 8,
                    "선택 안 함", StudentCard.AVATARS.get(index % 4)));
        }
        JComponent full = onEdt(() -> FrontendApp.createDefaultContent(directory));
        waitFor(() -> named(full, "users-next", JButton.class).isEnabled());
        onEdt(() -> {
            render(full, "student-selection-full.png", 1220, 940);
            named(full, "users-next", JButton.class).doClick(0);
            check(find(full, "empty-slot-label-10") != null, "a full grid offers more registration slots");
            named(full, "student-slot-10", JButton.class).doClick(0);
            fillRegistration(full);
            named(full, "user-register", JButton.class).doClick(0);
            return null;
        });
        waitFor(() -> find(full, "page-intro") != null);
        JComponent restarted = onEdt(() -> FrontendApp.createDefaultContent(directory));
        waitFor(() -> named(restarted, "users-next", JButton.class).isEnabled());
        onEdt(() -> {
            named(restarted, "users-next", JButton.class).doClick(0);
            check(named(restarted, "student-name-10", JLabel.class).getAccessibleContext().getAccessibleName().equals("상상력이 넘치는 마법사"),
                    "second-page position survives restart");
            check(find(restarted, "empty-slot-label-8") != null, "second-page gaps remain empty");
            return null;
        });
        check(new UserService(directory).getStudentSlots().stream().anyMatch(slot ->
                slot.index() == 5 && slot.user().getUserId().equals(original.getUserId())),
                "other registrations never move the original slot");
        StudentCard saved = repository.loadStudentCards().getFirst();
        try {
            repository.saveStudentCard(new StudentCard(service.prepareRegistration("충돌", 2), 5, 8, "여자", "곰"));
            throw new AssertionError("storage must reject an occupied slot");
        } catch (IOException expected) { /* No user/card files are changed. */ }
        repository.saveStudentCard(saved);
        check(repository.loadUsers().size() == 9 && repository.loadStudentCards().size() == 8,
                "same-name users and idempotent saves retain distinct registrations");

        // 저장 중 앱이 종료되어 사용자 파일만 반영된 경우, 다음 실행에서 두 파일을 복구한다.
        String userData = Files.readString(directory.resolve("users.txt"));
        String cardData = Files.readString(directory.resolve("student-cards.txt"));
        String journal = "#brainclassroom\ttransaction\t1\n";
        for (var entry : java.util.Map.of("users.txt", userData, "student-cards.txt", cardData).entrySet()) {
            journal += entry.getKey() + "\t" + java.util.Base64.getEncoder().encodeToString(
                    entry.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8)) + "\n";
        }
        Files.writeString(directory.resolve(".pending-write.txn"), journal);
        Files.delete(directory.resolve("student-cards.txt"));
        check(new TextFileRepository(directory).loadStudentCards().size() == 8, "interrupted registration recovers");
        check(!Files.exists(directory.resolve(".pending-write.txn")), "successful recovery clears the journal");
    }

    private static void checkResultHistory(Path directory, User selected) throws Exception {
        var repository = new TextFileRepository(directory);
        var store = new StarterAssessmentStore(repository);
        var areas = new ArrayList<AssessmentResult.AreaResult>();
        for (int i = 0; i < 6; i++) {
            areas.add(new AssessmentResult.AreaResult(StarterAssessmentRecord.AREA_IDS.get(i),
                    LearningArea.catalog().get(i).title(), i == 5 ? 0 : i + 1, i == 5 ? 0 : i + 3,
                    i == 5 ? 0 : (i + 1) * 1234L, 1 + i % 3, i == 5 ? 0 : 18 + i * 12));
        }
        AssessmentResult expected = new AssessmentResult(areas);
        StarterAssessmentRecord newest = store.prepare(selected.getUserId(), expected);
        store.save(newest);
        store.save(newest);
        check(repository.loadStarterAssessments(selected.getUserId()).size() == 2, "repeated result save is idempotent");
        StarterAssessmentRecord old = repository.loadStarterAssessments(selected.getUserId()).getFirst();
        repository.saveStarterAssessment(new StarterAssessmentRecord("older-import", selected.getUserId(),
                newest.completedAt().minusSeconds(3600), old.areas()));
        store.save(store.prepare("other-user", new AssessmentResult(old.areas().stream().map(area ->
                new AssessmentResult.AreaResult(area.areaId(), area.title(), area.correctCount(), area.attemptedCount(),
                        area.totalCorrectResponseMillis(), area.reachedDifficulty(), area.score())).toList())));
        var reopenedStore = new StarterAssessmentStore(new TextFileRepository(directory));
        check(reopenedStore.latest(selected.getUserId()).orElseThrow().equals(expected),
                "latest record uses completion time, preserves all fields and isolates users");
        Path resultFile = directory.resolve("starter-assessments.txt");
        String before = Files.readString(resultFile);
        try {
            repository.saveStarterAssessment(new StarterAssessmentRecord(newest.id(), newest.userId(),
                    newest.completedAt(), old.areas()));
            throw new AssertionError("conflicting completion ID must not overwrite results");
        } catch (IOException expectedFailure) {
            check(Files.readString(resultFile).equals(before), "conflicting save leaves prior results intact");
        }
        try {
            Files.writeString(resultFile, before.substring(0, before.lastIndexOf('\n', before.length() - 2) + 1));
            reopenedStore.latest(selected.getUserId());
            throw new AssertionError("partial six-area records must fail visibly");
        } catch (IOException expectedFailure) {
            // A damaged file is not treated as a missing result or replaced with zeroes.
        } finally {
            Files.writeString(resultFile, before);
        }
        JComponent app = reopenClassroom(directory, selected);
        check(onEdt(() -> savedHomeResult(app)).orElseThrow().equals(expected), "home restores every persisted graph value");
        onEdt(() -> { render(app, "student-classroom-restored.png", 1120, 900); return null; });
        AssessmentResult retake = onEdt(() -> finishStarter(app));
        waitFor(() -> named(app, "result-home", JButton.class).isEnabled());
        onEdt(() -> {
            named(app, "result-home", JButton.class).doClick(0);
            check(savedHomeResult(app).orElseThrow().equals(retake), "optional retest replaces the displayed result");
            return null;
        });
        check(reopenedStore.latest(selected.getUserId()).orElseThrow().equals(retake), "optional retest persists as latest");
        check(repository.loadStarterAssessments(selected.getUserId()).size() == 4, "retesting preserves previous completed records");
        System.out.println("Starter result storage OK: auto-save, exact restart restore, latest history, user isolation and optional retest");
    }

    private static void clickChild(Component child, JButton button) {
        mouse(child, MouseEvent.MOUSE_ENTERED, false);
        BufferedImage hovered = paint(button);
        check(redPixels(hovered) > 0, "hovering child content displays slot corners");
        mouse(child, MouseEvent.MOUSE_PRESSED, true);
        check(redWidth(paint(button)) < redWidth(hovered), "press shrinks only the red border");
        mouse(child, MouseEvent.MOUSE_RELEASED, true);
        mouse(child, MouseEvent.MOUSE_EXITED, false);
        check(redPixels(paint(button)) == 0, "leaving a slot clears red corners");
    }

    private static void mouse(Component child, int id, boolean left) {
        child.dispatchEvent(new MouseEvent(child, id, System.currentTimeMillis(),
                id == MouseEvent.MOUSE_PRESSED ? MouseEvent.BUTTON1_DOWN_MASK : 0,
                id == MouseEvent.MOUSE_EXITED ? -1000 : child.getWidth() / 2,
                id == MouseEvent.MOUSE_EXITED ? -1000 : child.getHeight() / 2,
                left ? 1 : 0, false, left ? MouseEvent.BUTTON1 : MouseEvent.NOBUTTON));
    }

    private static int redPixels(BufferedImage image) {
        int count = 0;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            if (isRed(image.getRGB(x, y))) count++;
        }
        return count;
    }

    private static int redWidth(BufferedImage image) {
        int min = image.getWidth(), max = -1;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            if (isRed(image.getRGB(x, y))) { min = Math.min(min, x); max = Math.max(max, x); }
        }
        return max - min + 1;
    }

    private static boolean isRed(int pixel) {
        java.awt.Color color = new java.awt.Color(pixel, true);
        return color.getAlpha() > 100 && color.getRed() > 220 && color.getGreen() < 110 && color.getBlue() < 90;
    }

    private static BufferedImage paint(Component component) {
        var image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        component.paint(graphics);
        graphics.dispose();
        return image;
    }

    private static void layout(Component component) {
        if (component instanceof Container container) {
            container.doLayout();
            for (Component child : container.getComponents()) layout(child);
        }
    }

    private static void render(JComponent app, String file, int width, int height) throws IOException {
        app.setSize(width, height);
        layout(app);
        javax.imageio.ImageIO.write(paint(app), "png", Path.of("build", file).toFile());
    }

    private static StudentProfile selectedProfile(JComponent app) throws Exception {
        Field profile = OnboardingPanel.class.getDeclaredField("profile");
        profile.setAccessible(true);
        return (StudentProfile) profile.get(onboarding(app));
    }

    private static OnboardingPanel onboarding(JComponent app) {
        for (Component child : app.getComponents()) if (child instanceof OnboardingPanel panel) return panel;
        throw new AssertionError("missing classroom controller");
    }

    @SuppressWarnings("unchecked")
    private static java.util.Optional<AssessmentResult> savedHomeResult(JComponent app) throws Exception {
        HomePanel home = java.util.Arrays.stream(onboarding(app).getComponents()).filter(HomePanel.class::isInstance)
                .map(HomePanel.class::cast).findFirst().orElseThrow();
        Field result = HomePanel.class.getDeclaredField("assessmentResult");
        result.setAccessible(true);
        return (java.util.Optional<AssessmentResult>) result.get(home);
    }

    private static AssessmentResult finishStarter(JComponent app) throws Exception {
        OnboardingPanel panel = onboarding(app);
        if (panel.getName().equals("page-home")) named(app, "open-starter-test", JButton.class).doClick(0);
        named(app, "assessment-begin", JButton.class).doClick(0);
        Field assessmentField = OnboardingPanel.class.getDeclaredField("assessment");
        assessmentField.setAccessible(true);
        StarterAssessmentService assessment = (StarterAssessmentService) assessmentField.get(panel);
        named(app, "answer-0", javax.swing.AbstractButton.class).doClick(0);
        named(app, "answer-1", javax.swing.AbstractButton.class).doClick(0);
        Field feedbackEnds = StarterAssessmentService.class.getDeclaredField("feedbackEndsNanos");
        feedbackEnds.setAccessible(true);
        feedbackEnds.setLong(assessment, System.nanoTime());
        Field areaStarted = StarterAssessmentService.class.getDeclaredField("areaStartedNanos");
        areaStarted.setAccessible(true);
        for (int area = 0; area < 6; area++) {
            areaStarted.setLong(assessment, System.nanoTime() - 31_000_000_000L);
            panel.refreshPhase();
            named(app, "area-continue", JButton.class).doClick(0);
        }
        check(panel.getName().equals("page-result"), "completed test shows results and starts saving");
        return assessment.result();
    }

    private static void waitFor(Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (!onEdt(condition)) {
            check(System.nanoTime() < deadline, "timed out waiting for UI");
            Thread.sleep(25);
        }
    }

    private static <T> T onEdt(Callable<T> action) throws Exception {
        var task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static Component find(Component root, String name) {
        if (name.equals(root.getName())) {
            return root;
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                Component match = find(child, name);
                if (match != null) {
                    return match;
                }
            }
        }
        return null;
    }

    private static <T> T named(Component root, String name, Class<T> type) {
        Component component = find(root, name);
        check(component != null, "missing component " + name);
        return type.cast(component);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
