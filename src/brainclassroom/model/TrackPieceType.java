package brainclassroom.model;

/**
 * 선로 조각의 모양. 놓인 방향은 Rotation으로 따로 표현한다.
 * DEG_0 기준으로 STRAIGHT는 왼쪽-오른쪽을, CURVE는 위쪽-오른쪽을 잇는다.
 */
public enum TrackPieceType {
    STRAIGHT,  // 직선
    CURVE      // 곡선
}
