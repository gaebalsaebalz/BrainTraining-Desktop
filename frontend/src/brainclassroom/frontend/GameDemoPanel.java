package brainclassroom.frontend;

/** 본 게임 실행기에서 만든 실제 학습 게임을 별도 세션으로 반복 재생한다. */
@SuppressWarnings("serial")
final class GameDemoPanel extends ActualGameplayPreview {
    GameDemoPanel(String areaId, String title) {
        this(areaId, title, PlayerMascotPanel.example());
    }

    GameDemoPanel(String areaId, String title, brainclassroom.onboarding.StudentProfile profile) {
        super("game-demo", title, () -> createPlayback(areaId, profile));
        setBackground(AssessmentTheme.forArea(areaId).surface());
        getAccessibleContext().setAccessibleDescription(LearningArea.catalog().stream()
                .filter(area -> area.id().equals(areaId)).findFirst().orElseThrow().trainingDescription()
                + " 실제 게임과 같은 패널 · 미리보기 기록은 저장하지 않음");
    }

    private static Playback createPlayback(String areaId, brainclassroom.onboarding.StudentProfile profile) {
        Playback[] selected = new Playback[1];
        new EmbeddedGameLauncher((id, title, game, start, stop) -> {
            var demo = ((brainclassroom.game.TrainingGamePanel) game).createDemoPlayback();
            selected[0] = new Playback(game, demo, elapsed -> { });
        }, () -> profile).launch(areaId);
        return selected[0];
    }
}
