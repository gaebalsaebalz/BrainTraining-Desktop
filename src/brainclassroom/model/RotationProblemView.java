package brainclassroom.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 회전 도형 판별 게임의 화면용 문제. 정답 번호와 반전 도형 정보는 포함하지 않는다.
 * 기준 도형과 선택지를 동시에 보여주며, 따로 숨기는 제시 단계는 없다.
 */
public final class RotationProblemView {
    private final String problemId;
    private final Difficulty difficulty;
    private final ShapeGrid baseShape;
    private final List<ShapeGrid> options;

    /**
     * @param problemId 비어 있지 않은 문제 ID. 답을 제출할 때 입력 식별자로 그대로 돌려보낸다.
     * @param difficulty 이 문제의 난이도
     * @param baseShape 기준 도형
     * @param options 선택지 도형 2개 이상. 화면의 보기 번호는 목록 순서대로 1부터 시작한다.
     * @throws IllegalArgumentException 필수 값이 없거나 선택지가 2개 미만인 경우
     */
    public RotationProblemView(String problemId, Difficulty difficulty, ShapeGrid baseShape,
            List<ShapeGrid> options) {
        if (problemId == null || problemId.trim().isEmpty()) {
            throw new IllegalArgumentException("problemId는 비어 있을 수 없습니다.");
        }
        if (difficulty == null || baseShape == null) {
            throw new IllegalArgumentException("difficulty와 baseShape는 null일 수 없습니다.");
        }
        if (options == null || options.size() < 2) {
            throw new IllegalArgumentException("options는 도형 2개 이상이어야 합니다.");
        }
        // List.of(...)처럼 contains(null)을 허용하지 않는 목록도 받을 수 있도록 요소를 직접 확인한다.
        for (ShapeGrid option : options) {
            if (option == null) {
                throw new IllegalArgumentException("options는 null을 포함할 수 없습니다.");
            }
        }
        this.problemId = problemId;
        this.difficulty = difficulty;
        this.baseShape = baseShape;
        this.options = Collections.unmodifiableList(new ArrayList<>(options));
    }

    public String getProblemId() {
        return problemId;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public ShapeGrid getBaseShape() {
        return baseShape;
    }

    /** 수정할 수 없는 목록을 반환한다. */
    public List<ShapeGrid> getOptions() {
        return options;
    }
}
