package brainclassroom.frontend;

import brainclassroom.game.BrainHammer;
import brainclassroom.game.LiarGame;
import brainclassroom.onboarding.AssessmentResult;
import brainclassroom.onboarding.StarterAssessmentService;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

public final class OnboardingCheck {
    private static int checks;

    private record LogicScale(List<String> leftItems, List<String> rightItems,
            boolean leftHeavier) {
    }

    private OnboardingCheck() {
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicLong time = new AtomicLong();
            AtomicReference<StarterAssessmentService> serviceReference = new AtomicReference<>();
            List<String> gameLaunches = new ArrayList<>();
            GameLauncher launcher = recordingLauncher(gameLaunches);
            OnboardingPanel app = new OnboardingPanel(() -> {
                StarterAssessmentService service = new StarterAssessmentService(
                        time::get, new Random(20261110L));
                serviceReference.set(service);
                return service;
            }, launcher);

            completeProfileAndIntro(app);
            button(app, "assessment-begin").doClick();
            StarterAssessmentService service = serviceReference.get();
            check(service != null && app.getName().equals("page-assessment"),
                    "30초 시작 테스트 화면 진입");
            render(app, "onboarding-test");

            int viewedQuestions = 0;
            for (int area = 1; area <= 6; area++) {
                for (int question = 1; question <= 6; question++) {
                    StarterAssessmentService.QuestionView view = service.current();
                    viewedQuestions++;
                    int expectedDifficulty = (question - 1) / 2 + 1;
                    check(view.areaNumber() == area && view.questionNumber() == question,
                            "분야 " + area + "의 문제 순서 " + question);
                    check(view.difficulty() == expectedDifficulty,
                            "같은 난이도 정답 두 개 뒤 승급 " + area + "-" + question);
                    check(app.getName().equals("page-assessment"), "36문항 완료 전 결과 진입 차단");
                    check(!hasNamed(app, "area-skip"),
                            "모든 단계에서 종료·건너뛰기 버튼 제거 " + area + "-" + question);
                    checkTimer(app, view, question);
                    check(((JLabel) named(app, "assessment-score")).getText().equals(view.finalScore() + "점"),
                            "진행 중 누적점수는 최종 환산 기준 " + area + "-" + question);
                    check(hasLabelContaining(app, view.difficulty() + "단계"),
                            "현재 난이도 단계 표시");

                    if (question == 1) {
                        render(app, "onboarding-" + view.areaId());
                    }
                    int beforeAnswer = service.responses().size();
                    AbstractButton oldChoice = active(app).stream().filter(AbstractButton.class::isInstance)
                            .map(AbstractButton.class::cast).filter(button -> button.getName() != null
                                    && (button.getName().startsWith("answer-")
                                    || button.getName().startsWith("attention-item-")))
                            .findFirst().orElse(null);
                    if (!view.areaId().equals("memory")) time.addAndGet(100_000_000L);
                    switch (view.areaId()) {
                        case "math" -> answerMath(app, view, service);
                        case "logic" -> answerLogic(app, view);
                        case "spatial" -> answerSpatial(app, view);
                        case "memory" -> answerMemory(app, service, view, time);
                        case "attention" -> answerAttention(app, view);
                        case "flexibility" -> answerFlexibility(app, view);
                        default -> throw new AssertionError("알 수 없는 분야: " + view.areaId());
                    }
                    check(!hasNamed(app, "answer-submit"), "답안 제출 버튼 제거");
                    check(service.current().phase() == StarterAssessmentService.Phase.FEEDBACK
                            && hasNamed(app, "answer-reaction"), "정답 뒤 O와 칭찬 표시");
                    check(!hasLabel(app, "분야마다 30초") && hasNamed(app, "game-player-cloud"),
                            "게임 안내 문구를 물음표 구름으로 대체");
                    check(named(app, "answer-reaction").getAccessibleContext().getAccessibleName()
                            .contains("레벨 업!") == (question == 2 || question == 4), "실제 승급 때만 레벨 업 표시");
                    if (area == 1 && question <= 2) render(app, question == 1 ? "answer-correct" : "answer-level-up");
                    if (oldChoice != null) oldChoice.doClick(0);
                    check(service.responses().size() == beforeAnswer + 1, "연출 중 중복 클릭 차단");
                    time.addAndGet(StarterAssessmentService.ANSWER_FEEDBACK_MILLIS * 1_000_000L);
                    app.refreshPhase();
                    check(service.responses().size() == beforeAnswer + 1
                            && !service.current().id().equals(view.id()), "선택 완료 즉시 한 번만 자동 판정");
                    check(((JLabel) named(app, "assessment-score")).getText().equals(
                            brainclassroom.model.AssessmentScoreMethod.DIFFICULTY_TIME.finalScore(
                                    view.areaId(), service.current().score()) + "점"),
                            "문제마다 원점수 합계의 환산 누적점수 갱신 " + area + "-" + question);
                    if (oldChoice != null) oldChoice.doClick(0);
                    check(service.responses().size() == beforeAnswer + 1, "이전 문제 버튼의 늦은 클릭 무시");
                    check(app.getName().equals("page-assessment"),
                            "여섯 문제 제출 뒤에도 분야 테스트 계속");
                }

                StarterAssessmentService.QuestionView continued = service.current();
                check(continued.areaNumber() == area && continued.questionNumber() == 7
                        && continued.difficulty() == 3 && continued.attemptedCount() == 6,
                        "여섯 문제 뒤 7번째 3단계 문제 계속 출제 " + area);
                check(!hasNamed(app, "area-skip"),
                        "3단계 반복 문제에도 종료 버튼 없음 " + area);
                if (area == 1) {
                    render(app, "onboarding-math-level3");
                }
                int responsesBeforeTimeout = service.responses().size();
                String displayedScore = ((JLabel) named(app, "assessment-score")).getText();
                time.addAndGet(continued.remainingMillis() * 1_000_000L);
                app.refreshPhase();
                check(service.responses().size() == responsesBeforeTimeout,
                        "시간 종료는 미완성 문제를 제출로 집계하지 않음 " + area);
                check(displayedScore.equals(service.areaSummary().result().finalScore() + "점"),
                        "마지막 누적 표시와 분야 최종점수 일치 " + area);
                check(app.getName().equals("page-area-summary")
                        && hasLabelContaining(app, "종료 이유: 시간 종료"),
                        "3단계 제한 시간 종료 후 분야별 결과 화면 " + area);
                if (area == 1) {
                    render(app, "onboarding-area-summary");
                }
                button(app, "area-continue").doClick();
                if (area < 6) {
                    StarterAssessmentService.QuestionView nextArea = service.current();
                    check(app.getName().equals("page-assessment")
                            && nextArea.areaNumber() == area + 1
                            && nextArea.questionNumber() == 1 && nextArea.difficulty() == 1,
                            "시간 종료 결과 확인 후 다음 분야 1단계 시작 " + area);
                }
            }

            check(viewedQuestions == 36 && service.isComplete(), "6분야 × 6문항 완료");
            check(app.getName().equals("page-result"), "마지막 분야 시간 종료 확인 후 결과 화면");
            check(named(app, "assessment-result-board") instanceof ChalkboardPanel,
                    "전체 최종 결과에 칠판 배경과 분필 받침 사용");
            AssessmentResult result = service.result();
            check(result.areas().stream().allMatch(area -> area.correctCount() == 6
                    && area.attemptedCount() == 6 && area.reachedDifficulty() == 3),
                    "각 분야 6문항 정답·3단계 도달");
            RadarChart resultRadar = (RadarChart) named(app, "assessment-radar");
            String resultValues = resultRadar.getAccessibleContext().getAccessibleDescription();
            for (AssessmentResult.AreaResult areaResult : result.areas()) {
                check(resultValues.contains(areaResult.title() + " " + areaResult.finalScore() + "점"),
                        areaResult.title() + " 수행 점수 그래프 반영");
            }
            check(active(app).stream().filter(JLabel.class::isInstance).map(JLabel.class::cast)
                    .anyMatch(label -> label.getText().contains("강점")), "강점 설명 표시");
            render(app, "onboarding-result");

            button(app, "result-home").doClick();
            check(app.getName().equals("page-home"), "결과 확인 후 메인 진입");
            RadarChart homeRadar = (RadarChart) named(app, "assessment-radar");
            check(resultValues.equals(homeRadar.getAccessibleContext().getAccessibleDescription()),
                    "결과·메인 동일 수행 점수 그래프");
            check(hasLabel(app, "반짝반짝 빛나는 공주님의 생각 놀이터"), "메인에 선택한 이름 반영·님 중복 방지");
            verifyAreaLibrary(app);
            verifyHomeGameMapping(app, gameLaunches);
            render(app, "onboarding-home");

            verifyTimeoutAutoAdvance();
            verifyPresentationWalkthrough();
            verifyPresentationSkip();
        });
        System.out.println(checks + " onboarding UI checks passed");
    }

    private static void verifyPresentationWalkthrough() {
        AtomicLong time = new AtomicLong();
        AtomicReference<StarterAssessmentService> serviceReference = new AtomicReference<>();
        OnboardingPanel app = new OnboardingPanel(() -> {
            var service = new StarterAssessmentService(time::get, new Random(20261122L));
            serviceReference.set(service);
            return service;
        }, null);
        completeProfileAndIntro(app);
        @SuppressWarnings("unchecked")
        JComboBox<String> difficulty = (JComboBox<String>) named(app, "presentation-difficulty");
        difficulty.setSelectedIndex(1);
        button(app, "presentation-begin").doClick();
        StarterAssessmentService service = serviceReference.get();
        check(app.isPresentation() && service.isPresentation(),
                "프론트와 서비스가 같은 발표 상태를 확인");
        check(service.isPracticing() && app.getName().equals("page-assessment")
                && service.current().difficulty() == 2, "발표용 2단계 연습부터 시작");
        check(((JLabel) named(app, "area-timer")).getText().equals("연습 중"),
                "연습 중에는 평가 시간 표시 안 함");
        render(app, "onboarding-presentation-practice");
        time.addAndGet(80_000_000_000L);
        app.refreshPhase();
        check(app.getName().equals("page-assessment") && service.responses().isEmpty(),
                "연습 도중 장시간 경과해도 평가 시간 및 점수 보존");

        var practice = service.current();
        var pair = mathAnswer(practice);
        button(app, "answer-" + pair.getFirst()).doClick();
        button(app, "answer-" + pair.getLast()).doClick();
        time.addAndGet(StarterAssessmentService.ANSWER_FEEDBACK_MILLIS * 1_000_000L);
        app.refreshPhase();
        check(service.isPracticeAnswered() && service.responses().isEmpty()
                && app.getName().equals("page-area-summary"),
                "연습 풀이가 평가 정답에 합산되지 않고 확인 화면으로 이동");
        render(app, "onboarding-presentation-practice-result");
        time.addAndGet(80_000_000_000L);
        button(app, "practice-begin-evaluation").doClick();
        check(app.getName().equals("page-assessment")
                && service.current().difficulty() == 2
                && service.current().remainingMillis() == 30_000,
                "확인 후 본 평가 시작 시 30초 새로 시작");
        check(!service.isPracticing() && service.responses().isEmpty(),
                "본 평가 첫 문제는 연습과 별도");
        render(app, "onboarding-presentation-evaluation");
        button(app, "presentation-skip-area").doClick();
        check(app.getName().equals("page-area-summary")
                && hasLabelContaining(app, "발표용 분야 건너뛰기")
                && service.areaSummary().result().attemptedCount() == 0,
                "발표용 분야 스킵은 제출하지 않은 문제를 미응답으로 남김");
        button(app, "area-continue").doClick();
        for (int area = 2; area <= 6; area++) {
            check(service.isPracticing() && service.current().areaNumber() == area
                    && service.current().difficulty() == 2,
                    "다음 분야 연습도 선택 난이도 적용 " + area);
            button(app, "practice-skip").doClick();
            check(app.getName().equals("page-area-summary")
                    && service.practiceOutcome() == StarterAssessmentService.PracticeOutcome.SKIPPED,
                    "연습 문제만 건너뛰기 " + area);
            button(app, "practice-begin-evaluation").doClick();
            check(service.current().remainingMillis() == 30_000,
                    "연습 스킵 후 본 평가 타이머 새로 시작 " + area);
            button(app, "presentation-skip-area").doClick();
            button(app, "area-continue").doClick();
        }
        check(service.isComplete() && app.getName().equals("page-result")
                && service.responses().isEmpty(), "6분야 발표용 스킵 결과 표시, 연습 미기록");
        check(app.isPresentation()
                && ((JLabel) named(app, "starter-storage-status")).getText().contains("저장하지 않아요"),
                "발표 결과는 저장되지 않음을 안내");
    }

    private static GameLauncher recordingLauncher(List<String> launches) {
        return new GameLauncher() {
            @Override
            public boolean isAvailable(String areaId) {
                return LearningArea.catalog().stream().anyMatch(area -> area.id().equals(areaId));
            }

            @Override
            public void launch(String areaId) {
                launches.add(areaId);
            }
        };
    }

    private static void verifyPresentationSkip() {
        AtomicLong time = new AtomicLong();
        OnboardingPanel app = OnboardingPanel.presentationDemo(time::get);
        button(app, "intro-back").doClick(0);
        button(app, "avatar-back").doClick(0);
        check(!hasNamed(app, "profile-name") && !hasNamed(app, "profile-gender"), "발표 생년월일 화면도 이름·성별 필드 제거");
        check(((BirthDatePicker) named(app, "profile-birthday")).date().equals(java.time.LocalDate.of(2018, 1, 1)),
                "발표 모드도 새 생년월일 기본값 사용");
        button(app, "profile-next").doClick(0);
        check(app.getName().equals("page-avatar"), "발표 소개 수정 후 빈 이름 없이 진행");
        button(app, "avatar-next").doClick(0);
        button(app, "assessment-begin").doClick(0);
        button(app, "answer-0").doClick(0);
        button(app, "answer-1").doClick(0);
        time.addAndGet(StarterAssessmentService.ANSWER_FEEDBACK_MILLIS * 1_000_000L);
        app.refreshPhase();
        button(app, "answer-0").doClick(0); // 두 번째 문제는 한 묶음만 선택하고 건너뛴다.
        for (int area = 1; area <= 6; area++) {
            var progress = active(app).stream().filter(javax.swing.JProgressBar.class::isInstance)
                    .map(javax.swing.JProgressBar.class::cast).findFirst().orElseThrow();
            check(progress.getString().startsWith(area + " / 6"), "중간 확인 없이 시연 분야 진입 " + area);
            AbstractButton skip = button(app, "area-skip");
            check(skip.getText().contains(area == 6 ? "최종 결과" : "다음 게임"), "시연 이동 버튼 목적지 표시");
            skip.doClick(0);
            skip.doClick(0); // 화면을 떠난 버튼에서 뒤늦게 전달된 클릭
        }
        check(app.getName().equals("page-result") && hasLabelContaining(app, "/1 정답")
                && ((JLabel) named(app, "starter-storage-status")).getText().contains("저장하지 않아요"),
                "제출한 한 문제만 시연 최종 결과에 반영");
        var description = named(app, "assessment-radar").getAccessibleContext().getAccessibleDescription();
        for (LearningArea area : LearningArea.catalog()) {
            check(description.contains(area.title() + " 미응답") != area.id().equals("math"),
                    "시연 중 건너뛴 분야 미응답 처리 " + area.id());
        }
        button(app, "result-home").doClick(0);
        check(hasLabel(app, "시연 학생님의 생각 놀이터"), "발표 프로필 이름을 입력창 없이 유지");
        button(app, "open-starter-test").doClick(0);
        button(app, "assessment-begin").doClick(0);
        for (int area = 0; area < 6; area++) button(app, "area-skip").doClick(0);
        check(hasLabelContaining(app, "아직 응답 기록이 없어요"), "시연을 다시 시작해 전부 건너뛰면 응답 기록 없음");
    }

    private static void completeProfileAndIntro(OnboardingPanel app) {
        check(app.getName().equals("page-profile"), "첫 화면은 프로필");
        render(app, "onboarding-profile");
        check(!hasNamed(app, "profile-next"), "호칭과 접두사를 고르기 전 소개 진행 차단");
        button(app, "profile-nickname-role-0").doClick(0);
        check(!hasNamed(app, "profile-next"), "호칭만 고른 상태로는 소개 진행 차단");
        render(app, "onboarding-nickname-prefixes");
        button(app, "profile-nickname-prefix-0").doClick(0);
        render(app, "onboarding-birthday");
        check(!hasNamed(app, "profile-name") && !hasNamed(app, "profile-gender"), "생년월일 화면의 이름·성별 필드 제거");
        ((BirthDatePicker) named(app, "profile-birthday")).setDate(java.time.LocalDate.now().minusYears(9));
        button(app, "profile-next").doClick();
        check(app.getName().equals("page-avatar"), "프로필 다음은 아바타");
        button(app, "mascot-tab-hat").doClick();
        button(app, "mascot-hat-beret").doClick();
        check(button(app, "mascot-hat-beret").isSelected(), "베레모 선택");
        render(app, "onboarding-avatar");
        button(app, "avatar-back").doClick();
        check(((BirthDatePicker) named(app, "profile-birthday")).date().equals(java.time.LocalDate.now().minusYears(9)),
                "꾸미기에서 뒤로 가도 생년월일 유지");
        button(app, "profile-name-back").doClick(0);
        button(app, "profile-nickname-role-0").doClick(0);
        button(app, "profile-nickname-prefix-0").doClick(0);
        check(((BirthDatePicker) named(app, "profile-birthday")).date().equals(java.time.LocalDate.now().minusYears(9)),
                "이름을 다시 골라도 생년월일 유지");
        button(app, "profile-next").doClick();
        button(app, "avatar-next").doClick();
        check(app.getName().equals("page-intro")
                && hasLabelContaining(app, "분야마다 30초"), "시작 전 6분야·30초 안내");
    }

    private static void verifyTimeoutAutoAdvance() {
        AtomicLong time = new AtomicLong();
        AtomicReference<StarterAssessmentService> serviceReference = new AtomicReference<>();
        OnboardingPanel app = new OnboardingPanel(() -> {
            StarterAssessmentService service = new StarterAssessmentService(
                    time::get, new Random(77L));
            serviceReference.set(service);
            return service;
        }, null);
        button(app, "profile-nickname-role-2").doClick(0);
        button(app, "profile-nickname-prefix-2").doClick(0);
        ((BirthDatePicker) named(app, "profile-birthday")).setDate(java.time.LocalDate.now().minusYears(10));
        button(app, "profile-next").doClick();
        button(app, "avatar-next").doClick();
        button(app, "assessment-begin").doClick();
        StarterAssessmentService service = serviceReference.get();
        check(service.current().areaId().equals("math") && service.responses().isEmpty(),
                "시간초과 검사 첫 분야 시작");
        for (int area = 1; area <= 6; area++) {
            time.addAndGet(StarterAssessmentService.AREA_DURATION_MILLIS * 1_000_000L);
            app.refreshPhase();
            check(app.getName().equals("page-area-summary")
                    && hasLabelContaining(app, "미응답")
                    && hasLabelContaining(app, "종료 이유: 시간 종료"),
                    "응답 없는 분야의 결과·종료 이유 표시 " + area);
            if (area == 4) {
                render(app, "onboarding-unanswered-area");
            }
            time.addAndGet(90_000_000_000L);
            app.refreshPhase();
            check(app.getName().equals("page-area-summary"), "결과 확인 전 자동 진행 차단 " + area);
            button(app, "area-continue").doClick();
            if (area < 6) {
                check(app.getName().equals("page-assessment")
                        && service.current().areaNumber() == area + 1
                        && service.current().questionNumber() == 1
                        && service.current().remainingMillis() == 30_000
                        && service.responses().isEmpty(),
                        "확인 뒤 다음 분야 시작·안내 시간 제외 " + area);
            }
        }
        check(service.isComplete() && app.getName().equals("page-result"),
                "여섯 분야 결과 확인 뒤 전체 결과 전환");
        check(((RadarChart) named(app, "assessment-radar")).getAccessibleContext()
                .getAccessibleDescription().contains("기억력 미응답"), "미응답 그래프 접근성 표시");
        button(app, "result-home").doClick();
        check(app.getName().equals("page-home"), "시간초과 결과에서 메인 진입");
        button(app, "area-math").doClick();
        check(button(app, "training-difficulty-settings").getText().contains("쉬움"), "첫 훈련의 기본 난이도는 쉬움");
        GameDemoPanel trainingPreview = (GameDemoPanel) named(app, "game-demo");
        button(app, "training-difficulty-settings").doClick(0);
        check(!trainingPreview.isDemoRunning(), "난이도 선택 중 미리보기 자동 클릭 중지");
        button(app, "training-difficulty-2").doClick(0);
        check(trainingPreview.isDemoRunning(), "난이도 선택 후 미리보기 재개");
        button(app, "library-measurement").doClick(0);
        check(!hasNamed(app, "training-difficulty-settings"), "측정 게임은 훈련 난이도 선택기를 숨김");
        button(app, "library-training").doClick(0);
        GameDemoPanel mathDemo = (GameDemoPanel) named(app, "game-demo");
        check(button(app, "training-difficulty-settings").getText().contains("어려움"),
                "측정 미리보기를 거쳐도 선택한 학습 난이도 유지");
        button(app, "library-play").doClick();
        TrainingGameFlowPanel mathFlow = (TrainingGameFlowPanel) named(
                app, "training-game-flow");
        check(app.getName().equals("page-game")
                && named(app, "embedded-game-host") instanceof JPanel
                && !hasNamed(app, "game-guide")
                && !hasNamed(app, "game-ready")
                && !mathDemo.isDemoRunning()
                && active(app).stream().noneMatch(BrainHammer.class::isInstance),
                "이 게임 하기 직후 시연을 멈추고 준비 화면을 생략");
        check(((JLabel) named(app, "game-countdown")).getText().equals("3")
                && !mathDemo.isDemoRunning()
                && active(app).stream().noneMatch(BrainHammer.class::isInstance),
                "게임 선택 직후 카운트다운 3 표시");
        render(app, "onboarding-game-countdown");
        mathFlow.advanceCountdown();
        check(((JLabel) named(app, "game-countdown")).getText().equals("2"),
                "같은 창 카운트다운 2 표시");
        mathFlow.advanceCountdown();
        check(((JLabel) named(app, "game-countdown")).getText().equals("1"),
                "같은 창 카운트다운 1 표시");
        mathFlow.advanceCountdown();
        check(active(app).stream().anyMatch(BrainHammer.class::isInstance)
                && mathFlow.isGameStarted(),
                "카운트다운 뒤 숫자망치와 제한시간 자동 시작");
        BrainHammer hammer = active(app).stream().filter(BrainHammer.class::isInstance)
                .map(BrainHammer.class::cast).findFirst().orElseThrow();
        check(hasLabelContaining(hammer, "어려움 · 숫자 4종")
                && active(hammer).stream().noneMatch(JComboBox.class::isInstance),
                "목록에서 선택한 어려움으로 시작하고 게임판의 중복 난이도 선택은 제거");
        hammer.putClientProperty(brainclassroom.game.TrainingSummary.PROPERTY,
                new brainclassroom.game.TrainingSummary(4, "시간 종료"));
        check(hasNamed(app, "training-result") && hasLabel(app, "정답 4개"),
                "실제 게임 호스트의 결과 카드 표시");
        render(app, "onboarding-training-result");
        button(app, "training-result-next").doClick();
        check(hasNamed(app, "game-countdown-page") && hasLabelContaining(app, "거짓말쟁이")
                && !((TrainingGameFlowPanel) named(app, "training-game-flow")).isGameStarted(),
                "다음 분야도 카운트다운 동안 게임 시간 정지");
        button(app, "game-back").doClick();
        check(app.getName().equals("page-home"), "게임 뒤로 가기로 같은 창 메인 복귀");
        button(app, "area-logic").doClick();
        button(app, "library-play").doClick();
        TrainingGameFlowPanel logicFlow = (TrainingGameFlowPanel) named(
                app, "training-game-flow");
        check(((JLabel) named(app, "game-countdown")).getText().equals("3"),
                "거짓말쟁이 찾기도 선택 즉시 카운트다운 표시");
        button(app, "game-back").doClick();
        logicFlow.advanceCountdown();
        logicFlow.advanceCountdown();
        logicFlow.advanceCountdown();
        check(app.getName().equals("page-home")
                && active(app).stream().noneMatch(LiarGame.class::isInstance),
                "카운트다운 중 뒤로 가면 게임 시작과 타이머 차단");
    }

    private static void checkTimer(OnboardingPanel app,
            StarterAssessmentService.QuestionView view, int question) {
        JLabel timer = (JLabel) named(app, "area-timer");
        check(timer.getText().contains("초")
                && timer.getAccessibleContext().getAccessibleName().contains("남은 시간"),
                "분야별 30초 타이머 표시");
        if (question == 1) {
            check(view.remainingMillis() == StarterAssessmentService.AREA_DURATION_MILLIS,
                    "새 분야 타이머 30초 초기화");
        }
    }

    private static void answerMath(OnboardingPanel app,
            StarterAssessmentService.QuestionView view, StarterAssessmentService service) {
        check(view.choices().size() == 4 && view.selectionsRequired() == 2,
                "수학 보기 4개·두 묶음 선택");
        for (int option = 0; option < 4; option++) {
            check(button(app, "answer-" + option).getText().isEmpty(),
                    "수학 " + (option + 1) + "번 보기를 그림으로 표시");
        }
        JPanel choices = (JPanel) button(app, "answer-0").getParent();
        check(choices.getLayout() instanceof GridLayout layout
                && layout.getRows() == 2 && layout.getColumns() == 2,
                "수학 선택지 2×2 배치");
        List<Integer> answer = mathAnswer(view);
        button(app, "answer-" + answer.get(0)).doClick();
        check(service.current().id().equals(view.id()), "수학 첫 묶음은 자동 판정하지 않음");
        check(button(app, "answer-" + answer.get(0)).isSelected(), "둘둘 덧샘 첫 선택 유지");
        if (view.questionNumber() == 1) {
            render(app, "onboarding-math-selected");
        }
        button(app, "answer-" + answer.get(0)).doClick();
        check(!button(app, "answer-" + answer.get(0)).isSelected(), "둘둘 덧샘 같은 답 재클릭 취소");
        if (view.questionNumber() == 1) render(app, "onboarding-math-cancelled");
        button(app, "answer-" + answer.get(1)).doClick();
        check(service.current().id().equals(view.id()), "선택 취소 후 한 묶음만 남으면 판정하지 않음");
        button(app, "answer-" + answer.get(0)).doClick();
        check(service.current().phase() == StarterAssessmentService.Phase.FEEDBACK, "서로 다른 두 묶음 선택 완료 즉시 판정");
        for (int option = 0; option < 4; option++)
            check(!button(app, "answer-" + option).isSelected(), "다음 문제는 이전 선택 없이 시작");
    }

    private static void answerLogic(OnboardingPanel app,
            StarterAssessmentService.QuestionView view) {
        QuestionVisualPanel visual = (QuestionVisualPanel) named(app, "question-visual");
        check(view.sceneItems().size() == view.difficulty() + 1
                && visual.getAccessibleContext().getAccessibleDescription()
                        .contains("저울 " + view.sceneItems().size() + "개"),
                "논리 단계별 저울 장면 표시");
        if (view.difficulty() == 3) {
            check(visual.getAccessibleContext().getAccessibleDescription().contains("2×2"),
                    "논리 어려움 저울 4개 2×2 접근성 설명");
            if (view.questionNumber() == 5) {
                render(app, "onboarding-logic-level3");
            }
        }
        check(view.prompt().equals("가장 무거운 물체를 골라요")
                        && hasLabel(app, "가장 무거운 물체를 골라요"),
                "모든 단계에서 가장 무거운 물체를 찾는 안내 표시");
        chooseSingle(app, logicAnswer(view));
    }

    private static void answerSpatial(OnboardingPanel app,
            StarterAssessmentService.QuestionView view) {
        QuestionVisualPanel visual = (QuestionVisualPanel) named(app, "question-visual");
        check(view.choices().size() == 3
                && visual.getAccessibleContext().getAccessibleDescription().contains("회전 방향"),
                "공간지각 기준 도형·회전 장면 표시");
        if (view.difficulty() == 1) {
            int turn = Integer.parseInt(view.prompt().replaceAll("\\D+", ""));
            check(turn == 90 || turn == 180, "공간 1단계 90·180도 회전");
        }
        chooseSingle(app, spatialAnswer(view));
    }

    private static void answerMemory(OnboardingPanel app, StarterAssessmentService service,
            StarterAssessmentService.QuestionView view, AtomicLong time) {
        int expectedLength = switch (view.difficulty()) {
            case 1 -> 3;
            case 2 -> 5;
            case 3 -> 7;
            default -> throw new AssertionError();
        };
        check(view.phase() == StarterAssessmentService.Phase.MEMORIZE
                && view.inputLength() == expectedLength, "기억 단계별 3·5·7자리 제시");
        List<Integer> digits = sequence(view.stimulus());
        check(digits.size() == expectedLength
                && named(app, "memory-keypad") instanceof MemoryKeypadPanel,
                "기억 숫자와 숫자패드 표시");
        check(!button(app, "memory-digit-0").isEnabled()
                && !hasNamed(app, "answer-submit"), "제출 버튼 없이 2초 제시 중 입력 차단");
        if (view.questionNumber() == 1) {
            time.addAndGet(1_999_000_000L);
            app.refreshPhase();
            check(service.current().phase() == StarterAssessmentService.Phase.MEMORIZE,
                    "기억 숫자를 2초 이전까지 표시");
            time.addAndGet(1_000_000L);
        } else {
            time.addAndGet(StarterAssessmentService.MEMORY_PRESENTATION_MILLIS * 1_000_000L);
        }
        app.refreshPhase();
        check(service.current().phase() == StarterAssessmentService.Phase.ANSWER
                && button(app, "memory-digit-0").isEnabled(),
                "2초 경계에서 숫자 숨김·입력 활성화");
        if (view.questionNumber() == 1) {
            render(app, "onboarding-memory-answer");
            button(app, "memory-digit-9").doClick();
            button(app, "memory-backspace").doClick();
            check(service.current().id().equals(view.id())
                    && ((MemoryKeypadPanel) named(app, "memory-keypad")).value().isEmpty(),
                    "기억 숫자 한 개 지우기는 판정하지 않음");
        }
        for (int index = 0; index < digits.size(); index++) {
            button(app, "memory-digit-" + digits.get(index)).doClick();
            check((service.current().phase() == StarterAssessmentService.Phase.FEEDBACK) == (index == digits.size() - 1),
                    "필요한 마지막 숫자 입력 시에만 판정");
        }
    }

    private static void answerAttention(OnboardingPanel app,
            StarterAssessmentService.QuestionView view) {
        int[][] ranges = {{3, 5}, {6, 8}, {9, 11}};
        check(view.sceneItems().size() >= ranges[view.difficulty() - 1][0]
                && view.sceneItems().size() <= ranges[view.difficulty() - 1][1],
                "주의 단계별 위쪽 도형 수");
        ShapeSearchPanel search = (ShapeSearchPanel) named(app, "attention-search");
        String description = search.getAccessibleContext().getAccessibleDescription();
        check(view.choices().size() == 3
                && description.contains("위쪽 도형 " + view.sceneItems().size() + "개")
                && description.contains("선택지 3개"), "주의 위쪽 도형·아래 선택지 3개");
        int answer = attentionAnswer(view);
        AbstractButton choice = button(app, "attention-item-" + answer);
        choice.doClick();
        check(choice.isSelected(),
                "주의 상단에 있는 도형 선택 강조");
    }

    private static void answerFlexibility(OnboardingPanel app,
            StarterAssessmentService.QuestionView view) {
        QuestionVisualPanel visual = (QuestionVisualPanel) named(app, "question-visual");
        String description = visual.getAccessibleContext().getAccessibleDescription();
        check(description.contains(view.prompt()) && description.contains(part(view.target(), 1)),
                "사고전환 질문을 예시 도형 바로 위에 표시");
        if (view.difficulty() >= 2 && view.prompt().endsWith("색깔은?")) {
            check(view.choices().stream().map(value -> part(value, 1)).distinct().count() == 3,
                    "사고전환 2·3단계 색 문제의 보기 모양 변경");
        }
        if (view.difficulty() >= 2 && view.prompt().endsWith("모양은?")) {
            check(view.choices().stream().map(value -> part(value, 0)).distinct().count() == 3,
                    "사고전환 2·3단계 모양 문제의 보기 색 변경");
        }
        chooseSingle(app, flexibilityAnswer(view));
    }

    private static void chooseSingle(OnboardingPanel app, int option) {
        AbstractButton choice = button(app, "answer-" + option);
        choice.doClick();
        check(choice.isSelected(), "선택한 그림 카드 자동 제출");
    }

    private static void verifyAreaLibrary(OnboardingPanel app) {
        check(!hasNamed(app, "start-game") && !hasNamed(app, "preview-selector") && !hasNamed(app, "preview-open"),
                "메인의 하단 실행·유형 선택·미리보기 제거");
        button(app, "area-math").doClick();
        check(app.getName().equals("page-library") && hasNamed(app, "game-demo"), "분야 클릭으로 게임 목록과 미리보기 진입");
        check(((JPanel) named(app, "area-game-list")).getComponentCount() == 4, "기존 두 게임과 준비 중 두 줄");
        button(app, "library-measurement").doClick();
        check(hasNamed(app, "measurement-demo") && button(app, "library-play").isEnabled(), "테스트 게임 예시와 실행 연결");
        button(app, "library-back").doClick();
        check(app.getName().equals("page-home"), "분야 선택으로 복귀");
    }

    private static void verifyHomeGameMapping(OnboardingPanel app, List<String> gameLaunches) {
        for (LearningArea area : LearningArea.catalog()) {
            button(app, "area-" + area.id()).doClick();
            check(hasLabel(app, area.trainingGame()), "게임 목록에서 " + area.title() + " 학습 선택");
            check(button(app, "library-play").isEnabled(), area.title() + " 게임 실행 상태");
            button(app, "library-play").doClick();
            button(app, "library-back").doClick();
        }
        check(gameLaunches.equals(LearningArea.catalog().stream().map(LearningArea::id).toList()), "여섯 훈련 게임 실행기 전달");
        check(!hasNamed(app, "mode-training") && !hasNamed(app, "mode-measurement"), "상단 모드 버튼 제거");
        button(app, "area-math").doClick();
        check(button(app, "library-play").isEnabled(), "테스트 게임 실행 가능");
        button(app, "library-back").doClick();

    }

    private static List<Integer> mathAnswer(StarterAssessmentService.QuestionView view) {
        int target = integerPart(view.target());
        for (int first = 0; first < view.choices().size(); first++) {
            for (int second = first + 1; second < view.choices().size(); second++) {
                if (integerPart(view.choices().get(first))
                        + integerPart(view.choices().get(second)) == target) {
                    return List.of(first, second);
                }
            }
        }
        throw new AssertionError("수학 정답 조합 없음");
    }

    private static int logicAnswer(StarterAssessmentService.QuestionView view) {
        String answer = logicExtreme(view, true);
        return requireOption(view, answer);
    }

    private static String logicExtreme(StarterAssessmentService.QuestionView view,
            boolean heaviest) {
        List<String> knownHeavier = new ArrayList<>();
        List<String> knownLighter = new ArrayList<>();
        for (String encoded : view.sceneItems()) {
            LogicScale scale = logicScale(encoded);
            if (scale.leftItems().size() != 1 || scale.rightItems().size() != 1) {
                continue;
            }
            String heavier = scale.leftHeavier()
                    ? scale.leftItems().getFirst() : scale.rightItems().getFirst();
            String lighter = scale.leftHeavier()
                    ? scale.rightItems().getFirst() : scale.leftItems().getFirst();
            knownHeavier.add(heavier);
            knownLighter.add(lighter);
        }
        List<String> excluded = heaviest ? knownLighter : knownHeavier;
        List<String> candidates = view.choices().stream()
                .filter(choice -> !excluded.contains(choice)).toList();
        if (candidates.size() != 1) {
            throw new AssertionError("논리 최상·최하 물체를 하나로 추론할 수 없음: "
                    + view.sceneItems());
        }
        return candidates.getFirst();
    }

    private static LogicScale logicScale(String encoded) {
        int greater = encoded.indexOf('>');
        int less = encoded.indexOf('<');
        if ((greater >= 0) == (less >= 0)) {
            throw new AssertionError("저울 장면 형식: " + encoded);
        }
        int separator = greater >= 0 ? greater : less;
        return new LogicScale(
                logicItems(encoded.substring(0, separator)),
                logicItems(encoded.substring(separator + 1)), greater >= 0);
    }

    private static List<String> logicItems(String encoded) {
        List<String> items = List.of(encoded.split(",", -1));
        if (items.isEmpty() || items.stream().anyMatch(String::isBlank)) {
            throw new AssertionError("저울 접시 물체 형식: " + encoded);
        }
        return items;
    }

    private static int spatialAnswer(StarterAssessmentService.QuestionView view) {
        int reference = integerPart(view.target());
        int turn = Integer.parseInt(view.prompt().replaceAll("\\D+", ""));
        int expected = (reference + turn) % 360;
        for (int index = 0; index < view.choices().size(); index++) {
            if (integerPart(view.choices().get(index)) == expected) {
                return index;
            }
        }
        throw new AssertionError("공간 정답 없음");
    }

    private static int attentionAnswer(StarterAssessmentService.QuestionView view) {
        for (int index = 0; index < view.choices().size(); index++) {
            if (view.sceneItems().contains(view.choices().get(index))) {
                return index;
            }
        }
        throw new AssertionError("주의 정답 없음");
    }

    private static int flexibilityAnswer(StarterAssessmentService.QuestionView view) {
        boolean colorQuestion = view.prompt().endsWith("색깔은?");
        int component = colorQuestion ? 0 : 1;
        String expected = part(view.target(), component);
        int rotation = integerPart(view.target());
        for (int index = 0; index < view.choices().size(); index++) {
            String choice = view.choices().get(index);
            if (part(choice, component).equals(expected)
                    && (colorQuestion || integerPart(choice) == rotation)) {
                return index;
            }
        }
        throw new AssertionError("사고전환 정답 없음");
    }

    private static int requireOption(StarterAssessmentService.QuestionView view, String value) {
        int option = view.choices().indexOf(value);
        if (option < 0) {
            throw new AssertionError("선택지에 정답 없음: " + value);
        }
        return option;
    }

    private static List<Integer> sequence(String stimulus) {
        return Arrays.stream(stimulus.split("\\s*→\\s*"))
                .map(Integer::valueOf).toList();
    }

    private static int integerPart(String encoded) {
        return Integer.parseInt(part(encoded, 2));
    }

    private static String part(String encoded, int index) {
        String[] parts = encoded.split("\\|", -1);
        if (parts.length != 3) {
            throw new AssertionError("색|대상|숫자 형식 아님: " + encoded);
        }
        return parts[index];
    }

    private static AbstractButton button(Container parent, String name) {
        return (AbstractButton) named(parent, name);
    }

    private static Component named(Container parent, String name) {
        return active(parent).stream().filter(component -> name.equals(component.getName()))
                .findFirst().orElseThrow(() -> new AssertionError("화면 요소 없음: " + name));
    }

    private static boolean hasNamed(Container parent, String name) {
        return active(parent).stream().anyMatch(component -> name.equals(component.getName()));
    }

    private static boolean hasLabel(Container parent, String text) {
        return active(parent).stream().filter(JLabel.class::isInstance).map(JLabel.class::cast)
                .anyMatch(label -> label.getText().equals(text)
                        || label.getText().equals(Ui.html("<html>" + Ui.escape(text) + "</html>")));
    }

    private static boolean hasLabelContaining(Container parent, String text) {
        return active(parent).stream().filter(JLabel.class::isInstance).map(JLabel.class::cast)
                .anyMatch(label -> label.getText() != null && label.getText().contains(text));
    }

    private static List<Component> active(Container parent) {
        List<Component> result = new ArrayList<>();
        for (Component child : parent.getComponents()) {
            if (child.isVisible()) {
                result.add(child);
                if (child instanceof Container container) {
                    result.addAll(active(container));
                }
            }
        }
        return result;
    }

    private static void render(OnboardingPanel app, String filename) {
        app.setSize(app.getPreferredSize());
        layout(app);
        BufferedImage image = new BufferedImage(
                app.getWidth(), app.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            app.printAll(graphics);
            Path path = Path.of("build", filename + ".png");
            Files.createDirectories(path.getParent());
            ImageIO.write(image, "png", path.toFile());
        } catch (java.io.IOException error) {
            throw new IllegalStateException(error);
        } finally {
            graphics.dispose();
        }
    }

    private static void layout(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) {
                layout(container);
            }
        }
    }

    private static void check(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
        checks++;
    }
}
