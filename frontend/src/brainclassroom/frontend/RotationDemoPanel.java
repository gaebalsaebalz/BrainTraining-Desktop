package brainclassroom.frontend;

import brainclassroom.model.MeasurementConfig;
import brainclassroom.service.MeasurementService;
import brainclassroom.service.RotatingShapeGame;
import brainclassroom.onboarding.StudentProfile;
import java.time.Clock;

/** 기존 회전 도형 측정의 실제 화면. 시작 테스트 공간 게임과 구분한다. */
@SuppressWarnings("serial")
final class RotationDemoPanel extends ActualGameplayPreview {
    RotationDemoPanel(StudentProfile profile) {
        super("rotation-demo", "회전 도형 측정", () -> {
            long[] elapsed = {0};
            brainclassroom.model.RotationProblem[] current = {null};
            var rules = new RotatingShapeGame() {
                private long seed = 20261115L;
                @Override public brainclassroom.model.RotationProblem createProblem(brainclassroom.model.Difficulty difficulty) {
                    current[0] = super.createProblem(difficulty, seed++);
                    return current[0];
                }
            };
            var service = new MeasurementService(rules, null,
                    Clock.systemUTC(), () -> elapsed[0], MeasurementConfig.proposedDefaults());
            var panel = new SpatialMeasurementPanel(service, "preview", profile.name(), () -> { });
            panel.setPlayer(profile); panel.start();
            return new Playback(panel, panel.previewPlayback(() -> current[0].getCorrectOptionNumber()),
                    nanos -> { elapsed[0] = nanos; panel.refresh(); });
        });
    }
}
