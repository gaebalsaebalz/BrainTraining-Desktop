package brainclassroom.frontend;

import brainclassroom.game.BrainHammer;
import brainclassroom.game.LiarGame;
import brainclassroom.game.RailGame;
import brainclassroom.game.ReverseMemoryGame;
import brainclassroom.game.SortingGame;
import brainclassroom.game.TreasureGame;
import brainclassroom.game.TrainingSummary;
import brainclassroom.onboarding.AssessmentResult;
import brainclassroom.onboarding.StudentProfile;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

public final class FrontendCheck {
    private static int checks;

    private record HostedGame(String areaId, String title, JComponent view,
            java.util.function.IntConsumer startAction, Runnable stopAction) {
    }

    private FrontendCheck() {
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            BirthDatePickerCheck.verify();
            AnswerReactionCheck.verify();
            NicknamePickerCheck.verify();
            MascotCustomizerCheck.verify();
            MathObjectLayoutCheck.verify();
            List<HostedGame> hostedGames = new ArrayList<>();
            List<String> startedGames = new ArrayList<>();
            List<String> stoppedTitles = new ArrayList<>();
            int windowsBefore = Window.getWindows().length;
            EmbeddedGameLauncher realLauncher = new EmbeddedGameLauncher(
                    (areaId, title, view, startAction, stopAction) -> hostedGames.add(
                            new HostedGame(areaId, title, view, levelIndex -> {
                                startAction.accept(levelIndex);
                                startedGames.add(areaId + ":" + levelIndex);
                            }, () -> {
                                stopAction.run();
                                stoppedTitles.add(title);
                            })));
            List<String> areaIds = LearningArea.catalog().stream().map(LearningArea::id).toList();
            check(areaIds.stream().allMatch(realLauncher::isAvailable)
                    && !realLauncher.isAvailable("unknown"), "실제 실행기의 여섯 훈련 게임 매핑");
            check(QuestionVisualPanel.logicObjectColor("기차").equals(new Color(44, 48, 52))
                            && QuestionVisualPanel.logicObjectColor("로봇")
                                    .equals(new Color(142, 148, 154))
                            && !QuestionVisualPanel.logicObjectColor("기차")
                                    .equals(QuestionVisualPanel.logicObjectColor("로봇"))
                            && !QuestionVisualPanel.logicObjectColor("자동차")
                                    .equals(QuestionVisualPanel.logicObjectColor("기차"))
                            && !QuestionVisualPanel.logicObjectColor("자동차")
                                    .equals(QuestionVisualPanel.logicObjectColor("로봇")),
                    "논리 측정 기차 검정·로봇 회색·자동차 보라 구분");
            check(QuestionVisualPanel.logicScaleColumns(2) == 2
                            && QuestionVisualPanel.logicScaleRows(2) == 1
                            && QuestionVisualPanel.logicScaleColumns(3) == 3
                            && QuestionVisualPanel.logicScaleRows(3) == 1
                            && QuestionVisualPanel.logicScaleColumns(4) == 2
                            && QuestionVisualPanel.logicScaleRows(4) == 2,
                    "논리 측정 저울 2·3개 한 줄과 4개 2×2 배치");
            Polygon triangle = AssessmentShapes.equilateralTriangle(104);
            double firstSide = distance(triangle, 0, 1);
            double secondSide = distance(triangle, 1, 2);
            double thirdSide = distance(triangle, 2, 0);
            check(Math.max(firstSide, Math.max(secondSide, thirdSide))
                            - Math.min(firstSide, Math.min(secondSide, thirdSide)) <= 1.0,
                    "측정 화면 공용 삼각형의 세 변 길이 동일");
            areaIds.forEach(realLauncher::launch);
            check(hostedGames.size() == 6, "여섯 훈련 게임을 현재 창 호스트에 전달");
            check(hostedGames.get(0).title().equals("숫자 블록 망치")
                    && hostedGames.get(0).view() instanceof BrainHammer,
                    "수학 숫자망치 패널 연결");
            check(hostedGames.get(1).title().equals("거짓말쟁이 찾기")
                    && hostedGames.get(1).view() instanceof LiarGame,
                    "논리 거짓말쟁이 찾기 패널 연결");
            check(hostedGames.get(2).title().equals("기차 선로 건설")
                    && hostedGames.get(2).view() instanceof RailGame,
                    "공간 선로연결 패널 연결");
            check(hostedGames.get(3).title().equals("거꾸로 기억하기")
                    && hostedGames.get(3).view() instanceof ReverseMemoryGame,
                    "기억 거꾸로 입력 패널 연결");
            check(hostedGames.get(4).title().equals("움직이는 도형 찾기")
                    && hostedGames.get(4).view() instanceof TreasureGame,
                    "주의 움직이는 도형 패널 연결");
            check(hostedGames.get(5).title().equals("장난감 분류 공장")
                    && hostedGames.get(5).view() instanceof SortingGame,
                    "사고전환 분류 공장 패널 연결");
            check(Window.getWindows().length == windowsBefore
                    && hostedGames.stream().allMatch(game -> game.view().getTopLevelAncestor() == null),
                    "게임 실행 시 별도 창을 만들지 않음");
            for (int index = 0; index < hostedGames.size(); index++) {
                hostedGames.get(index).startAction().accept(index % 3);
            }
            check(hostedGames.stream().map(HostedGame::areaId).toList().equals(areaIds)
                    && startedGames.equals(List.of("math:0", "logic:1", "spatial:2",
                            "memory:0", "attention:1", "flexibility:2")),
                    "여섯 게임의 시작 난이도 콜백 실행");
            hostedGames.forEach(game -> game.stopAction().run());
            check(stoppedTitles.equals(hostedGames.stream().map(HostedGame::title).toList()),
                    "여섯 게임 종료 콜백 실행");
            boolean unsupportedRejected = false;
            try {
                realLauncher.launch("unknown");
            } catch (IllegalArgumentException expected) {
                unsupportedRejected = true;
            }
            check(unsupportedRejected, "미연결 게임 실행 거부");
            List<String> launches = new ArrayList<>();
            GameLauncher launcher = new GameLauncher() {
                @Override
                public boolean isAvailable(String areaId) {
                    return areaIds.contains(areaId);
                }

                @Override
                public void launch(String areaId) {
                    launches.add(areaId);
                }
            };
            HomePanel home = new HomePanel();
            check(LearningArea.catalog().stream().map(LearningArea::id).distinct().count() == 6,
                    "6개 분야 고정 식별자 중복 없음");
            check(LearningArea.catalog().stream().allMatch(area ->
                    descendants(home).stream().anyMatch(c -> ("area-" + area.id()).equals(c.getName()))),
                    "6개 분야 카드 표시");
            List<String> selections = new ArrayList<>();
            home.setAreaHandler(area -> selections.add(area.id()));
            home.setSize(1220, 940); layout(home); layout(home);
            for (LearningArea area : LearningArea.catalog()) {
                AbstractButton card = button(home, "area-" + area.id());
                JLabel words = descendants(card).stream().filter(JLabel.class::isInstance).map(JLabel.class::cast).findFirst().orElseThrow();
                words.dispatchEvent(new java.awt.event.MouseEvent(words, java.awt.event.MouseEvent.MOUSE_ENTERED,
                        System.currentTimeMillis(), 0, words.getWidth() / 2, words.getHeight() / 2, 0, false));
                check(card.getModel().isRollover(), "분야 버튼의 자식 글자 호버 전달");
                check(hasLabel(home, area.abilityDescription()), area.title() + " 호버 능력 설명");
                check(named(home, "area-mascot").getAccessibleContext().getAccessibleDescription().equals(area.mascotAction()),
                        area.title() + " 마스코트 활동");
                button(home, "area-" + area.id()).doClick();
                check(selections.getLast().equals(area.id()), "분야별 목록 이동");
                AreaGamesPanel library = new AreaGamesPanel(area, false, launcher, null, null, null, () -> { });
                check(((JPanel) named(library, "area-game-list")).getComponentCount() == 4, "게임 목록 네 줄");
                check(!button(library, "library-coming-0").isEnabled(), "준비 중 게임 실행 차단");
                button(library, "library-play").doClick();
                check(launches.getLast().equals(area.id()), area.title() + " 훈련 실행 매핑");
                button(library, "library-measurement").doClick();
                check(!button(library, "library-play").isEnabled(), "미연결 측정 실행 차단");
                library.stopPreview();
                words.dispatchEvent(new java.awt.event.MouseEvent(words, java.awt.event.MouseEvent.MOUSE_EXITED,
                        System.currentTimeMillis(), 0, -1000, -1000, 0, false));
                check(!card.getModel().isRollover(), "분야 버튼 이탈 후 빨간 테두리 해제");
            }
            check(descendants(home).stream().noneMatch(c -> "start-game".equals(c.getName()) || "preview-selector".equals(c.getName())),
                    "메인 하단 실행과 게임 유형 선택 제거");
            check(descendants(home).stream().noneMatch(c -> "mode-training".equals(c.getName()) || "mode-measurement".equals(c.getName())),
                    "메인 상단 학습하기·측정하기 버튼 제거");
            RadarScoreCheck.verify();
            checkPracticeRecommendations();
            checkTrainingFlow();
            render(home, Path.of("build", "home-screen.png"));
            checkResponsiveHome();
        });
        GameplayPreviewCheck.verifyLivePlayback();
        System.out.println(checks + " UI checks passed; screenshot: build/home-screen.png");
    }

    private static AbstractButton button(Container parent, String name) {
        return descendants(parent).stream().filter(c -> name.equals(c.getName()))
                .filter(AbstractButton.class::isInstance).map(AbstractButton.class::cast)
                .findFirst().orElseThrow();
    }

    private static void checkTrainingFlow() {
        LearningArea mathArea = LearningArea.catalog().stream()
                .filter(area -> area.id().equals("math")).findFirst().orElseThrow();
        LearningArea spatialArea = LearningArea.catalog().stream()
                .filter(area -> area.id().equals("spatial")).findFirst().orElseThrow();
        LearningArea memoryArea = LearningArea.catalog().stream()
                .filter(area -> area.id().equals("memory")).findFirst().orElseThrow();
        LearningArea attentionArea = LearningArea.catalog().stream()
                .filter(area -> area.id().equals("attention")).findFirst().orElseThrow();
        check(mathArea.trainingDescription().contains("최대 4·7·9개")
                        && mathArea.trainingDescription().contains("같은 폭")
                        && mathArea.trainingDescription().contains("눌러 없애고")
                        && mathArea.trainingDescription().contains("남은 숫자의 합"),
                "수학 설명이 단계별 블록 수·고정 폭·클릭 제거와 남은 합 규칙 안내");
        check(spatialArea.trainingDescription().contains("3×3")
                        && spatialArea.trainingDescription().contains("? 타일")
                        && spatialArea.trainingDescription().contains("진행 방향 화살표")
                        && spatialArea.trainingDescription().contains("입구")
                        && spatialArea.trainingDescription().contains("가장자리의 출구")
                        && !spatialArea.trainingDescription().contains("돌리고"),
                "공간 설명이 실제 ? 타일·방향 화살표·보드 입구와 출구 안내");
        check(memoryArea.trainingDescription().contains("왼쪽부터 1초마다")
                        && memoryArea.trainingDescription().contains("모두 사라지면")
                        && memoryArea.trainingDescription().contains("오른쪽부터"),
                "기억 설명이 실제 순차 공개와 역순 입력 안내");
        check(attentionArea.trainingDescription().contains("판 안에서")
                        && attentionArea.trainingDescription().contains("튕기며 움직이는")
                        && attentionArea.trainingDescription().contains("색이나 모양")
                        && attentionArea.trainingDescription().contains("클릭"),
                "주의 설명이 실제 이동 도형과 색·모양 클릭 안내");
        GameplayPreviewCheck.verify();

        AtomicInteger starts = new AtomicInteger();
        AtomicInteger selectedLevel = new AtomicInteger(-1);
        AtomicInteger stops = new AtomicInteger();
        AtomicInteger nextAreas = new AtomicInteger();
        AtomicInteger returnsHome = new AtomicInteger();
        JPanel gameView = new JPanel();
        gameView.setName("flow-test-game");
        TrainingGameFlowPanel flow = new TrainingGameFlowPanel(
                "logic", "거짓말쟁이 찾기",
                gameView, 2, levelIndex -> {
                    selectedLevel.set(levelIndex);
                    starts.incrementAndGet();
                }, stops::incrementAndGet, nextAreas::incrementAndGet, returnsHome::incrementAndGet);
        check(named(flow, "game-countdown-page").isVisible()
                        && descendants(flow).stream().noneMatch(component -> java.util.Set.of(
                                "game-guide", "game-ready", "game-start-level", "game-demo")
                                .contains(component.getName() == null ? "" : component.getName())),
                "추가 준비 화면 없이 바로 카운트다운 표시");
        check(((JLabel) named(flow, "game-countdown")).getText().equals("3")
                        && starts.get() == 0,
                "선택 즉시 제한시간 시작 전 3 표시");
        flow.advanceCountdown();
        check(((JLabel) named(flow, "game-countdown")).getText().equals("2"),
                "카운트다운 2 표시");
        flow.advanceCountdown();
        check(((JLabel) named(flow, "game-countdown")).getText().equals("1"),
                "카운트다운 1 표시");
        flow.advanceCountdown();
        check(starts.get() == 1 && selectedLevel.get() == 2 && gameView.isVisible(),
                "카운트다운 뒤 선택한 어려움으로 게임 자동 시작");
        flow.advanceCountdown();
        check(starts.get() == 1, "늦은 카운트다운 이벤트로 중복 시작하지 않음");
        gameView.putClientProperty(TrainingSummary.PROPERTY, new TrainingSummary(3, "시간 종료"));
        check(named(flow, "training-result").isVisible()
                && hasLabel(flow, "정답 3개") && hasLabel(flow, "종료 이유: 시간 종료")
                && !gameView.getParent().isVisible() && stops.get() == 1,
                "학습 종료 뒤 게임 타이머 정지·정답 수·종료 이유 결과 표시");
        gameView.putClientProperty(TrainingSummary.PROPERTY, new TrainingSummary(9, "중복"));
        check(hasLabel(flow, "정답 3개") && stops.get() == 1, "중복 종료 이벤트가 결과를 덮어쓰지 않음");
        check(nextAreas.get() == 0 && returnsHome.get() == 0, "학습 결과 확인 전 자동 이동 없음");
        button(flow, "training-result-next").doClick();
        button(flow, "training-result-home").doClick();
        check(nextAreas.get() == 1 && returnsHome.get() == 1, "결과 확인 뒤 다음 분야·교실 이동 콜백");
        flow.stopFlow();
        check(stops.get() == 2, "결과 이탈 시 게임 흐름 종료 콜백 실행");

        AtomicInteger cancelledStarts = new AtomicInteger();
        AtomicInteger cancelledStops = new AtomicInteger();
        TrainingGameFlowPanel cancelled = new TrainingGameFlowPanel(
                "math", "숫자 블록 망치", new JPanel(),
                ignored -> cancelledStarts.incrementAndGet(), cancelledStops::incrementAndGet);
        cancelled.stopFlow();
        cancelled.advanceCountdown();
        cancelled.advanceCountdown();
        cancelled.advanceCountdown();
        check(cancelledStarts.get() == 0 && cancelledStops.get() == 1,
                "카운트다운 중 종료하면 게임 시작 차단");
    }

    private static Component named(Container parent, String name) {
        if (name.equals(parent.getName())) {
            return parent;
        }
        return descendants(parent).stream().filter(component -> name.equals(component.getName()))
                .findFirst().orElseThrow(() -> new AssertionError("화면 요소 없음: " + name));
    }

    private static void checkPracticeRecommendations() {
        int[] rawScores = {300, 80, 1205, 600, 200, 1800};
        List<AssessmentResult.AreaResult> scores = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            LearningArea area = LearningArea.catalog().get(i);
            scores.add(new AssessmentResult.AreaResult(area.id(), area.title(), 1, 2, 1000, 1, rawScores[i]));
        }
        AssessmentResult result = new AssessmentResult(scores);
        check(result.recommendedAreas().stream().map(brainclassroom.model.StarterAssessmentRecord.Area::areaId)
                .toList().equals(List.of("logic", "attention")), "화면 결과가 백엔드의 최저점 동점 추천 사용");
        check(result.practiceTitles().equals("논리추론능력, 주의집중력")
                && result.practiceText().contains("논리추론능력, 주의집중력 분야의 이번 점수"),
                "결과 설명과 교실 안내가 같은 추천 분야 표시");
        HomePanel home = new HomePanel(new StudentProfile("recommend-user", "추천친구", 9, "선택 안 함", "곰"),
                result);
        check(hasLabel(home, "함께 연습할 분야: 논리추론능력, 주의집중력"), "기존 교실 화면에 추천 연결");
        check(button(home, "area-logic").getAccessibleContext().getAccessibleName().contains("추천 학습")
                && button(home, "area-attention").getAccessibleContext().getAccessibleName().contains("추천 학습")
                && !button(home, "area-math").getAccessibleContext().getAccessibleName().contains("추천 학습"),
                "카드와 설명이 같은 백엔드 추천 사용");
        render(home, Path.of("build", "practice-recommendation-home.png"));

        var sparse = new ArrayList<AssessmentResult.AreaResult>();
        for (int i = 0; i < 6; i++) {
            LearningArea area = LearningArea.catalog().get(i);
            sparse.add(new AssessmentResult.AreaResult(area.id(), area.title(), 0, i == 0 ? 1 : 0, 0, 1, 0));
        }
        var insufficient = new AssessmentResult(sparse);
        check(insufficient.recommendedAreas().isEmpty()
                && insufficient.practiceTitles().equals("두 분야 이상에 답해 보세요")
                && insufficient.practiceText().contains("두 분야 이상에 답하면"), "한 분야만 응답하면 비교 안내 표시");
    }

    private static void checkResponsiveHome() {
        List<AssessmentResult.AreaResult> results = LearningArea.catalog().stream()
                .map(area -> new AssessmentResult.AreaResult(area.id(), area.title(), 0,
                        area.id().equals("memory") ? 0 : 2, 0, 1, 0)).toList();
        AssessmentResult result = new AssessmentResult(results);
        HomePanel home = new HomePanel(new StudentProfile("test-user", "긴이름가나다라마바사아자차카타파하", 9,
                "선택 안 함", "곰"), result);
        check(result.recommendedAreas().isEmpty()
                && result.practiceTitles().equals("좋아하는 분야부터 도전해요"),
                "미응답을 제외하고 응답한 모든 분야가 0점이면 약점 추천 보류");
        check(!button(home, "area-math").getAccessibleContext().getAccessibleName().contains("추천 학습")
                && !button(home, "area-memory").getAccessibleContext().getAccessibleName().contains("추천 학습"),
                "동점이면 카드 추천 표시 보류");
        RadarChart chart = (RadarChart) named(home, "assessment-radar");
        check(chart.getAccessibleContext().getAccessibleDescription().contains("기억력 미응답")
                && chart.getAccessibleContext().getAccessibleDescription().contains("수학능력 0점"),
                "그래프에서 미응답과 0점 구분");
        for (int[] size : new int[][] {{550, 561}, {760, 650}, {1000, 700}, {1220, 940}}) {
            home.setSize(size[0], size[1]);
            layout(home);
            layout(home);
            for (Component component : descendants(home)) {
                if (component instanceof WrappingLabel label) {
                    check(label.getWidth() >= label.getPreferredSize().width
                            && label.getHeight() >= label.getPreferredSize().height,
                            "줄바꿈 글자 전체 표시 " + size[0] + ": " + label.getText()
                                    + " bounds=" + label.getSize() + " preferred=" + label.getPreferredSize());
                }
            }
            check(descendants(home).stream().noneMatch(c -> "start-game".equals(c.getName())), "하단 실행 버튼 없음 " + size[0]);
            writeImage(home, Path.of("build", "home-review-" + size[0] + ".png"));
            javax.swing.JScrollPane scroll = descendants(home).stream()
                    .filter(javax.swing.JScrollPane.class::isInstance).map(javax.swing.JScrollPane.class::cast)
                    .findFirst().orElseThrow();
            AbstractButton attention = button(home, "area-attention");
            attention.scrollRectToVisible(new java.awt.Rectangle(0, 0, attention.getWidth(), attention.getHeight()));
            check(attention.getVisibleRect().height == attention.getHeight(),
                    "아래쪽 분야 카드를 잘림 없이 스크롤해 확인 " + size[0]);
            writeImage(home, Path.of("build", "home-review-" + size[0] + "-cards.png"));
            scroll.getVerticalScrollBar().setValue(scroll.getVerticalScrollBar().getMaximum());
            writeImage(home, Path.of("build", "home-review-" + size[0] + "-scrolled.png"));
            scroll.getVerticalScrollBar().setValue(0);
        }
    }

    private static boolean hasLabel(Container parent, String text) {
        return descendants(parent).stream().filter(JLabel.class::isInstance).map(JLabel.class::cast)
                .anyMatch(label -> label.getText().equals(text)
                        || label.getText().equals(Ui.html("<html>" + Ui.escape(text) + "</html>")));
    }

    private static void render(HomePanel home, Path path) {
        home.setSize(home.getPreferredSize());
        layout(home);
        writeImage(home, path);
    }

    private static void writeImage(HomePanel home, Path path) {
        BufferedImage image = new BufferedImage(home.getWidth(), home.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            home.printAll(graphics);
            Files.createDirectories(path.getParent());
            ImageIO.write(image, "png", path.toFile());
        } catch (java.io.IOException error) {
            throw new IllegalStateException("화면 이미지 저장 실패", error);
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

    private static List<Component> descendants(Container parent) {
        List<Component> result = new ArrayList<>();
        for (Component child : parent.getComponents()) {
            result.add(child);
            if (child instanceof Container container) {
                result.addAll(descendants(container));
            }
        }
        return result;
    }

    private static void check(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
        checks++;
        System.out.println("PASS: " + label);
    }

    private static double distance(Polygon polygon, int first, int second) {
        return Math.hypot(polygon.xpoints[first] - polygon.xpoints[second],
                polygon.ypoints[first] - polygon.ypoints[second]);
    }
}
