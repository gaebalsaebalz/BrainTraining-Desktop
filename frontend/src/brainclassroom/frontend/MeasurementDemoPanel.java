package brainclassroom.frontend;

import brainclassroom.onboarding.StudentProfile;

/** 테스트 때 플레이한 동일한 여섯 문제 화면을 기록과 분리해 보여 준다. */
@SuppressWarnings("serial")
final class MeasurementDemoPanel extends ActualGameplayPreview {
    MeasurementDemoPanel(LearningArea area) { this(area, PlayerMascotPanel.example()); }

    MeasurementDemoPanel(LearningArea area, StudentProfile profile) {
        super("measurement-demo", area.measurementGame(), () -> {
            long[] elapsed = {0};
            var panel = OnboardingPanel.measurementPreview(area.id(), () -> elapsed[0], profile);
            return new Playback(panel, panel.previewPlayback(), nanos -> { elapsed[0] = nanos; panel.refreshPhase(); });
        });
        getAccessibleContext().setAccessibleDescription(area.measurementDescription()
                + " 실제 게임과 같은 패널 · 미리보기 기록은 저장하지 않음");
    }
}
