# 백엔드 게임 계약 (1단계 계약 · 2단계 회전 도형 구현)

기준일: 2026-11-14 (1단계 계약 2026-11-10)
작성: 안성연
상태: 1단계 계약은 PR #8로 main에 반영했다. 2단계에서 회전 도형 판별의 출제·판정을 구현했다(4절의 "회전 도형 출제 규칙"). 기차 선로 건설은 3단계에서 구현한다.

[1단계 설계안](두뇌교실_백엔드_1단계_설계안.md) 6·7절, [GUI 호출 계약 초안](GUI_호출_계약_초안.md) 4·5절, [공통 개발규칙](백엔드_공통_개발규칙.md)을 기준으로 작성했다.

## 1. 우선 구현할 게임 쌍 제안

공간지각능력 영역의 한 쌍을 제안한다.

| 모드 | 게임 | `GameType` | 고정 게임 ID |
|---|---|---|---|
| 측정 | 회전 도형 판별 | `ROTATING_SHAPE` | `rotating-shape` |
| 훈련 | 기차 선로 건설 | `TRACK_BUILDING` | `track-building` |

두 게임 모두 격자와 회전을 다루므로 `GridPosition`, `Rotation`을 함께 사용한다. 측정 게임은 제시와 입력이 동시에 이루어져서, 기억력 게임처럼 제시시간을 따로 보정할 필요가 없다.

## 2. 담당 경계

설계안의 "게임 판정은 안성연, 공통 진행·시간·자동 난이도 처리는 한승우" 기준을 따른다.

| 이 계약에 포함한 것 (게임별 처리) | 포함하지 않은 것 (공통 진행·저장) |
|---|---|
| 게임 ID·영역·모드 | 회차 ID 발급, 사용자 연결 |
| 난이도별 문제·스테이지 데이터 | 제한 시간, 추가 시간, 경과·응답 시간 측정 |
| 화면용 데이터 (정답 제외) | 연속 정오답에 따른 난이도 자동 조절 |
| 게임별 입력의 형식 | 진행 상태, 종료 이유, 문항 수 한도 |
| 입력 검증, 정오답 판정, 오류 유형 | 시도·힌트 횟수, 재도전, 보상 |
| 훈련 스테이지의 성공 조건 | 결과 기록과 파일 저장·조회 |

`MeasurementConfig`, `MeasurementProgress`, `MeasurementResult`, `TrainingProgress`, `TrainingResult`에 해당하는 클래스는 공통 진행·저장 담당과 겹치지 않도록 이 계약에서 만들지 않았다. 처음 올린 `GameConfig`, `GameState`, `GameResult`와 회차형 서비스는 이 경계에 맞춰 삭제했다.

### 규칙을 한 번만 적용하는 위치

보너스 시간, 연속 정오답, 다음 난이도, 시도·힌트 횟수, 보상은 **공통 진행 서비스가 한 곳에서만 적용한다.** 게임 규칙 클래스는 판정 결과(`isCorrect()`, `isConnected()`)만 반환하고 이 값들을 계산하거나 보관하지 않는다.

```
GUI → 공통 진행 서비스 (회차·시간·난이도·횟수·보상·결과) → 게임 규칙 클래스 (출제·판정만)
                                   ↓
                              FileRepository
```

같은 제출이 두 번 반영되지 않도록 중복 제출과 순서가 어긋난 제출은 공통 진행 서비스가 회차 상태로 거부하고, 게임 규칙 클래스는 입력의 문제·스테이지 ID가 현재 대상과 같은지 확인한다(4절).

### 시간 기준

- 게임 계약의 클래스는 시간 값을 가지지 않는다. 제한 시간, 남은 시간, 응답 시간의 측정은 공통 진행 서비스가 한다.
- GUI는 남은 시간을 표시만 하고, 만료의 최종 판단은 백엔드가 한다. 표시용 타이머가 0이 되어도 GUI가 정오답이나 종료를 확정하지 않는다.
- 인지 게임의 시간은 [GUI 호출 계약 초안](GUI_호출_계약_초안.md)과 [공통 개발규칙](백엔드_공통_개발규칙.md)의 기준을 따르는 것을 제안한다. 단위는 **밀리초**(`remainingMillis`, `elapsedMillis`), **무제한은 -1**이다. 0은 시간 소진만을 뜻하며 무제한과 섞어 쓰지 않는다. 훈련처럼 제한이 없는 게임은 -1로 표현한다.
- 지식학습은 초 단위(`remainingSeconds`, 무제한 -1)이므로 인지 게임과 단위가 다르다. 단위 변환이 필요하면 필드 이름에 단위를 표시하고, 변환 위치는 한승우 님과 정한다.

## 3. 파일

데이터 클래스는 `src/brainclassroom/model/`에 있다. 필드는 `private final`이고 getter만 제공하며, 잘못된 값은 `IllegalArgumentException`으로 거부한다. 목록·맵·집합·배열은 복사본을 보관하고 수정할 수 없는 형태로 반환한다.

| 구분 | 파일 | 의미 |
|---|---|---|
| 공통 | `GameType` | 게임 종류. 고정 게임 ID·인지 영역·모드를 가진다 |
| 공통 | `GridPosition`, `Rotation` | 격자의 한 칸(행·열, 0부터), 시계 방향 회전 각도 |
| 측정 | `ShapeGrid` | 격자 칸으로 표현한 2차원 도형 |
| 측정 | `RotationProblem` | 정답을 포함한 문제. 백엔드 안에서만 사용한다 |
| 측정 | `RotationProblemView` | 화면용 문제. 문제 ID·난이도·기준 도형·선택지만 담는다 |
| 측정 | `RotationAnswer` | 입력: 제출 대상 문제 ID, 고른 보기 번호 (1부터) |
| 측정 | `RotationJudgement` | 판정: 정답 여부, 정답 번호, 반전 도형 오류 여부 |
| 훈련 | `TrackPieceType`, `TrackPlacement` | 선로 조각의 모양, 조각 하나의 위치와 방향 |
| 훈련 | `TrackStage` | 스테이지: 고정 스테이지 ID, 격자 크기, 출발역·도착역, 장애물, 사용 가능한 조각 수 |
| 훈련 | `TrackAnswer` | 입력: 제출 대상 스테이지 ID, 놓은 선로 조각 전체 |
| 훈련 | `TrackJudgement` | 판정: 연결 여부와 선로가 끊긴 칸 |

게임 규칙 클래스는 `src/brainclassroom/service/`에 있다. 내부 상태가 없고, 같은 입력에는 같은 결과를 반환한다.

| 클래스 | 메서드 | 입력 → 반환 |
|---|---|---|
| `RotatingShapeGame` | `getGameType()` | → `GameType.ROTATING_SHAPE` |
| | `createProblem(difficulty)` | `Difficulty` → `RotationProblem` |
| | `judge(problem, answer)` | `RotationProblem`, `RotationAnswer` → `RotationJudgement` |
| `TrackBuildingGame` | `getGameType()` | → `GameType.TRACK_BUILDING` |
| | `getStageIds(difficulty)` | `Difficulty` → `List<String>`, 없으면 빈 목록 |
| | `findStage(stageId)` | `String` → `Optional<TrackStage>`, 없으면 빈 Optional |
| | `judge(stage, answer)` | `TrackStage`, `TrackAnswer` → `TrackJudgement` |

**회전 도형 판별은 2단계에서 `createProblem`·`judge`를 구현했고, seed를 받는 `createProblem(difficulty, seed)`를 추가했다.** 기차 선로 건설은 `getGameType()`을 제외한 메서드가 입력을 검증한 뒤 `UnsupportedOperationException("미구현: 3단계에서 구현")`을 던진다. null이나 가짜 성공 값을 반환하지 않는다.

## 4. 입력·판정 계약

### 회전 도형 판별

- 보기 번호는 지식학습의 객관식과 같이 **1부터** 시작하며, `RotationProblemView.getOptions()`의 순서와 같다.
- 화면에는 `RotationProblem.toView()`만 전달한다. 정답 번호와 반전 도형 번호는 화면용 데이터에 없다.
- 화면은 `RotationProblemView.getProblemId()`를 보관했다가 `RotationAnswer`의 `problemId`로 그대로 전달한다. 어느 문제의 답인지 입력이 스스로 밝히므로, 다음 문제로 넘어간 뒤 지연되어 도착한 이전 문제의 제출을 구분할 수 있다.
- `judge`는 입력의 문제 ID가 현재 문제와 다르면 `IllegalArgumentException`으로 거부하며, 다른 문제의 답으로 판정하지 않는다. 같은 문제를 다시 제출하는 것을 거부하는 일은 회차 상태를 가진 공통 진행 서비스가 `IllegalStateException`으로 처리한다.

| 입력 | 결과 |
|---|---|
| 정답 번호를 고름 | `correct=true`, `mirrorError=false` |
| 좌우 반전 도형의 번호를 고름 | `correct=false`, `mirrorError=true` |
| 그 밖의 오답 번호를 고름 | `correct=false`, `mirrorError=false` |
| 번호가 1 미만 | `RotationAnswer` 생성 시 `IllegalArgumentException` |
| 번호가 선택지 개수를 넘음 | `judge`에서 `IllegalArgumentException` |
| 문제 ID가 비었음 | `RotationAnswer` 생성 시 `IllegalArgumentException` |
| 문제 ID가 현재 문제와 다름 | `judge`에서 `IllegalArgumentException` |
| `problem` 또는 `answer`가 null | `judge`에서 `IllegalArgumentException` |

### 회전 도형 출제 규칙 (2단계 구현)

- **도형**: 칸들이 변으로 이어진 2차원 도형이다. 모든 도형은 빈 가장자리 행·열 없이 잘라서 전달하므로, 화면은 `ShapeGrid`의 크기대로 그리면 된다.
- **정답**: 기준 도형을 그 단계에서 허용한 각도(아래 표)만큼 시계 방향으로 돌린 모양이다. 돌려도 기준 도형과 똑같아 보이는 회전은 정답으로 쓰지 않는다.
- **반전 오답** (기획안대로 4단계부터): 기준 도형을 좌우 반전한 뒤 돌린 모양이다. 이 단계에서는 반전해도 회전으로 겹치는 대칭 도형을 기준 도형으로 쓰지 않으므로, 반전 오답은 항상 정답과 다른 모양이다. 이 보기의 번호가 `getMirroredOptionNumbers()`에 들어간다.
- **모양 오답**: 기준 도형에서 칸 하나를 떼어 다른 자리에 붙인 모양이다. 돌려도 반전해도 기준 도형과 겹치지 않는 것만 쓴다.
- **보기**: 같은 모양의 보기는 없으며, 정답의 위치는 무작위이다.

| 난이도 | 기획안 | 칸 수 | 최대 가로·세로 | 정답 회전 | 보기 수 | 반전 오답 | 모양 오답 |
|---|---|---|---|---|---|---|---|
| LEVEL_1 | 단순한 2차원 도형 | 4 | 3 | 90·180·270 | 3 | 0 | 2 |
| LEVEL_2 | 90도·180도 회전 | 5 | 3 | 90·180 | 4 | 0 | 3 |
| LEVEL_3 | 여러 조각으로 구성된 도형 | 6 | 4 | 90·180·270 | 4 | 0 | 3 |
| LEVEL_4 | 회전 및 반전 도형 구분 | 7 | 4 | 90·180·270 | 4 | 1 | 2 |
| LEVEL_5 | 복잡한 입체 형태 (2차원으로 대체) | 8 | 4 | 90·180·270 | 4 | 3 | 0 |

공통 측정 서비스는 2연속 정답마다 난이도를 올리므로, 측정 중에 LEVEL_5까지 출제될 수 있다. 따라서 다섯 단계를 모두 구현했다.

### 문제 ID와 재현

- 형식: `rot-v1-L{난이도 번호}-{seed 16진수 16자리}` (예: `rot-v1-L2-9f3a6c01b47e2d58`). `v1`은 생성 규칙 버전이며 `RotatingShapeGame.RULE_VERSION`(`rotating-shape-v1`)과 맞춘다.
- `createProblem(difficulty)`는 64비트 난수 seed를 새로 정해서 `createProblem(difficulty, seed)`를 호출한다. 게임 객체의 상태는 바꾸지 않는다.
- 같은 생성 규칙 버전에서 난이도와 seed가 같으면 항상 같은 문제(ID, 도형, 보기 순서, 정답)가 만들어진다. 따라서 저장한 문제 ID만으로 같은 문제를 다시 만들 수 있다. 생성 규칙을 바꾸면 버전을 올려서 이전 ID와 구분한다.
- 한 회차(최대 15문항)에서 같은 ID가 나올 확률은 10^-17보다 작다. 회차 안의 중복을 최종적으로 막는 일은 회차 상태를 가진 공통 진행 서비스가 담당한다.
- 반전 도형을 골라 틀린 문항은 공통 진행 서비스가 `errorType = "MIRROR_ERROR"`로 기록한다. 반전 오답은 4단계부터 나오므로 이 기록도 4단계부터 생긴다.

### 기차 선로 건설

- 성공 조건은 출발역에서 도착역까지 선로가 끊기지 않고 이어지는 것이다. 시간 제한은 없다.
- `TrackStage`에는 숨겨야 하는 정답이 없으므로 화면에도 그대로 전달한다.
- 화면은 `TrackStage.getStageId()`를 보관했다가 `TrackAnswer`의 `stageId`로 그대로 전달한다.
- **같은 스테이지는 실패한 뒤 다시 제출할 수 있다.** 이미 끝난 스테이지의 스테이지 ID로 지연되어 도착한 제출은 현재 스테이지의 답으로 판정하지 않고, `judge`가 `IllegalArgumentException`으로 거부한다. 완료한 스테이지의 반복 완료 요청은 공통 진행 서비스가 같은 결과로 처리한다.
- 조각의 방향은 `Rotation.DEG_0` 기준으로 `STRAIGHT`가 왼쪽-오른쪽을, `CURVE`가 위쪽-오른쪽을 잇는다.

| 입력 | 결과 |
|---|---|
| 출발역과 도착역이 이어지는 배치 | `connected=true`, 끊긴 칸 없음 |
| 이어지지 않는 배치 (조각을 놓지 않은 경우 포함) | `connected=false`, 알 수 있으면 끊긴 칸 포함 |
| 같은 칸에 조각을 두 개 놓음 | `TrackAnswer` 생성 시 `IllegalArgumentException` |
| 조각이 격자 밖·장애물·역 위에 있거나 개수 한도를 넘음 | `judge`에서 `IllegalArgumentException` (3단계 구현) |
| 스테이지 ID가 비었음 | `TrackAnswer` 생성 시 `IllegalArgumentException` |
| 스테이지 ID가 현재 스테이지와 다름 | `judge`에서 `IllegalArgumentException` |
| `stage` 또는 `answer`가 null | `judge`에서 `IllegalArgumentException` |

두 게임 모두 정상적인 오답과 훈련 실패는 예외가 아니라 판정 결과로 전달한다.

## 5. 제시·입력 단계

두 게임 모두 제시와 입력이 한 단계에서 이루어진다. 문제나 스테이지를 표시한 직후부터 입력을 받으며, 자극을 숨기는 전환은 없다. 판정 결과를 보여주는 피드백 단계의 표시 여부와 시간은 공통 진행·프론트와 정한다. 단계 구분이 한 가지뿐이어서 phase enum은 만들지 않았다.

## 6. 공통 진행 서비스와의 연결 예시

아래는 공통 진행 서비스가 게임 규칙을 호출하는 순서의 예시다. 공통 서비스의 이름과 서명은 한승우·정명권과 정한다.

```java
// 측정: GUI의 "측정 시작" → 공통 서비스 내부
RotatingShapeGame game = new RotatingShapeGame();
RotationProblem problem = game.createProblem(currentDifficulty);   // 백엔드가 보관
RotationProblemView view = problem.toView();                       // 화면에 전달

// GUI의 "입력 제출(sessionId, problemId, 보기 번호)" → 공통 서비스 내부
RotationJudgement judgement = game.judge(problem, new RotationAnswer(problemId, selectedNumber));
// 공통 서비스: judgement.isCorrect()로 추가 시간·연속 정오답·난이도를 한 번만 반영

// 훈련: GUI의 "훈련 시작(userId, gameId, stageId)" → 공통 서비스 내부
TrackBuildingGame track = new TrackBuildingGame();
TrackStage stage = track.findStage(stageId).orElseThrow(
        () -> new IllegalArgumentException("없는 스테이지 ID"));
TrackJudgement result = track.judge(stage, new TrackAnswer(stageId, placements));
// 공통 서비스: result.isConnected()로 시도 횟수·완료·보상을 처리
```

`PracticeService`의 `startMeasurement(userId, area, difficulty, totalSteps, timeLimitSeconds)`는 게임 ID를 받지 않는다. 한 영역에 측정 게임이 하나뿐인 동안은 `GameType.getArea()`로 연결할 수 있지만, GUI 계약의 `startMeasurement(userId, gameId)`와 맞추려면 게임 ID를 받는 방식으로 조정이 필요하다.

### 종료·결과 저장과의 연결

회차의 시작·종료 시각, 종료 이유(시간 만료·문항 완료·취소), 정답·오답 수, 응답 시간 요약은 [설계안](두뇌교실_백엔드_1단계_설계안.md) 6절의 `MeasurementResult`와 훈련 결과가 담는 항목이며, 게임 계약의 클래스가 담지 않는다. 게임 계약이 공통 진행·저장에 제공하는 것은 다음과 같다.

| 제공하는 값 | 연결 방법 |
|---|---|
| 측정 문항 기록: 정오답, 오류 유형(`isMirrorError()`), 출제 당시 난이도 | `sessionId`와 `RotationProblem.getProblemId()`로 문항을 구분한다 |
| 훈련 스테이지 기록: 연결 성공 여부, 끊긴 칸 | `sessionId`와 `TrackStage.getStageId()`로 스테이지를 구분한다 |
| 게임 종류 | `GameType.getGameId()`의 고정 문자열을 기록한다. `ordinal()`은 저장하지 않는다 |

공통 진행·저장 담당(한승우 님·이도하 님)과 정할 항목은 다음과 같다. 아래는 제안이다.

- **완료와 반복 요청**: 반복된 완료 요청은 같은 결과를 반환하고 중복 저장과 보상 지급을 막는다([공통 개발규칙](백엔드_공통_개발규칙.md) 5절). 회차를 시작한 서비스가 이 정책을 구현하며, 게임 규칙 클래스는 회차를 알지 못한다.
- **저장 성공과의 구분**: `COMPLETED` 결과를 반환하는 것은 풀이가 끝났다는 뜻이며 파일 저장의 성공을 뜻하지 않는다. 저장에 실패하면 결과와 재시도 데이터를 유지하고, 같은 완료 요청을 다시 보내면 같은 결과를 얻는다.
- **훈련의 횟수**: 선로 게임은 재시도를 허용하므로 제출한 시도 수와 완료한 스테이지 수를 구분해서 기록하는 것을 제안한다. 최대 문항 수 한도는 측정에만 적용하고, 훈련은 스테이지 순서로 진행한다.

## 7. 난이도 구성 (기획안 기준)

회전 도형 판별은 2단계에서 4절의 "회전 도형 출제 규칙"으로 구현했다. 아래 기획안을 따른다. 다만 5단계의 입체 형태는 `ShapeGrid`가 2차원만 표현하므로 2차원 도형 8칸과 반전 오답 3개로 대신했다(8절에서 확인). 기차 선로 건설은 3단계에서 구현한다.

| 단계 | 회전 도형 판별 | 기차 선로 건설 (제안) |
|---|---|---|
| 1 | 단순한 2차원 도형 | 장애물 없는 작은 격자 |
| 2 | 90도·180도 회전 | 곡선 조각이 필요한 경로 |
| 3 | 여러 조각으로 구성된 도형 | 장애물 추가 |
| 4 | 회전 및 반전 도형 구분 | 사용할 수 있는 선로 수 제한 |
| 5 | 복잡한 입체 형태의 방향 판별 | 여러 개의 도착역 |

선로 건설의 단계별 구성은 기획안의 "장애물, 제한된 선로 수, 여러 개의 도착역"을 순서대로 배치한 제안이다.

## 8. 함께 결정할 사항

- **첫 게임 쌍 확정**: 이 제안을 팀에서 확정해야 한다.
- **공통 측정·훈련 서비스의 서명** (한승우·정명권): 게임 규칙을 호출할 위치와 `startMeasurement`의 게임 ID 전달 방식.
- **기록에 넘길 게임별 지표** (이도하·한승우): 문항 기록에는 `RotationJudgement.isMirrorError()`를 오류 유형으로, 결과에는 반전 도형 오류 횟수를 게임별 지표로 넘기는 것을 제안한다. 훈련은 스테이지 ID와 성공 여부를 넘긴다.
- **문제 ID 규칙**: 2단계에서 실행 중 생성과 `rot-v1-L{번호}-{seed}` 형식을 제안·구현했다(4절). 팀 확정이 필요하다. 재평가는 새 seed로 출제하므로 이전 회차와 같은 문제가 나올 가능성은 매우 낮다.
- **스테이지 데이터의 위치**: 코드에 넣을지 `data/` 아래 파일로 둘지 이도하와 정한다.
- **난이도 5단계의 입체 도형**: `ShapeGrid`는 2차원 도형만 표현한다. 2단계 구현은 2차원 8칸 도형과 반전 오답 3개로 대신했다. 이대로 둘지, 입체 표현을 새로 정할지 팀 확인이 필요하다.
- **난이도 5단계의 여러 도착역**: `TrackStage`는 도착역을 하나만 가진다. 필요해지면 확장한다.
- **힌트**: 선로 게임의 힌트 내용과 제공 방식은 정하지 않았다. 현재는 실패 시 끊긴 칸만 제공한다.
- **시간 단위와 무제한 표현**: 3절의 "시간 기준"에서 제안한 밀리초·-1과 지식학습의 초 단위의 변환 위치를 한승우 님과 정한다.
- **회차 완료·재요청 정책과 훈련 횟수**: 6절의 "종료·결과 저장과의 연결"의 제안을 한승우 님·이도하 님과 확정한다.

## 9. 컴파일·검사

[개발환경 및 빌드·실행](개발환경_및_빌드실행.md)의 명령을 사용한다. 전체 컴파일에 성공한 뒤 아래 명령으로 게임 계약 검사를 실행한다.

```powershell
java '-Dfile.encoding=UTF-8' -cp build/manual brainclassroom.model.GameContractCheck
```

`GameContractCheck`는 정상 값, 잘못된 값의 거부, 원본을 바꿔도 내용이 변하지 않는지, 화면용 문제의 내용, 게임 규칙 메서드의 입력 검증, 회전 도형의 판정, 선로 게임의 미구현 예외를 확인한다. 회전 도형은 난이도마다 seed 300개로 문제를 만들어, 게임 코드와 따로 작성한 회전·반전 계산으로 정답·반전 오답·모양 오답, 보기 중복, 빈 가장자리, 같은 seed의 재현, 문제 ID 형식, 판정 결과를 확인한다. 또한 `List.of()`·`Set.of()`·`Map.of()`처럼 `contains(null)`을 허용하지 않는 불변 컬렉션이 정상 입력이면 받아들여지고, null 요소는 `IllegalArgumentException`으로 거부되는지 확인한다. 지나간 문제·스테이지의 지연된 제출 거부도 확인한다.

GitHub Actions의 `practice-contract-check.yml`이 `GameContractCheck`도 컴파일·실행하도록 추가했다.

실제 확인 결과(2단계): `javac 26.0.1`의 `--release 21 -Xlint:all -Werror -encoding UTF-8`로 `src`·`checks`의 Java 전체를 컴파일했고, Java 26 런타임에서 `GameContractCheck OK: 123 checks`, `UserCheck`, `PracticeContractCheck OK: 44 checks`를 확인했다. JDK 21 런타임에서 직접 실행한 검증은 아니며, GitHub Actions의 실행 결과는 PR에서 확인한다.
