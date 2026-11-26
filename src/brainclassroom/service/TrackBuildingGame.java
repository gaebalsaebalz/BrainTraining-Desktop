package brainclassroom.service;

import brainclassroom.model.Difficulty;
import brainclassroom.model.GameType;
import brainclassroom.model.TrackAnswer;
import brainclassroom.model.TrackJudgement;
import brainclassroom.model.TrackStage;
import java.util.List;
import java.util.Optional;

/**
 * 기차 선로 건설(공간지각 훈련) 게임의 규칙. 스테이지 제공과 선로 연결 판정만 담당한다.
 * 회차, 시도·힌트 횟수, 재도전, 보상, 결과 저장은 공통 진행 서비스가 처리하며
 * 그 서비스가 이 클래스의 메서드를 호출한다. GUI는 이 클래스를 직접 호출하지 않는다.
 *
 * [1단계 계약 / 미구현] 스테이지 데이터와 판정은 3단계에서 구현한다.
 */
public class TrackBuildingGame {
    /** 이 규칙이 담당하는 게임 종류. */
    public GameType getGameType() {
        return GameType.TRACK_BUILDING;
    }

    /**
     * 3단계 계약: 주어진 난이도의 스테이지 ID를 진행 순서대로 반환한다. 없으면 빈 목록을 반환한다.
     *
     * @param difficulty 조회할 난이도
     * @return 스테이지 ID 목록 (3단계 구현 예정)
     * @throws IllegalArgumentException difficulty가 null인 경우
     * @throws UnsupportedOperationException 현재 초안에서 호출하는 경우
     */
    public List<String> getStageIds(Difficulty difficulty) {
        if (difficulty == null) {
            throw new IllegalArgumentException("difficulty는 null일 수 없습니다.");
        }
        throw new UnsupportedOperationException("미구현: 3단계에서 구현");
    }

    /**
     * 3단계 계약: 스테이지 ID로 스테이지를 조회한다. 없는 ID이면 빈 Optional을 반환한다.
     *
     * @param stageId 비어 있지 않은 스테이지 ID
     * @return 스테이지 또는 빈 Optional (3단계 구현 예정)
     * @throws IllegalArgumentException stageId가 null이거나 비어 있는 경우
     * @throws UnsupportedOperationException 현재 초안에서 호출하는 경우
     */
    public Optional<TrackStage> findStage(String stageId) {
        if (stageId == null || stageId.trim().isEmpty()) {
            throw new IllegalArgumentException("stageId는 비어 있을 수 없습니다.");
        }
        throw new UnsupportedOperationException("미구현: 3단계에서 구현");
    }

    /**
     * 3단계 계약: 제출한 배치로 출발역과 도착역이 이어지는지 판정한다.
     * 내부 상태를 바꾸지 않으며, 같은 입력에는 항상 같은 결과를 반환한다.
     * 이어지지 않은 배치는 예외가 아니라 판정 결과로 전달하며, 같은 스테이지에 다시 제출할 수 있다.
     *
     * 이 메서드는 시도 횟수, 힌트, 완료 처리, 보상을 다루지 않는다. 그 값은 공통 진행 서비스가
     * 반환된 {@code isConnected()}를 받아서 한 번만 적용한다. 이미 완료한 스테이지에 대한 제출을
     * 새 스테이지에 반영하지 않는 일도 회차 상태를 가진 공통 진행 서비스가 처리하며,
     * 이 메서드는 스테이지 ID가 맞는지만 확인한다.
     *
     * @param stage findStage가 반환한 스테이지 (현재 화면에 표시된 스테이지)
     * @param answer 사용자가 놓은 선로 조각 전체. stageId가 stage의 스테이지 ID와 같아야 한다.
     * @return 연결 여부와 선로가 끊긴 칸 (3단계 구현 예정)
     * @throws IllegalArgumentException 값이 null이거나, 답안의 스테이지 ID가 스테이지와 다르거나
     *                                  (이미 끝난 스테이지에 대한 지연된 제출 포함), 조각이 격자 밖·장애물·역 위에 있거나,
     *                                  사용할 수 있는 개수보다 많이 놓은 경우 (조각 조건 검사는 3단계 구현 예정)
     * @throws UnsupportedOperationException 현재 초안에서 호출하는 경우
     */
    public TrackJudgement judge(TrackStage stage, TrackAnswer answer) {
        if (stage == null || answer == null) {
            throw new IllegalArgumentException("stage와 answer는 null일 수 없습니다.");
        }
        if (!answer.getStageId().equals(stage.getStageId())) {
            throw new IllegalArgumentException("답안의 스테이지 ID가 현재 스테이지와 다릅니다.");
        }
        throw new UnsupportedOperationException("미구현: 3단계에서 구현");
    }
}
