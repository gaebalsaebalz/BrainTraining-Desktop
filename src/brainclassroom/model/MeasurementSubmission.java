package brainclassroom.model;

import java.util.Objects;

/** 답안 제출 후 피드백과 갱신된 화면 상태를 한 번에 반환한다. */
public final class MeasurementSubmission {
    private final MeasurementView view;
    private final RotationJudgement judgement;

    public MeasurementSubmission(MeasurementView view, RotationJudgement judgement) {
        this.view = Objects.requireNonNull(view, "갱신된 진행 상태");
        this.judgement = Objects.requireNonNull(judgement, "판정 결과");
    }

    public MeasurementView getView() { return view; }
    /** 판정 후에만 제공하므로 정답 번호를 포함해도 다음 문제 정답이 노출되지는 않는다. */
    public RotationJudgement getJudgement() { return judgement; }
}
