# 두뇌 성장 교실의 프론트엔드와 12개 게임 규칙

두뇌 성장 교실은 Java Swing/AWT로 만든 단일 창 데스크톱 프로그램이다. 여섯 인지 분야마다 **30초 테스트 한 가지와 60초 학습 게임 한 가지**가 있다. 예를 들어 기억력 테스트에서는 잠깐 본 숫자를 **같은 순서**로 입력하고, 기억력 학습 게임에서는 차례로 본 아이콘을 **거꾸로** 입력한다.

## 1. 한 창에서 화면이 바뀌는 과정

처음 등록하는 학원생은 **학원생 칸 선택 → 이름·프로필·아바타 설정 → 6개 분야 시작 테스트 → 육각형 결과 그래프 → 나의 교실** 순서로 이동한다. 이미 등록된 학원생은 자신의 칸을 선택해 교실로 들어간다. 그래프에서는 이번 회차의 분야별 최종점수를 비교하며, 가장 높은 분야의 점수가 바깥 꼭짓점에 닿는다.

교실에서는 학습 게임의 설명과 미리보기를 확인하고, 시작 테스트도 한 분야씩 다시 할 수 있다.

### 화면과 입력의 역할

| 역할 | 실제 클래스·메서드 예시 | 프로그램에서 맡는 일 |
| --- | --- | --- |
| 창과 화면 구성 | [FrontendApp](../src/brainclassroom/frontend/FrontendApp.java), `JFrame`, `JPanel` | Swing의 최상위 창인 `JFrame` 안에서 메뉴·테스트·게임 패널을 전환한다. `JButton`과 `JLabel`은 선택지와 안내 문구에 쓰인다. |
| 마우스 입력 처리 | Swing의 `addActionListener(...)`, `addMouseListener(...)` | 버튼을 쓰는 화면은 클릭한 버튼에 연결된 동작으로 선택값을 얻는다. 게임판에 직접 그린 대상을 고르는 화면은 마우스 이벤트의 좌표로 선택한 대상을 찾는다. 두 경우 모두 화면이 입력을 문제에서 쓸 값으로 바꾼다. |
| 게임판 그리기 | [TrainingGamePanel](../src/brainclassroom/game/TrainingGamePanel.java)의 `applyAssessmentTheme(...)`, Swing의 `paintComponent(Graphics)`, `repaint()` | 여섯 학습 게임은 같은 틀에 안내 영역과 게임판을 배치한다. 게임판을 직접 그릴 때는 현재 상태에 맞춰 도형이나 선로를 그리고, 상태가 바뀌면 다시 그리기를 요청한다. |

화면을 떠날 때는 `stopFlow()`에서 현재 게임의 `stopGame()`을 호출해 타이머를 정리한다. 화면 입력과 그리기는 Swing의 이벤트 디스패치 스레드(EDT)에서 처리하고, 카운트다운과 애니메이션에는 `javax.swing.Timer`를 사용한다. [학습 게임 공통 패널](../src/brainclassroom/game/TrainingGamePanel.java) · [학습 화면 전환 구현](../src/brainclassroom/frontend/TrainingGameFlowPanel.java)

버튼은 공통 클래스 `ClickFeedback.Button`을 통해, 직접 그린 게임판의 클릭 영역은 `ClickFeedback.Regions`를 통해 빨간 모서리로 반응한다. [마우스 피드백 구현](../src/brainclassroom/game/ClickFeedback.java) **둘둘 덧샘**에서는 첫 번째로 고른 묶음의 빨간 모서리를 유지해 어떤 묶음과 짝을 지을지 알 수 있게 한다. [공통 UI 규칙](UI_INTERACTION_RULES.md)

## 2. 시작 테스트 6종

### 문제 생성부터 화면 표시까지

1. **분야별 문제를 만든다.** [StarterAssessmentService.java](../src/brainclassroom/onboarding/StarterAssessmentService.java)의 `startArea(...)`가 첫 문제를 요청한다. `generateTask()`는 누적 정답 수로 난이도를 정하고, 현재 분야의 출제 메서드(예: `mathTask(...)`, `memoryTask(...)`)를 호출한다. 질문, 그림이나 숫자, 보기, 채점에 필요한 정답 정보가 한 문제를 나타내는 `Task`에 담긴다.
2. **현재 보여줄 내용을 꺼낸다.** [OnboardingPanel.java](../src/brainclassroom/frontend/OnboardingPanel.java)의 `showQuestion()`이 서비스의 `current()`를 호출한다. 서비스는 현재 문제에서 화면에 필요한 내용만 골라 `QuestionView`로 돌려준다. 예를 들어 순간 기억에서는 외우는 동안에만 숫자열을 담고, 입력 단계에는 기억해야 할 자릿수를 전달한다.
3. **문제 유형에 맞는 화면을 표시한다.** 같은 `showQuestion()`이 `QuestionView`를 읽어 패널을 배치한다. 일반적인 그림 문제에는 [QuestionVisualPanel.java](../src/brainclassroom/frontend/QuestionVisualPanel.java)과 보기 버튼을, 목표 그림 찾기에는 [ShapeSearchPanel.java](../src/brainclassroom/frontend/ShapeSearchPanel.java)을, 순간 기억에는 [MemoryKeypadPanel.java](../src/brainclassroom/frontend/MemoryKeypadPanel.java)을 사용한다.

### 답안 입력부터 다음 문제까지

1. **답안을 제출한다.** [OnboardingPanel.java](../src/brainclassroom/frontend/OnboardingPanel.java)의 `submitChoices(...)`는 필요한 선택 수가 차면 현재 문제 ID와 보기 번호를 서비스에 전달한다. 한 보기는 `submit(...)`, 두 묶음은 `submitPair(...)`로 보낸다. 순간 기억에서는 마지막 숫자를 입력하면 `submitSequence(...)`로 전체 숫자열을 보낸다.
2. **현재 문제의 정답과 비교한다.** [StarterAssessmentService.java](../src/brainclassroom/onboarding/StarterAssessmentService.java)는 분야 시간과 문제 ID를 확인한다. 한 보기 문제는 정답 번호와 비교하고, 두 묶음 문제는 선택한 순서와 관계없이 두 번호가 모두 맞는지 확인한다. 숫자열은 자릿수와 순서까지 비교한다.
3. **점수를 반영하고 다음 문제를 만든다.** 같은 파일의 `finish(...)`가 응답시간과 정오를 기록하고 시도 수를 늘린다. `scoreAnswer(...)`로 계산한 점수를 분야 점수에 더하고, 정답이면 정답 수도 늘린다. 그런 다음 `generateTask()`가 갱신된 정답 수에 맞춰 다음 문제를 만든다.
4. **다음 화면을 연다.** `OnboardingPanel.java`의 `advanceAfterSubmission(...)`이 `showQuestion()`으로 새 문제를 표시한다. 제출 시점에 이미 분야 시간이 끝났다면 해당 답은 점수에 포함되지 않고 분야 결과 확인 화면으로 넘어간다.

### 분야별 규칙과 점수

각 분야는 **30초** 동안 진행한다. 1·2단계에서 현재 단계의 정답을 두 개 누적하면 승급한다. 오답 뒤에도 승급까지 쌓은 정답 수는 유지되며, 3단계에 도달하면 시간이 끝날 때까지 같은 단계의 새 문제를 푼다.

| 분야 · 게임 | 조작과 정답 조건 | 1 → 2 → 3단계 설정 |
| --- | --- | --- |
| 수학 · **둘둘 덧샘** | 위쪽 그림의 개수를 센 뒤, 네 보기 중 합이 그 수가 되는 두 묶음을 고른다. 첫 묶음을 다시 누르면 취소되고, 두 번째 묶음을 고르면 판정한다. 정답 조합은 하나이며 다음 문제에서 선택이 초기화된다. | 목표 개수 **3 ~ 8 → 6 ~ 11 → 12 ~ 20** |
| 논리추론 · **저울 추리** | 기울어진 저울들을 비교해 세 종류 중 **한 개의 무게가 가장 무거운 물체**를 고른다. 같은 물체가 한 접시에 여러 개 올라갈 수 있다. | 저울 **2 → 3 → 4개**. 처음에는 1개 대 1개를 비교한다. 2단계에 2개 대 2개, 3단계에 3개 대 2개 저울이 추가된다. |
| 공간지각 · **회전 도형 판별** | 기준 그림을 지시한 각도만큼 오른쪽으로 돌렸을 때의 모습을 세 보기 중 고른다. 기준 그림의 처음 방향부터 회전한다. | ① 정삼각형·사각형, 90°·180° ② 별·반원과 270° 추가 ③ 곰인형·집·자동차·초승달, 90°·180°·270° |
| 기억 · **순간 기억** | 서로 다른 숫자를 **2초** 동안 본다. 숫자가 가려지면 키패드에 본 순서대로 입력한다. 마지막 자리에서 전체 순서를 채점한다. | 기억할 숫자 **3 → 5 → 7자리**. 제시 시간은 모두 2초다. |
| 주의집중 · **목표 그림 찾기** | 위쪽 판을 살피고, 아래 세 보기 중 판에 실제로 나온 색과 모양의 조합을 고른다. 두 오답 보기는 판에 없다. | 판에 놓이는 도형 **3 ~ 5 → 6 ~ 8 → 9 ~ 11개** |
| 사고전환 · **바뀌는 규칙** | 첫 문제는 색을 묻고 이후 색과 모양 질문이 번갈아 나온다. 매번 질문을 읽고 예시 도형의 해당 속성과 일치하는 보기를 고른다. | ① 질문과 무관한 속성은 보기에서 통일 ② 무관한 속성도 서로 다르게 제시 ③ 비슷한 색, 다각형·회전 삼각형·원 계열처럼 구별하기 어려운 보기 사용 |

예를 들어 2단계 문제를 4초 만에 맞히면 기본 200점에 속도 보너스 60점을 더해 260점을 얻는다. 단계별 기본점은 100·200·300점이며, 보너스는 기본점의 최대 50%에서 응답시간에 비례해 줄어 10초부터 0점이다. 오답은 0점이다. 순간 기억의 제시 시간 2초는 분야의 30초에는 포함하고 응답시간 계산에서는 제외한다.

분야가 끝나면 원점수 합계에 분야별 환산을 한 번 적용해 반올림한다. 수학·기억은 ÷3, 논리추론은 ÷4, 공간지각은 ×0.083, 주의집중은 ÷10, 사고전환은 ÷18이다. [테스트 출제·채점 코드](../src/brainclassroom/onboarding/StarterAssessmentService.java) · [최종점수 환산 코드](../src/brainclassroom/model/AssessmentScoreMethod.java)

## 3. 학습 게임 6종

### 문제 생성부터 화면 표시까지

1. **선택한 게임의 화면을 준비한다.** [AreaGamesPanel.java](../src/brainclassroom/frontend/AreaGamesPanel.java)의 `play()`가 분야 ID를 넘기면 [EmbeddedGameLauncher.java](../src/brainclassroom/frontend/EmbeddedGameLauncher.java)의 `launch(...)`가 해당 게임 패널을 만든다. [OnboardingPanel.java](../src/brainclassroom/frontend/OnboardingPanel.java)의 `showEmbeddedGame(...)`은 이 패널과 시작·종료 메서드를 학습 화면에 연결한다.
2. **카운트다운 뒤 첫 문제를 시작한다.** [GameCountdownPanel.java](../src/brainclassroom/frontend/GameCountdownPanel.java)이 3·2·1을 표시한다. 카운트다운이 끝나면 [TrainingGameFlowPanel.java](../src/brainclassroom/frontend/TrainingGameFlowPanel.java)이 게임판을 열고 연결해 둔 `startGame(0)`을 호출한다. 이때 쉬움 단계로 **60초** 플레이가 시작된다.
3. **게임 패널이 퍼즐을 생성한다.** 아래 표의 게임 패널이 현재 난이도와 난수 생성기를 짝이 되는 퍼즐의 생성자에 전달한다. 퍼즐은 이번 문제의 숫자, 도형, 경로, 순서 등 게임 규칙에 필요한 값을 정한다.
4. **같은 게임 패널이 퍼즐을 화면에 옮긴다.** 예를 들어 장난감 분류 공장에서는 `SortingGame.java`가 `SortingPuzzle.java`의 `rule()`로 안내 문구를 정하고, `toy()`와 `options()`로 트레일러 인형과 두 출구의 인형을 그린다.

| 학습 게임 | 퍼즐을 요청하고 화면에 표시하는 파일 | 문제 내용을 생성하는 파일 |
| --- | --- | --- |
| 숫자 블록 망치 | [BrainHammer.java](../src/brainclassroom/game/BrainHammer.java) | [NumberPuzzle.java](../src/brainclassroom/game/NumberPuzzle.java) |
| 거짓말쟁이 찾기 | [LiarGame.java](../src/brainclassroom/game/LiarGame.java) | [LiarPuzzle.java](../src/brainclassroom/game/LiarPuzzle.java) |
| 기차 선로 건설 | [RailGame.java](../src/brainclassroom/game/RailGame.java) | [RailPuzzle.java](../src/brainclassroom/game/RailPuzzle.java) |
| 거꾸로 기억하기 | [ReverseMemoryGame.java](../src/brainclassroom/game/ReverseMemoryGame.java) | [ReverseMemoryPuzzle.java](../src/brainclassroom/game/ReverseMemoryPuzzle.java) |
| 움직이는 도형 찾기 | [TreasureGame.java](../src/brainclassroom/game/TreasureGame.java) | [TreasurePuzzle.java](../src/brainclassroom/game/TreasurePuzzle.java) |
| 장난감 분류 공장 | [SortingGame.java](../src/brainclassroom/game/SortingGame.java) | [SortingPuzzle.java](../src/brainclassroom/game/SortingPuzzle.java) |

### 답안 입력부터 다음 문제까지

1. **게임 패널이 답안을 완성한다.** 위 표의 게임 패널이 입력을 받는다. `LiarGame.java`, `TreasureGame.java`, `SortingGame.java`는 선택한 대상의 번호를 `choose(...)`에 전달한다. `ReverseMemoryGame.java`는 아이콘을 누를 때마다 순서를 모으고 마지막 입력에서 `submitAnswer()`를 호출한다.
2. **퍼즐이 답을 판정한다.** 보기 번호를 받은 세 게임은 각각 짝이 되는 퍼즐의 `isCorrect(...)`를 호출한다. 거꾸로 기억하기는 `ReverseMemoryPuzzle.matches(...)`로 입력 순서를 비교한다. 기차 선로 건설은 마지막 방향을 채우면 `RailPuzzle.trace(...)`로 경로와 성공 여부를 구한다. 숫자 블록 망치는 블록을 제거할 때마다 `NumberPuzzle.solved()`와 남은 합을 확인한다. 목표보다 크면 같은 문제에서 다음 입력을 기다린다.
3. **세션이 결과를 기록한다.** 보기 선택 세 게임과 거꾸로 기억하기는 [TimedTrainingSession.java](../src/brainclassroom/game/TimedTrainingSession.java)의 `recordAnswer(...)`에 정오를 넘긴다. 숫자 블록 망치는 [BrainHammerSession.java](../src/brainclassroom/game/BrainHammerSession.java)의 `recordCorrect()` 또는 `recordFailure()`를 호출한다. 이 다섯 게임은 맞힌 문제의 난이도에 따라 **10·20·30점**을 더하며 오답 감점은 없다. 기차 선로 건설은 주행 애니메이션이 끝났을 때 [RailGameSession.java](../src/brainclassroom/game/RailGameSession.java)의 `recordAnswer(journey.success())`로 **정답 개수**를 기록한다. 각 세션은 기록 전에 남은 시간을 확인한다.
4. **게임 패널이 다음 문제를 연다.** 결과 안내나 애니메이션이 끝나면 패널은 세션의 난이도로 새 퍼즐을 만들어 표시한다. 같은 단계에서 정답 두 개를 누적하면 승급하고, 어려움에서는 같은 단계를 이어간다. 정답을 맞혀도 제한 시간은 그대로다. 시간이 끝나면 패널이 완료 결과를 전달하고 [TrainingGameFlowPanel.java](../src/brainclassroom/frontend/TrainingGameFlowPanel.java)가 결과 화면을 연다.

### 분야별 규칙

| 분야 · 게임 | 조작과 정답 조건 | 쉬움 → 보통 → 어려움 설정 |
| --- | --- | --- |
| 수학 · **숫자 블록 망치** | 탑의 블록을 눌러 제거한다. **남은 숫자의 합**이 목표와 같으면 정답, 목표보다 작아지면 실패다. 실패 전에는 한 수 되돌리거나 같은 문제를 다시 풀 수 있고 시간은 계속 흐른다. | 숫자 종류 **2 → 3 → 4종**, 블록 **3 ~ 4 → 5 ~ 7 → 7 ~ 9개**. 실패하면 한 단계 내려간다. 쉬움에서 실패하면 쉬움과 그 단계의 누적 정답 수를 유지한다. |
| 논리추론 · **거짓말쟁이 찾기** | 곰과 로봇의 말풍선을 읽고 **혼자 거짓말하는 인형**을 누른다. 그 인형의 말만 거짓이고 다른 인형의 말은 모두 참이어야 한다. 조건을 만족하는 인형은 하나다. | 인형 **2 → 3 → 4개**. 쉬움·보통은 한 줄, 어려움은 2×2로 배치한다. |
| 공간지각 · **기차 선로 건설** | 3×3 판의 물음표 타일을 고르고, 기차가 그 칸에 **들어오는 방향**을 기준으로 좌회전·직진·우회전을 지정한다. 마지막 타일을 채우면 기차가 출발한다. 반대편 지정 출구에 닿으면 정답이다. 숲·끊긴 선로·다른 출구·순환 경로는 실패다. | 가려진 선로 **1 → 2 → 3칸**. 기차가 움직이고 결과가 표시되는 동안에도 시간이 흐른다. |
| 기억 · **거꾸로 기억하기** | 왼쪽부터 1초 간격으로 더해지는 악기·동물 아이콘을 본다. 마지막 아이콘이 나타나고 1초 뒤 모두 사라지면 **오른쪽 끝부터 역순**으로 누른다. 마지막 입력에서 판정한다. | 순서 길이 **3 → 4 → 6칸**, 제시 아이콘 **2 → 3 → 4종**, 입력 보기 **4 → 4 → 6개** |
| 주의집중 · **움직이는 도형 찾기** | 벽에 튕기며 움직이는 도형 중 안내 조건을 만족하는 하나를 현재 위치에서 클릭한다. 색을 물으면 같은 색, 모양을 물으면 같은 모양을 찾는다. | ① 6개·색 조건 ② 9개·모양 조건 ③ 12개·문제마다 색 또는 모양 조건을 무작위로 제시. 단계가 오르면 이동 속도도 빨라진다. |
| 사고전환 · **장난감 분류 공장** | 중앙 분기점에서 알맞은 좌우 출구까지 드래그한 뒤 출구 위에서 놓는다. 선택한 출구의 인형과 트레일러 인형이 현재 기준에서 일치해야 한다. 출구 밖에 놓으면 다시 연결할 수 있다. | ① 같은 종류의 두 인형 중 **색** 맞추기 ② 같은 색의 곰·로봇 중 **종류** 맞추기 ③ 색·종류 기준이 문제마다 교대하며 오답 출구는 다른 속성이 일치한다. |

게임 명칭은 교실 목록의 표기를 따른다. [교실 게임 목록](../src/brainclassroom/frontend/LearningArea.java)

## 4. 기록 저장과 실행

문제 생성과 판정은 실행 중인 Java 프로그램 안에서 이루어진다. 프로필과 완료 기록은 서비스 계층을 통해 로컬 파일에 저장한다. 시작 테스트 전체 회차는 육각형 그래프에 사용하고, 교실에서 다시 한 분야별 테스트와 60초 학습 기록은 별도로 보관한다. 다른 PC에서 기록을 불러오거나 여러 사용자의 랭킹을 집계하려면 이 저장 계층을 서버와 연동하는 방식으로 확장할 수 있다. [프로필·결과 저장 구조](../src/brainclassroom/frontend/docs/ONBOARDING_FLOW.md)

JDK 21 이상에서 저장소 루트를 기준으로 다음 명령을 사용한다. 실행 스크립트는 Java 소스를 컴파일하고 Swing 앱을 시작한다. 검사 스크립트는 실제 창을 띄우지 않는 headless 모드로 퍼즐 판정, 패널 상태, 마우스 입력, 화면 렌더링 등을 확인한다.

## 발표용 요약

> 두뇌 성장 교실은 하나의 Swing 창 안에서 프로필, 평가, 게임 화면을 바꾸는 데스크톱 프로그램입니다. 창은 JFrame, 그 안의 화면은 JPanel입니다. 여섯 분야마다 30초 테스트와 60초 학습 게임이 하나씩 있습니다. 게임판은 마우스 입력을 받고 Graphics2D로 현재 상태를 그립니다. 문제와 정답은 퍼즐이나 테스트 서비스가 관리하고, 시간과 점수는 세션이나 서비스가 관리합니다. 이렇게 역할을 나누어 그림을 바꾸더라도 게임 규칙을 따로 검증할 수 있습니다.
