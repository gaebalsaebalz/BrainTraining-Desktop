package brainclassroom.frontend;

import brainclassroom.game.ClickFeedback;
import brainclassroom.model.User;
import brainclassroom.model.StarterAssessmentRecord;
import brainclassroom.onboarding.AssessmentResult;
import brainclassroom.onboarding.ProfileService;
import brainclassroom.onboarding.StarterAssessmentService;
import brainclassroom.onboarding.StarterAssessmentStore;
import brainclassroom.onboarding.StudentProfile;
import brainclassroom.service.MeasurementService;
import brainclassroom.service.ClassroomService;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.SwingWorker;

/** 첫 실행의 화면 이동과 입력 수집. 프로필 생성·출제·판정은 별도 서비스에 위임한다. */
@SuppressWarnings("serial")
public final class OnboardingPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final CardLayout pages = new CardLayout();
    private final ProfileService profiles = new ProfileService();
    private final User registeredUser;
    private final Supplier<StarterAssessmentService> assessmentFactory;
    private final GameLauncher gameLauncher;
    private final MeasurementService measurement;
    private final Runnable returnToUsers;
    private final StarterAssessmentStore history;
    private final ClassroomService classroom;
    private Optional<AssessmentResult> homeResult = Optional.empty();
    private StarterAssessmentRecord pendingResult;
    private boolean savingResult;
    private boolean homeAvailable;
    private JPanel resultPage;
    private JPanel loadingPage;
    private String selectedName = "";
    private final CardLayout profilePages = new CardLayout();
    private final JPanel profileBody = Ui.panel(profilePages);
    private NicknamePickerPanel nicknamePicker;
    private final BirthDatePicker birthdayInput = new BirthDatePicker("profile");
    private final JLabel profileError = Ui.label(" ", 14, false);
    private final JLabel assessmentTimer = Ui.label("30.0초", 25, true);
    private final JPanel questionHost = Ui.panel(new BorderLayout());
    private final JPanel areaSummaryHost = Ui.panel(new BorderLayout());
    private final JPanel gameHost = new JPanel(new BorderLayout());
    private final Timer phaseTimer;
    private String avatar = StudentProfile.AVATARS.getFirst();
    private StudentProfile profile;
    private StarterAssessmentService assessment;
    private LearningArea replayArea;
    private AreaGameResultPanel areaGameResult;
    private String visiblePage = "profile";
    private String visibleQuestionId;
    private StarterAssessmentService.Phase visiblePhase;
    private Runnable activeGameStop = () -> { };
    private int selectedChoice = -1;
    private int trainingLevelIndex;
    private int testLevelIndex;
    private final List<Integer> selectedOptions = new ArrayList<>();

    public OnboardingPanel() {
        this(StarterAssessmentService::new, null);
    }

    /** 발표는 임시 프로필로 시작하고 실제 학원생 저장소를 열지 않는다. */
    static OnboardingPanel presentationDemo() {
        return presentationDemo(System::nanoTime);
    }

    static OnboardingPanel presentationDemo(java.util.function.LongSupplier clock) {
        OnboardingPanel panel = new OnboardingPanel(() -> StarterAssessmentService.forPresentation(clock), null);
        panel.selectedName = "시연 학생";
        panel.profilePages.show(panel.profileBody, "details");
        panel.profile = panel.profiles.create(panel.selectedName, panel.birthdayInput.date(),
                "선택 안 함", panel.avatar);
        panel.showPage("intro");
        return panel;
    }

    /** 서비스 팩토리를 주입하여 시간 대기 없이 같은 화면 흐름을 검증한다. */
    public OnboardingPanel(Supplier<StarterAssessmentService> assessmentFactory) {
        this(assessmentFactory, GameLauncher.NONE);
    }

    /** 시작 테스트와 게임 실행 경계를 함께 주입하여 전체 흐름을 검증한다. */
    public OnboardingPanel(Supplier<StarterAssessmentService> assessmentFactory,
            GameLauncher gameLauncher) {
        this(assessmentFactory, gameLauncher, null);
    }

    OnboardingPanel(Supplier<StarterAssessmentService> assessmentFactory,
            GameLauncher gameLauncher, User registeredUser) {
        this(assessmentFactory, gameLauncher, registeredUser, null, null, null, null, false, null);
    }

    OnboardingPanel(Supplier<StarterAssessmentService> assessmentFactory,
            GameLauncher gameLauncher, User registeredUser, MeasurementService measurement,
            StudentProfile savedProfile, Runnable returnToUsers, StarterAssessmentStore history, boolean existingStudent,
            ClassroomService classroom) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("화면은 EDT에서 생성해야 합니다.");
        }
        this.assessmentFactory = java.util.Objects.requireNonNull(assessmentFactory);
        this.registeredUser = registeredUser;
        this.measurement = measurement;
        this.returnToUsers = returnToUsers;
        this.history = history;
        this.classroom = classroom;
        this.gameLauncher = gameLauncher == null
                ? new EmbeddedGameLauncher(this::showEmbeddedGame, () -> profile)
                : gameLauncher;
        setLayout(pages);
        setPreferredSize(new Dimension(1220, 940));
        setBackground(Ui.BACKGROUND);
        phaseTimer = new Timer(100, event -> refreshPhase());
        if (savedProfile == null) {
            add(profilePage(), "profile");
            add(avatarPage(), "avatar");
        }
        add(introPage(), "intro");
        add(questionHost, "assessment");
        add(areaSummaryHost, "area-summary");
        gameHost.setName("embedded-game-host");
        gameHost.setBackground(Ui.BACKGROUND);
        add(gameHost, "game");
        if (savedProfile != null) {
            profile = savedProfile;
            if (existingStudent) loadClassroom(); else showPage("intro");
        } else {
            showPage("profile");
        }
    }

    /** 사용자·결과 저장소 없이 실제 측정 문제 화면만 여는 미리보기 진입점. */
    static OnboardingPanel measurementPreview(String areaId, java.util.function.LongSupplier clock) {
        return measurementPreview(areaId, clock, PlayerMascotPanel.example());
    }

    static OnboardingPanel measurementPreview(String areaId, java.util.function.LongSupplier clock, StudentProfile player) {
        LearningArea area = LearningArea.catalog().stream().filter(value -> value.id().equals(areaId)).findFirst().orElseThrow();
        StarterAssessmentService service = StarterAssessmentService.forPreview(areaId, clock);
        var panel = new OnboardingPanel(() -> service, null, null, null, player, null, null, false, null);
        panel.assessment = service; panel.replayArea = area;
        panel.showPage("assessment"); panel.showQuestion();
        return panel;
    }

    /** 발표 상태는 시작 평가 서비스가 단독 관리하여 UI와 저장 정책에 동일하게 적용한다. */
    public boolean isPresentation() {
        return assessment != null && assessment.isPresentation();
    }

    void stopPreview() { phaseTimer.stop(); stopActiveGame(); }

    brainclassroom.game.DemoPlayback previewPlayback() {
        assessment.previewInputs(); // 일반 플레이 세션에서는 시연을 시작하지 못한다.
        return new brainclassroom.game.DemoPlayback(() -> assessment.current().id(),
                () -> assessment.current().solvedCount(), index -> {
                    var view = assessment.current();
                    if (view.phase() != StarterAssessmentService.Phase.ANSWER) return null;
                    var inputs = assessment.previewInputs();
                    if (view.areaId().equals("math") && view.questionNumber() == 1) {
                        // 첫 문제는 선택 → 취소 → 다른 묶음 선택 → 두 묶음 완성을 보여 준다.
                        inputs = List.of(inputs.get(0), inputs.get(0), inputs.get(1), inputs.get(0));
                    }
                    if (index >= inputs.size()) return null;
                    String prefix = switch (view.areaId()) {
                        case "memory" -> "memory-digit-";
                        case "attention" -> "attention-item-";
                        default -> "answer-";
                    };
                    var button = brainclassroom.game.DemoPlayback.buttonNamed(questionHost, prefix + inputs.get(index));
                    return button == null || !button.isEnabled() ? null
                            : brainclassroom.game.DemoPlayback.Target.button(button);
                }, this::stopPreview);
    }

    private void showEmbeddedGame(String areaId, String title, javax.swing.JComponent game,
            IntConsumer startAction, Runnable stopAction) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("게임 화면 전환은 EDT에서 실행해야 합니다.");
        }
        stopActiveGame();
        TrainingGameFlowPanel flow = new TrainingGameFlowPanel(areaId, title, game, trainingLevelIndex,
                java.util.Objects.requireNonNull(startAction),
                java.util.Objects.requireNonNull(stopAction),
                nextTrainingArea(areaId), this::returnToClassroom);
        flow.setRecordStore(classroom, profile.id());
        activeGameStop = flow::stopFlow;
        gameHost.removeAll();
        JPanel header = Ui.panel(new BorderLayout(18, 0));
        header.setOpaque(true); header.setBackground(brainclassroom.game.GameTheme.HEADER);
        header.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));
        javax.swing.JButton back = Ui.button("game-back", "← 나의 교실로", this::returnToClassroom);
        flow.addPropertyChangeListener("recordPending", event -> back.setEnabled(!Boolean.TRUE.equals(event.getNewValue())));
        header.add(back, BorderLayout.WEST);
        gameHost.add(header, BorderLayout.NORTH);
        gameHost.add(flow, BorderLayout.CENTER);
        gameHost.revalidate();
        gameHost.repaint();
        showPage("game");
    }


    private void stopActiveGame() {
        activeGameStop.run();
        activeGameStop = () -> { };
        gameHost.removeAll();
        gameHost.revalidate();
        gameHost.repaint();
    }

    private void returnToClassroom() {
        stopActiveGame();
        showPage("home");
    }

    private void showSpatialMeasurement() {
        stopActiveGame();
        SpatialMeasurementPanel panel = new SpatialMeasurementPanel(measurement, profile.id(),
                profile.name(), this::returnToClassroom);
        panel.setPlayer(profile);
        activeGameStop = panel::stop;
        gameHost.add(panel, BorderLayout.CENTER);
        showPage("game");
        panel.start();
    }

    private Runnable nextTrainingArea(String areaId) {
        List<LearningArea> areas = LearningArea.catalog();
        int index = areas.stream().map(LearningArea::id).toList().indexOf(areaId);
        if (index + 1 >= areas.size() || !gameLauncher.isAvailable(areas.get(index + 1).id())) {
            return null;
        }
        return () -> gameLauncher.launch(areas.get(index + 1).id());
    }

    private JPanel profilePage() {
        JPanel page = ChalkboardPanel.page("처음 만나서 반가워요!", "나를 소개하고, 나만의 두뇌 성장 교실을 시작해요.");
        JPanel form = Ui.panel(new BorderLayout(0, 22));
        if (registeredUser != null) {
            selectedName = registeredUser.getName();
        }
        birthdayInput.setConfirmation("profile-next", "확인 →", this::validateProfile);
        form.add(birthdayInput, BorderLayout.CENTER);
        if (registeredUser == null) {
            JPanel navigation = Ui.panel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
            navigation.add(Ui.button("profile-name-back", "← 이름 다시 고르기", this::chooseProfileName));
            form.add(navigation, BorderLayout.SOUTH);
        }
        profileError.setName("profile-error");
        profileError.setForeground(ChalkboardPanel.CHALK);
        JPanel footer = Ui.panel(new BorderLayout(0, 8));
        footer.add(profileError, BorderLayout.NORTH);
        String note = registeredUser == null
                ? "프로필과 테스트 결과는 이번 실행 동안만 유지돼요."
                : "생년월일, 아바타와 시작 평가 결과는 이번 실행 동안만 유지돼요.";
        footer.add(ChalkboardPanel.label(note, 14), BorderLayout.SOUTH);
        nicknamePicker = new NicknamePickerPanel("profile", chosen -> {
            selectedName = chosen;
            profileError.setText(" ");
            profilePages.show(profileBody, "details");
        });
        profileBody.add(nicknamePicker, "nickname");
        profileBody.add(form, "details");
        profilePages.show(profileBody, registeredUser == null ? "nickname" : "details");
        page.add(profileBody, BorderLayout.CENTER);
        page.add(footer, BorderLayout.SOUTH);
        return page;
    }

    private void chooseProfileName() {
        if (registeredUser != null) return;
        nicknamePicker.begin();
        profilePages.show(profileBody, "nickname");
    }

    private void validateProfile() {
        try {
            if (registeredUser == null) {
                profiles.validate(selectedName, birthdayInput.date(), "선택 안 함", avatar);
            } else {
                registeredProfile();
            }
            profileError.setText(" ");
            showPage("avatar");
        } catch (IllegalArgumentException error) {
            profileError.setText("호칭과 나를 표현하는 말을 고르고 생년월일을 확인해 주세요.");
        }
    }

    private JPanel avatarPage() {
        JPanel page = ChalkboardPanel.page("나만의 마스코트를 꾸며 봐요", "옷, 헤어, 모자, 안경을 고르면 함께할 친구가 완성돼요.");
        MascotCustomizerPanel customizer = new MascotCustomizerPanel(avatar);
        page.add(customizer, BorderLayout.CENTER);
        page.add(actions(Ui.button("avatar-back", "← 내 소개 수정", () -> showPage("profile")),
                Ui.button("avatar-next", "이 친구와 시작 →", () -> {
                    avatar = customizer.avatar();
                    profile = registeredUser == null
                            ? profiles.create(selectedName, birthdayInput.date(),
                                    "선택 안 함", avatar)
                            : registeredProfile();
                    showPage("intro");
                })), BorderLayout.SOUTH);
        return page;
    }

    private StudentProfile registeredProfile() {
        return new StudentProfile(registeredUser.getUserId(), registeredUser.getName(),
                birthdayInput.date(), "선택 안 함", avatar);
    }

    private JPanel introPage() {
        JPanel page = page("6가지 생각의 힘을 만나 볼까요?",
                "분야마다 30초 동안 1~3단계 문제를 풀어요.");
        JPanel list = Ui.panel(new GridLayout(3, 2, 18, 18));
        for (LearningArea area : LearningArea.catalog()) {
            JPanel item = new JPanel(new BorderLayout(10, 12));
            Ui.padding(item, 22);
            item.setBackground(Color.WHITE);
            item.add(Ui.label(area.symbol() + "  " + area.title(), 21, true), BorderLayout.NORTH);
            item.add(Ui.label(area.measurementGame(), 15, false), BorderLayout.CENTER);
            list.add(item);
        }
        page.add(list, BorderLayout.CENTER);
        JPanel bottom = Ui.panel(new BorderLayout());
        bottom.add(Ui.label("시작용 간이 테스트예요. 정식 측정 게임·표준화된 인지 검사가 아니에요.", 14, false), BorderLayout.NORTH);
        JPanel presentationOptions = Ui.panel(new BorderLayout(14, 0));
        presentationOptions.add(Ui.label("발표용 시작 난이도 (연습·본 평가)", 16, true), BorderLayout.WEST);
        JComboBox<String> presentationDifficulty = new ClickFeedback.ComboBox<>(
                new String[] {"쉬움 · 1단계", "보통 · 2단계", "어려움 · 3단계"});
        presentationDifficulty.setName("presentation-difficulty");
        presentationOptions.add(presentationDifficulty, BorderLayout.CENTER);
        bottom.add(presentationOptions, BorderLayout.CENTER);
        bottom.add(actions(Ui.button("intro-back", returnToUsers == null ? "← 아바타 다시 고르기" : "← 돌아가기", () -> {
                    if (homeAvailable) showPage("home");
                    else if (returnToUsers != null) returnToUsers.run();
                    else showPage("avatar");
                }),
                Ui.button("assessment-begin", "바로 테스트 시작 →", () -> {
                    pendingResult = null;
                    replayArea = null; areaGameResult = null;
                    assessment = assessmentFactory.get();
                    showPage("assessment");
                    showQuestion();
                }),
                Ui.button("presentation-begin", "발표용 · 연습부터 시작 →", () -> {
                    pendingResult = null;
                    replayArea = null; areaGameResult = null;
                    assessment = assessmentFactory.get();
                    assessment.enablePresentation(presentationDifficulty.getSelectedIndex() + 1);
                    showPage("assessment");
                    showQuestion();
                })), BorderLayout.SOUTH);
        page.add(bottom, BorderLayout.SOUTH);
        return page;
    }

    private void showQuestion() {
        assessment.enableAnswerFeedback();
        assessment.refresh();
        if (isPresentation() && assessment.isPracticeAnswered()) {
            showPracticeResult();
            return;
        }
        if (assessment.isAwaitingAreaConfirmation()) {
            showAreaSummary();
            return;
        }
        if (assessment.isComplete()) {
            phaseTimer.stop();
            showResults(assessment.result());
            return;
        }
        questionHost.removeAll();
        StarterAssessmentService.QuestionView view;
        try {
            view = assessment.current();
        } catch (IllegalStateException error) {
            if (assessment.isAwaitingAreaConfirmation()) {
                showAreaSummary();
                return;
            }
            if (assessment.isComplete()) {
                phaseTimer.stop();
                showResults(assessment.result());
                return;
            }
            throw error;
        }
        visibleQuestionId = view.id();
        visiblePhase = view.phase();
        selectedChoice = -1;
        selectedOptions.clear();
        AssessmentTheme theme = AssessmentTheme.forArea(view.areaId());
        AssessmentBackdropPanel page = new AssessmentBackdropPanel(theme);
        page.setLayout(new BorderLayout(0, 0));
        if (replayArea == null) page.add(assessmentHeader(view, theme), BorderLayout.NORTH);
        else {
            page.setName("area-game-" + replayArea.id());
            JPanel heading = Ui.panel(new BorderLayout());
            JPanel navigation = Ui.panel(new BorderLayout());
            navigation.setBorder(BorderFactory.createEmptyBorder(8, 20, 8, 20));
            navigation.add(Ui.button("area-game-back", "← 게임 목록으로", () -> leaveAreaGame(replayArea)), BorderLayout.WEST);
            JLabel gameTitle = Ui.label(replayArea.measurementGame(), 22, true); gameTitle.setHorizontalAlignment(JLabel.CENTER);
            navigation.add(gameTitle, BorderLayout.CENTER);
            heading.add(navigation, BorderLayout.NORTH); heading.add(assessmentHeader(view, theme), BorderLayout.CENTER);
            page.add(heading, BorderLayout.NORTH);
        }

        JPanel stage = Ui.panel(new BorderLayout(22, 0));
        stage.setBorder(BorderFactory.createEmptyBorder(20, 28, 14, 28));
        var resultFeedback = assessment.feedback();
        var reaction = resultFeedback == null ? null : new brainclassroom.game.AnswerReaction(
                resultFeedback.correct(), resultFeedback.promotedLevel());
        stage.add(playerSidebar(view.areaId(), reaction), BorderLayout.WEST);

        RoundedPanel task = new RoundedPanel(theme.surface(), 48, new BorderLayout(16, 20));
        task.setBorder(BorderFactory.createEmptyBorder(24, 28, 22, 28));
        if (view.areaId().equals("memory")) {
            MemoryKeypadPanel keypad = new MemoryKeypadPanel(
                    view.inputLength(), view.stimulus(), digits -> {
                if (view.phase() == StarterAssessmentService.Phase.ANSWER
                        && digits.size() == view.inputLength()) {
                    submitSequence(view.id(), digits);
                }
            });
            task.add(keypad, BorderLayout.CENTER);
        } else if (view.phase() == StarterAssessmentService.Phase.MEMORIZE) {
            task.add(new QuestionVisualPanel(view), BorderLayout.CENTER);
        } else if (view.areaId().equals("attention")) {
            ShapeSearchPanel search = new ShapeSearchPanel(view, index -> {
                if (!isCurrentAnswer(view.id())) return;
                selectedChoice = index;
                submitChoices(view);
            });
            task.add(search, BorderLayout.CENTER);
        } else {
            JPanel activity = Ui.panel(new BorderLayout(16, 18));
            activity.add(new QuestionVisualPanel(view), BorderLayout.CENTER);
            boolean fourChoices = view.choices().size() == 4;
            JPanel choices = Ui.panel(new GridLayout(fourChoices ? 2 : 1,
                    fourChoices ? 2 : 3, 16, fourChoices ? 12 : 0));
            ButtonGroup group = view.selectionsRequired() == 1 ? new ButtonGroup() : null;
            for (int option = 0; option < view.choices().size(); option++) {
                final int index = option;
                JToggleButton button = QuestionVisualPanel.choiceButton(view, option);
                button.setName("answer-" + option);
                button.addActionListener(event -> {
                    if (!isCurrentAnswer(view.id())) return;
                    if (view.selectionsRequired() == 2) {
                        updatePairSelection(button, index);
                    } else {
                        selectedChoice = index;
                    }
                    submitChoices(view);
                });
                if (group != null) {
                    group.add(button);
                }
                choices.add(button);
            }
            activity.add(choices, BorderLayout.SOUTH);
            task.add(activity, BorderLayout.CENTER);
        }
        stage.add(reaction == null ? task : new AnswerReactionPanel(task, reaction), BorderLayout.CENTER);
        stage.add(progressBadge(view, theme), BorderLayout.EAST);
        page.add(stage, BorderLayout.CENTER);

        JProgressBar progress = new JProgressBar(0, 6);
        progress.setValue(replayArea == null ? view.areaNumber() - 1 : 0);
        progress.setStringPainted(true);
        progress.setString(isPresentation() && assessment.isPracticing()
                ? "발표용 연습 1문제 · 평가 기록 제외 · " + view.difficulty() + "단계"
                : (replayArea == null ? view.areaNumber() + " / 6 분야 · " : replayArea.title() + " · ")
                        + view.difficulty() + "단계 · 이 분야 " + view.attemptedCount() + "문제 완료");
        progress.setForeground(theme.accent());
        progress.setBackground(new Color(255, 244, 224));
        progress.setBorder(BorderFactory.createEmptyBorder(0, 28, 14, 28));
        progress.setPreferredSize(new Dimension(1000, 34));
        JPanel footer = Ui.panel(new BorderLayout(12, 0));
        footer.add(progress, BorderLayout.CENTER);
        if (isPresentation() && assessment.isPracticing()) {
            footer.add(Ui.button("practice-skip", "연습 건너뛰기 →", () -> {
                if (!isCurrentQuestion(view.id())) return;
                assessment.skipPractice();
                showPracticeResult();
            }), BorderLayout.EAST);
        } else if (assessment.usesPresentationPractice() && replayArea == null) {
            footer.add(Ui.button("presentation-skip-area", "발표용 · 이 분야 건너뛰기 →", () -> {
                if (!isCurrentQuestion(view.id())) return;
                advanceAfterSubmission(assessment.skipPresentationArea(view.id()));
            }), BorderLayout.EAST);
        } else if (isPresentation() && replayArea == null) {
            StarterAssessmentService session = assessment;
            String label = view.areaNumber() == LearningArea.catalog().size()
                    ? "시연 · 최종 결과 보기 →" : "시연 · 다음 게임으로 →";
            footer.add(Ui.button("area-skip", label, () -> {
                if (assessment != session || !visiblePage.equals("assessment")
                        || visiblePhase == StarterAssessmentService.Phase.FEEDBACK
                        || !view.id().equals(visibleQuestionId)) return;
                session.skipArea(view.id());
                session.confirmArea();
                showQuestion();
            }), BorderLayout.EAST);
        }
        page.add(footer, BorderLayout.SOUTH);
        questionHost.add(page, BorderLayout.CENTER);
        questionHost.revalidate();
        questionHost.repaint();
        if (isPresentation() && assessment.isPracticing()) {
            assessmentTimer.setText("연습 중");
            assessmentTimer.getAccessibleContext().setAccessibleName("연습 문제는 시간 제한이 없어요.");
        } else {
            updateAssessmentTimer(view.remainingMillis());
        }
        if (isDisplayable()) {
            phaseTimer.start();
        }
    }

    private void updatePairSelection(JToggleButton button, int index) {
        if (button.isSelected()) {
            if (selectedOptions.size() == 2) {
                button.setSelected(false);
                return;
            }
            selectedOptions.add(index);
        } else {
            selectedOptions.remove(Integer.valueOf(index));
        }
    }

    private JPanel assessmentHeader(StarterAssessmentService.QuestionView view,
            AssessmentTheme theme) {
        JPanel header = new JPanel(new BorderLayout(20, 0));
        header.setBackground(new Color(251, 235, 214));
        header.setBorder(BorderFactory.createEmptyBorder(13, 28, 10, 28));
        header.setPreferredSize(new Dimension(1100, 100));

        assessmentTimer.setForeground(theme.accentDark());
        assessmentTimer.setPreferredSize(new Dimension(180, 60));
        assessmentTimer.setName("area-timer");
        header.add(assessmentTimer, BorderLayout.WEST);

        JPanel title = new JPanel();
        title.setOpaque(false);
        title.setLayout(new BoxLayout(title, BoxLayout.Y_AXIS));
        String promptText = view.areaId().equals("flexibility")
                ? "예시를 보고 알맞은 답을 골라요" : view.prompt();
        JLabel prompt = Ui.label(promptText, 24, true);
        prompt.setName("question-instruction");
        prompt.setAlignmentX(CENTER_ALIGNMENT);
        String questionProgress = view.difficulty() < 3
                ? ((view.questionNumber() - 1) % 2 + 1) + " / 2"
                : Math.max(1, view.questionNumber() - 4) + "번째 도전";
        JLabel pill = Ui.label(isPresentation() && assessment.isPracticing()
                ? view.areaTitle() + "  ·  연습 문제  ·  " + view.difficulty() + "단계"
                : view.areaTitle() + "  ·  " + view.difficulty()
                        + "단계  " + questionProgress, 13, true);
        pill.setOpaque(true);
        pill.setBackground(theme.accent());
        pill.setForeground(Color.WHITE);
        pill.setBorder(BorderFactory.createEmptyBorder(4, 28, 4, 28));
        pill.setAlignmentX(CENTER_ALIGNMENT);
        title.add(prompt);
        title.add(Box.createVerticalStrut(6));
        title.add(pill);
        header.add(title, BorderLayout.CENTER);

        String modeText = view.phase() == StarterAssessmentService.Phase.MEMORIZE
                ? "2초 기억" : view.areaId().equals("memory") ? "숫자 입력"
                        : view.areaId().equals("attention") ? "도형 찾기"
                                : view.areaId().equals("flexibility") ? "색·모양 질문"
                                        : view.selectionsRequired() == 2 ? "4개 중 2개" : "그림 선택";
        JLabel mode = Ui.label(modeText, 18, true);
        mode.setForeground(theme.accentDark());
        mode.setHorizontalAlignment(JLabel.RIGHT);
        mode.setPreferredSize(new Dimension(180, 60));
        header.add(mode, BorderLayout.EAST);
        return header;
    }

    private JPanel playerSidebar(String areaId, brainclassroom.game.AnswerReaction reaction) {
        JPanel player = Ui.panel(new BorderLayout(0, 10));
        player.setPreferredSize(new Dimension(155, 580));
        player.add(new brainclassroom.game.GameAreaBadge(areaId), BorderLayout.NORTH);
        PlayerMascotPanel mascot = new PlayerMascotPanel(profile, true);
        mascot.setReaction(reaction);
        player.add(mascot, BorderLayout.SOUTH);
        return player;
    }

    private JPanel progressBadge(StarterAssessmentService.QuestionView view,
            AssessmentTheme theme) {
        JPanel side = Ui.panel(new BorderLayout());
        side.setPreferredSize(new Dimension(150, 580));
        RoundedPanel badge = new RoundedPanel(theme.accentDark(), 60, new GridLayout(5, 1, 0, 2));
        badge.setBorder(BorderFactory.createEmptyBorder(16, 12, 16, 12));
        JLabel symbol = Ui.label(theme.symbol(), 28, true);
        symbol.setForeground(Color.WHITE);
        symbol.setHorizontalAlignment(JLabel.CENTER);
        JLabel label = Ui.label(isPresentation() && assessment.isPracticing()
                ? "연습 · 점수 제외" : "누적 점수", 13, true);
        label.setForeground(Color.WHITE);
        label.setHorizontalAlignment(JLabel.CENTER);
        JLabel count = Ui.label(view.solvedCount() + " 정답", 25, true);
        count.setForeground(Color.WHITE);
        count.setHorizontalAlignment(JLabel.CENTER);
        JLabel area = Ui.label((replayArea == null ? view.areaNumber() + " / 6 분야 · " : "이번 도전 · ")
                + view.attemptedCount() + " 제출", 12, false);
        area.setForeground(Color.WHITE);
        area.setHorizontalAlignment(JLabel.CENTER);
        badge.add(symbol);
        badge.add(label);
        JLabel score = Ui.label(isPresentation() && assessment.isPracticing()
                ? "기록 없음" : view.finalScore() + "점", 26, true);
        score.setName("assessment-score"); score.setForeground(Color.WHITE); score.setHorizontalAlignment(JLabel.CENTER);
        badge.add(score);
        badge.add(count);
        badge.add(area);
        side.add(badge, BorderLayout.NORTH);
        return side;
    }

    private boolean isCurrentQuestion(String questionId) {
        return visiblePage.equals("assessment")
                && visiblePhase != StarterAssessmentService.Phase.FEEDBACK
                && java.util.Objects.equals(visibleQuestionId, questionId);
    }

    private boolean isCurrentAnswer(String questionId) {
        return visiblePage.equals("assessment")
                && visiblePhase == StarterAssessmentService.Phase.ANSWER
                && java.util.Objects.equals(visibleQuestionId, questionId);
    }

    private void submitChoices(StarterAssessmentService.QuestionView view) {
        if (!isCurrentAnswer(view.id())) {
            return;
        }
        if (view.selectionsRequired() == 2 && selectedOptions.size() != 2) {
            return;
        }
        if (view.selectionsRequired() == 1 && selectedChoice < 0) {
            return;
        }
        StarterAssessmentService.SubmissionStatus status;
        if (view.selectionsRequired() == 2) {
            status = assessment.submitPair(view.id(), selectedOptions);
        } else {
            status = assessment.submit(view.id(), selectedChoice);
        }
        advanceAfterSubmission(status);
    }

    private void submitSequence(String questionId, List<Integer> digits) {
        if (!isCurrentAnswer(questionId)) {
            return;
        }
        advanceAfterSubmission(assessment.submitSequence(questionId, digits));
    }

    private void advanceAfterSubmission(StarterAssessmentService.SubmissionStatus status) {
        if (isPresentation() && assessment.isPracticeAnswered()) {
            showPracticeResult();
        } else if (assessment.isAwaitingAreaConfirmation()) {
            showAreaSummary();
        } else if (status == StarterAssessmentService.SubmissionStatus.COMPLETE
                || assessment.isComplete()) {
            phaseTimer.stop();
            showResults(assessment.result());
        } else {
            showQuestion();
        }
    }

    /** 디스플레이 주기의 갱신. 조회는 서비스의 제시 시각을 바꾸지 않는다. */
    public void refreshPhase() {
        if (!visiblePage.equals("assessment") || assessment == null) {
            return;
        }
        StarterAssessmentService.RefreshStatus status = assessment.refresh();
        if (assessment.isPracticeAnswered()) {
            showPracticeResult();
            return;
        }
        if (assessment.isAwaitingAreaConfirmation()) {
            showAreaSummary();
            return;
        }
        if (status == StarterAssessmentService.RefreshStatus.COMPLETE) {
            phaseTimer.stop();
            showResults(assessment.result());
            return;
        }
        StarterAssessmentService.QuestionView current;
        try {
            current = assessment.current();
        } catch (IllegalStateException error) {
            if (assessment.isAwaitingAreaConfirmation()) {
                showAreaSummary();
                return;
            }
            if (assessment.isComplete()) {
                phaseTimer.stop();
                showResults(assessment.result());
                return;
            }
            throw error;
        }
        if (isPresentation() && assessment.isPracticing()) {
            assessmentTimer.setText("연습 중");
        } else {
            updateAssessmentTimer(current.remainingMillis());
        }
        if (!current.id().equals(visibleQuestionId) || current.phase() != visiblePhase) {
            showQuestion();
        }
    }

    private void updateAssessmentTimer(long remainingMillis) {
        assessmentTimer.setText(String.format(java.util.Locale.ROOT,
                "%.1f초", remainingMillis / 1_000.0));
        assessmentTimer.getAccessibleContext().setAccessibleName(
                "현재 분야 남은 시간 " + Math.max(0, (remainingMillis + 999) / 1_000) + "초");
    }

    private void showPracticeResult() {
        phaseTimer.stop();
        String feedback = switch (assessment.practiceOutcome()) {
            case CORRECT -> "연습 정답!";
            case INCORRECT -> "연습에서 틀렸어도 괜찮아요.";
            case SKIPPED -> "연습 문제를 건너뛰었어요.";
        };
        JPanel page = page("연습 완료", "이 연습은 점수·제출 수·평가 시간에 포함되지 않아요.");
        JPanel content = Ui.panel(new GridLayout(0, 1, 0, 18));
        content.add(Ui.label(feedback, 27, true));
        content.add(Ui.label("아래 버튼을 누르는 순간 본 평가 30초가 시작돼요.", 18, false));
        page.add(center(content), BorderLayout.CENTER);
        page.add(actions(Ui.button("practice-begin-evaluation", "본 평가 30초 시작 →", () -> {
            assessment.beginTimedArea();
            showPage("assessment");
            showQuestion();
        })), BorderLayout.SOUTH);
        areaSummaryHost.removeAll();
        areaSummaryHost.add(page, BorderLayout.CENTER);
        showPage("area-summary");
    }

    private void showAreaSummary() {
        phaseTimer.stop();
        if (replayArea != null) { showAreaGameResult(); return; }
        StarterAssessmentService.AreaSummary summary = assessment.areaSummary();
        AssessmentResult.AreaResult result = summary.result();
        String reason = summary.reason() == StarterAssessmentService.AreaEndReason.TIME_EXPIRED
                ? "시간 종료" : isPresentation() ? "발표용 분야 건너뛰기" : "다음 분야로 넘어가기 선택";
        JPanel page = ChalkboardPanel.page(result.title() + " 결과", "결과를 확인하고 다음 활동을 시작해요.");
        JPanel summaryPanel = new RoundedPanel(ChalkboardPanel.CHALK, 40, new GridLayout(0, 1, 0, 14));
        Ui.padding(summaryPanel, 28);
        summaryPanel.add(Ui.label("정답 " + result.correctCount() + "개 · 제출 "
                + result.attemptedCount() + "개 · " + RadarChart.scoreText(result), 24, true));
        summaryPanel.add(Ui.label("종료 이유: " + reason, 18, false));
        if (!assessment.isComplete()) {
            int nextIndex = LearningArea.catalog().stream().map(LearningArea::id).toList()
                    .indexOf(result.areaId()) + 1;
            LearningArea next = LearningArea.catalog().get(nextIndex);
            summaryPanel.add(Ui.label("다음 분야: " + next.title(), 22, true));
            summaryPanel.add(Ui.paragraph(next.measurementDescription(), 560));
            summaryPanel.add(Ui.label(isPresentation()
                    ? "다음 분야의 연습 문제를 확인한 뒤 30초 평가를 시작해요."
                    : "아래 시작 버튼을 누르면 다음 분야의 30초가 시작돼요.", 17, false));
        }
        page.add(center(summaryPanel), BorderLayout.CENTER);
        page.add(actions(Ui.button("area-continue", assessment.isComplete()
                ? "전체 결과 보기 →" : "다음 분야 시작 →", () -> {
                    if (!assessment.isAwaitingAreaConfirmation()) {
                        return;
                    }
                    assessment.confirmArea();
                    showPage("assessment");
                    showQuestion();
                })), BorderLayout.SOUTH);
        areaSummaryHost.removeAll();
        areaSummaryHost.add(page, BorderLayout.CENTER);
        showPage("area-summary");
    }

    private void showResults(AssessmentResult result) {
        if (visiblePage.equals("result")) return;
        JPanel page = ChalkboardPanel.page(Ui.honorificName(profile.name()) + "의 첫 도전, 잘 마쳤어요!",
                "분야별 비율을 반영한 최종 점수를 비교해 보세요.");
        page.setName("assessment-result-board");
        JPanel body = Ui.panel(new BorderLayout(28, 20));
        RadarChart chart = new RadarChart(Optional.of(result));
        chart.setPreferredSize(new Dimension(520, 450));
        JPanel graphCard = new RoundedPanel(ChalkboardPanel.CHALK, 40, new BorderLayout());
        Ui.padding(graphCard, 10);
        graphCard.add(chart, BorderLayout.CENTER);
        body.add(graphCard, BorderLayout.CENTER);
        JPanel feedback = new RoundedPanel(ChalkboardPanel.CHALK, 40, new BorderLayout());
        feedback.setLayout(new BoxLayout(feedback, BoxLayout.Y_AXIS));
        Ui.padding(feedback, 28);
        feedback.add(new AvatarBadge(profile.avatar()));
        feedback.add(Ui.label("이번 풀이에서 보인 강점", 22, true));
        feedback.add(Box.createVerticalStrut(14));
        feedback.add(Ui.paragraph(result.strengthText(), 230));
        feedback.add(Box.createVerticalStrut(26));
        feedback.add(Ui.label("함께 연습해 볼 부분", 22, true));
        feedback.add(Box.createVerticalStrut(14));
        feedback.add(Ui.paragraph(result.practiceText(), 230));
        feedback.add(Box.createVerticalStrut(22));
        feedback.add(Ui.paragraph(areaResultSummary(result), 230));
        feedback.add(Box.createVerticalStrut(18));
        feedback.add(Ui.paragraph("난이도와 풀이시간으로 쌓은 누적 점수에 분야별 비율을 적용했어요. 그래프의 바깥은 이번 최종 최고점이에요.", 230));
        JScrollPane scroll = new JScrollPane(feedback);
        scroll.setPreferredSize(new Dimension(430, 500));
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        body.add(scroll, BorderLayout.EAST);
        page.add(body, BorderLayout.CENTER);
        JLabel storage = Ui.label(isPresentation()
                ? "발표 시연 결과예요. 실제 사용자 평가 기록에는 저장하지 않아요."
                : "이번 실행에서만 유지되는 결과예요.", 16, false);
        storage.setName("starter-storage-status");
        storage.setForeground(ChalkboardPanel.CHALK);
        JButton enterHome = Ui.button("result-home", "나의 교실로 들어가기 →", () -> showHome(Optional.of(result)));
        JButton retry = Ui.button("starter-save-retry", "결과 저장 다시 시도", () -> { });
        retry.setVisible(false);
        retry.addActionListener(event -> saveResult(storage, retry, enterHome));
        JPanel footer = Ui.panel(new BorderLayout());
        footer.add(storage, BorderLayout.NORTH);
        footer.add(actions(retry, enterHome), BorderLayout.SOUTH);
        page.add(footer, BorderLayout.SOUTH);
        if (resultPage != null) remove(resultPage);
        resultPage = page;
        add(page, "result");
        showPage("result");
        if (history != null && !isPresentation()) {
            pendingResult = history.prepare(profile.id(), result);
            saveResult(storage, retry, enterHome);
        } else {
            pendingResult = null;
        }
    }

    private void saveResult(JLabel status, JButton retry, JButton enterHome) {
        if (isPresentation() || history == null || pendingResult == null || savingResult) return;
        savingResult = true;
        status.setText("시작 테스트 결과를 저장하는 중…");
        retry.setEnabled(false);
        enterHome.setEnabled(false);
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                history.save(pendingResult);
                return null;
            }
            @Override protected void done() {
                savingResult = false;
                try {
                    get();
                    status.setText("시작 테스트 결과를 저장했어요. 다음 실행에서도 확인할 수 있어요.");
                    retry.setVisible(false);
                    enterHome.setEnabled(true);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    failed();
                } catch (ExecutionException error) {
                    failed();
                }
            }
            private void failed() {
                status.setText("결과를 저장하지 못했어요. 다시 시도해 주세요.");
                retry.setVisible(true);
                retry.setEnabled(true);
            }
        }.execute();
    }

    private void loadClassroom() {
        JPanel loading = page("나의 교실을 여는 중이에요", "저장한 시작 테스트 결과를 불러옵니다.");
        JLabel status = Ui.label("불러오는 중…", 18, false);
        status.setName("starter-load-status");
        loading.add(status, BorderLayout.CENTER);
        JButton retry = Ui.button("starter-load-retry", "다시 불러오기", this::loadClassroom);
        retry.setEnabled(false);
        loading.add(actions(Ui.button("starter-load-back", "← 학원생 선택으로", returnToUsers), retry), BorderLayout.SOUTH);
        if (loadingPage != null) remove(loadingPage);
        loadingPage = loading;
        add(loading, "loading");
        showPage("loading");
        new SwingWorker<Optional<AssessmentResult>, Void>() {
            @Override protected Optional<AssessmentResult> doInBackground() throws Exception {
                return history.latest(profile.id());
            }
            @Override protected void done() {
                try {
                    showHome(get());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    failed();
                } catch (ExecutionException error) {
                    failed();
                }
            }
            private void failed() {
                status.setText("저장된 결과를 불러오지 못했어요. 다시 시도해 주세요.");
                retry.setEnabled(true);
            }
        }.execute();
    }

    private void showHome(Optional<AssessmentResult> result) {
        homeResult = result;
        HomePanel home = new HomePanel(profile, result);
        home.setAreaHandler(area -> showAreaGames(area, false));
        home.setCustomizeHandler(this::showCustomizer);
        home.addStarterAssessment(() -> showPage("intro"));
        if (returnToUsers != null) home.addStudentSelection(returnToUsers);
        // 재검사 후에도 오래된 그래프·결과 컴포넌트를 남기지 않는다.
        for (java.awt.Component child : getComponents()) {
            if (child instanceof HomePanel) remove(child);
        }
        add(home, "home");
        homeAvailable = true;
        showPage("home");
    }

    private void startAreaGame(LearningArea area) {
        stopActiveGame();
        phaseTimer.stop();
        assessment = null;
        replayArea = area; areaGameResult = null;
        int initialDifficulty = testLevelIndex + 1;
        questionHost.removeAll(); areaSummaryHost.removeAll();
        GameCountdownPanel countdown = new GameCountdownPanel(area.id(), area.measurementGame(), () -> {
            // 카운트다운 중에는 문제를 생성하지 않아 제한시간과 기억 제시 시간이 줄지 않는다.
            assessment = assessmentFactory.get().singleArea(area.id(), initialDifficulty);
            gameHost.removeAll();
            showPage("assessment"); showQuestion();
        });
        activeGameStop = () -> { countdown.stopCountdown(); phaseTimer.stop(); };
        JPanel header = Ui.panel(new BorderLayout());
        Ui.padding(header, 16);
        header.add(Ui.button("area-game-back", "← 게임 목록으로", () -> leaveAreaGame(area)), BorderLayout.WEST);
        gameHost.add(header, BorderLayout.NORTH);
        gameHost.add(countdown, BorderLayout.CENTER);
        showPage("game");
        countdown.startCountdown();
    }

    private void leaveAreaGame(LearningArea area) {
        phaseTimer.stop(); assessment = null; replayArea = null; areaGameResult = null;
        questionHost.removeAll(); areaSummaryHost.removeAll();
        showAreaGames(area, true);
    }

    private void showAreaGameResult() {
        if (areaGameResult != null) return;
        LearningArea area = replayArea;
        areaGameResult = new AreaGameResultPanel(profile, area, assessment.areaSummary(), classroom,
                () -> startAreaGame(area), () -> leaveAreaGame(area));
        areaSummaryHost.removeAll(); areaSummaryHost.add(areaGameResult, BorderLayout.CENTER);
        showPage("area-summary");
    }

    private void showAreaGames(LearningArea area, boolean measurementFirst) {
        stopActiveGame();
        for (java.awt.Component child : getComponents()) if (child instanceof AreaGamesPanel) remove(child);
        AreaGamesPanel library = new AreaGamesPanel(area, measurementFirst, gameLauncher, () -> startAreaGame(area),
                measurement != null && area.id().equals("spatial") ? this::showSpatialMeasurement : null,
                classroom, profile, this::returnToClassroom);
        library.addTrainingDifficultySelector(trainingLevelIndex, level -> trainingLevelIndex = level);
        library.addTestDifficultySelector(testLevelIndex, level -> testLevelIndex = level);
        activeGameStop = library::stopPreview;
        add(library, "library"); showPage("library");
    }

    private void showCustomizer() {
        stopActiveGame();
        for (java.awt.Component child : getComponents()) if ("mascot-editor".equals(child.getName())) remove(child);
        JPanel editor = ChalkboardPanel.page("나만의 마스코트 꾸미기", "옷, 헤어, 모자, 안경을 골라 주세요.");
        editor.setName("mascot-editor");
        MascotCustomizerPanel customizer = new MascotCustomizerPanel(profile.avatar());
        editor.add(customizer, BorderLayout.CENTER);
        JLabel status = Ui.label(" ", 16, false); status.setName("mascot-save-status");
        status.setForeground(ChalkboardPanel.CHALK);
        JButton back = Ui.button("mascot-cancel", "← 나의 교실로", this::returnToClassroom);
        JButton save = Ui.button("mascot-save", "이 모습으로 저장", () -> { });
        String[] pending = new String[1];
        boolean[] busy = new boolean[1];
        save.addActionListener(event -> {
            if (busy[0]) return;
            if (pending[0] == null) pending[0] = customizer.avatar();
            busy[0] = true; save.setEnabled(false); back.setEnabled(false); customizer.setChoicesEnabled(false);
            status.setText("마스코트를 저장하는 중…");
            new SwingWorker<String, Void>() {
                @Override protected String doInBackground() throws Exception {
                    return classroom == null ? pending[0] : classroom.saveMascot(profile.id(), pending[0]);
                }
                @Override protected void done() {
                    busy[0] = false;
                    try {
                        avatar = get();
                        profile = new StudentProfile(profile.id(), profile.name(), profile.age(), profile.gender(), avatar, profile.birthDate());
                        showHome(homeResult);
                    } catch (InterruptedException error) { Thread.currentThread().interrupt(); failed(); }
                    catch (ExecutionException error) { failed(); }
                }
                private void failed() {
                    status.setText("꾸미기를 저장하지 못했어요. 같은 모습으로 다시 시도해 주세요.");
                    save.setText("저장 다시 시도"); save.setEnabled(true); back.setEnabled(true);
                }
            }.execute();
        });
        JPanel footer = Ui.panel(new BorderLayout()); footer.add(status, BorderLayout.NORTH);
        footer.add(actions(back, save), BorderLayout.SOUTH); editor.add(footer, BorderLayout.SOUTH);
        add(editor, "customizer"); showPage("customizer");
    }

    private static String areaResultSummary(AssessmentResult result) {
        return result.areas().stream()
                .map(area -> area.title() + " " + RadarChart.scoreText(area) + " · "
                        + area.correctCount() + "/" + area.attemptedCount() + " 정답 · 평균 "
                        + (area.correctCount() == 0 ? "기록 없음"
                                : String.format(java.util.Locale.ROOT, "%.1f초",
                                        area.averageCorrectResponseMillis() / 1_000.0)))
                .collect(java.util.stream.Collectors.joining("  |  "));
    }

    private void showPage(String name) {
        visiblePage = name;
        setName("page-" + name);
        pages.show(this, name);
        revalidate();
        repaint();
    }

    private static JPanel page(String title, String description) {
        JPanel page = new JPanel(new BorderLayout(24, 28));
        page.setBackground(Ui.BACKGROUND);
        Ui.padding(page, 38);
        JPanel heading = Ui.panel(new GridLayout(3, 1, 0, 12));
        heading.add(Ui.label("두뇌 성장 교실", 17, true));
        heading.add(Ui.label(title, 30, true));
        heading.add(Ui.label(description, 16, false));
        page.add(heading, BorderLayout.NORTH);
        return page;
    }

    private static JPanel center(JPanel content) {
        JPanel container = Ui.panel(new java.awt.GridBagLayout());
        container.add(content);
        return container;
    }

    private static JPanel actions(javax.swing.JButton... buttons) {
        JPanel actions = Ui.panel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 12, 18));
        for (javax.swing.JButton button : buttons) {
            actions.add(button);
        }
        return actions;
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (visiblePage.equals("assessment") && assessment != null && !assessment.isComplete()) {
            phaseTimer.start();
        }
    }

    @Override
    public void removeNotify() {
        phaseTimer.stop();
        stopActiveGame();
        super.removeNotify();
    }
}
