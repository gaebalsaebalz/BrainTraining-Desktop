# 현재 게임의 코드 구조와 주요 API

> 검토 기준: 2026-11-23, 프론트 통합 `e107570`에 PR #21 저장 집계 보완을 적용한 코드.
> 학원생 등록·교실·시작 테스트·학습 게임 6종·추가 공간 측정과 실제 연결된 공통 UI·저장 코드를 설명한다.
> 현재 `main`의 인지 테스트·학습 실행 경로를 대상으로 하며, 다른 메뉴와 독립 예시는 범위에서 제외한다.
> 모든 지역 변수나 getter를 나열하는 대신 파일별 책임, 주요 API, 상태 전환과 저장 경계를 정리한다.

### 2026-11-23 발표 기능 통합 보완

- `PracticeRecommendationService.recommend()`가 응답 분야의 최종 점수를 비교하며,
  `AssessmentResult.recommendedAreas()`를 통해 `HomePanel`의 추천 학습 카드로 이어진다.
- `AreaGamesPanel`의 난이도 선택은 `OnboardingPanel`에서 기억하고
  `TrainingGameFlowPanel`을 거쳐 실제 학습 게임 시작 난이도로 전달한다.
  테스트 게임은 별도의 `난이도 설정` 버튼과 선택값을 사용하며 `singleArea(areaId, difficulty)`로 전달한다.
  목록을 여는 동안 자동 미리보기의 입력을 멈춘다.
- `StarterAssessmentService`는 연습 후 30초 평가와 CLI의 빠른 발표 시연을 구분한다.
  `isPresentation()`은 두 발표 경로를 모두 식별해 실제 평가 저장을 막는다.
- 교실 상단에서 지식퀴즈 진입 버튼을 제거했으며 기존 퀴즈 서비스·저장 코드와 검사는 보존한다.

## 1. 전체 구조와 실행 범위

현재 프로그램은 **Java Swing 데스크톱 애플리케이션**이다. 프론트엔드와 백엔드 서비스가
같은 JVM 안에서 호출되며, 기본 실행은 로컬 텍스트 파일 저장소를 사용한다.
이 실행 경로에 HTTP 서버나 원격 데이터베이스 연결은 없다.

```text
Brain_training/
├── frontend/
│   ├── src/brainclassroom/frontend/    창·화면 전환·입력·그리기·게임 실행 연결
│   ├── src/brainclassroom/onboarding/  화면 프로필·시작 테스트·완료 결과 저장 연결
│   ├── checks/brainclassroom/          프론트엔드·시작 테스트·저장 통합 검사
│   ├── scripts/                       Windows 및 Bash 빌드·실행·검사
│   └── docs/
├── src/brainclassroom/
│   ├── model/                         사용자·회차·문제·결과·저장 계약 및 구현
│   └── service/                       사용자·교실·공간 측정 서비스
├── game/                              6개 학습 게임·퍼즐·세션·공통 게임 UI
│   └── resources/fonts/               배포에 포함하는 한컴 말랑말랑 Bold
├── checks/                            백엔드 모델·서비스 계약 검사
└── docs/                              공통 UI 규칙·설계 및 계약 문서
```

```mermaid
flowchart TD
    App[FrontendApp] --> Users[UserSelectionPanel / StudentRegistrationPanel]
    Users --> UserService
    App --> O[OnboardingPanel]
    O --> Home[HomePanel]
    Home -->|분야 선택 콜백| O
    O --> Library[AreaGamesPanel]
    Library -->|학습 실행| Launcher[EmbeddedGameLauncher]
    Launcher -->|GameHost 콜백| Flow[TrainingGameFlowPanel]
    Flow --> Games[6개 TrainingGamePanel]
    Games --> Models[퍼즐 모델 / 학습 세션]
    Flow --> ClassroomService
    O --> Starter[StarterAssessmentService]
    O --> History[StarterAssessmentStore]
    O --> AreaResult[AreaGameResultPanel]
    AreaResult --> ClassroomService
    Library --> ClassroomService
    O -->|꾸미기 저장| ClassroomService
    O --> Spatial[SpatialMeasurementPanel]
    Spatial --> MeasurementService
    MeasurementService --> RotatingShapeGame
    UserService --> Repo[FileRepository / TextFileRepository]
    History --> Repo
    ClassroomService --> Repo
    MeasurementService --> Repo
```

핵심 경계는 다음과 같다.

- Swing UI는 입력과 표시를 담당한다. 정답 판정·점수·시간·난이도는 각 서비스나 게임 모델이 담당한다.
- 파일 입출력은 `FileRepository`를 통해 처리한다. 화면의 저장·불러오기는 `SwingWorker`를 사용한다.
- 학습 6종의 퍼즐·세션은 `game/`에 있고, 완료 기록의 영구 저장은 `ClassroomService`가 연결한다.
- 시작 테스트 6종, 학습 게임 6종, 추가 회전 도형 측정은 서로 다른 회차·점수 체계다.
- 앱 실행에서는 한 `JFrame` 안에 화면과 게임을 넣는다.
- 아래의 “기본 실행”은 `FrontendApp.main()` 기준이다. 저장소 없는 미리보기·검사용 생성자와 구분한다.

### 기능별 실제 연결

| 기능 | 화면과 서비스 | 완료 기록 / 현재 상태 |
|---|---|---|
| 학원생 선택·등록 | `UserSelectionPanel`, `StudentRegistrationPanel` → `UserService` | `User`, `StudentCard` 저장·복원 |
| 전체 시작 테스트 | `OnboardingPanel` → `StarterAssessmentService` → `StarterAssessmentStore` | 6분야 `StarterAssessmentRecord`; 교실 그래프에는 최신 완료 회차 |
| 분야별 테스트 재플레이 | `OnboardingPanel.startAreaGame()` → `StarterAssessmentService.singleArea()` | `AreaGameResultPanel` → `ClassroomService` → `AreaGameRecord` |
| 학습 게임 6종 | `EmbeddedGameLauncher` → `TrainingGameFlowPanel` → `game/` | `TrainingSummary` → `ClassroomService` → `LocalTrainingRecord` |
| 추가 회전 도형 측정 | `SpatialMeasurementPanel` → `MeasurementService` → `RotatingShapeGame` | `MeasurementResult`와 `MeasurementAnswer`; 점수 미산출 |
| 교실에서 마스코트 변경 | `OnboardingPanel.showCustomizer()` → `ClassroomService.saveMascot()` | 기존 학원생의 `StudentCard` 갱신 |

## 2. 실행 진입점과 화면 흐름

### FrontendApp

파일: [FrontendApp.java](../src/brainclassroom/frontend/FrontendApp.java)

| 메서드 | 실제 역할 |
|---|---|
| `main(String[] args)` | 기본 저장소와 연결된 콘텐츠를 `openWindow()`로 연다. 현재 `main`은 실행 인자로 모드를 전환하지 않는다. |
| `defaultDataDirectory()` | `System.getProperty("user.home")/.brainclassroom` 반환 |
| `createDefaultContent(Path)` | `TextFileRepository`를 만들고 기본 화면의 서비스를 구성; 공간 측정은 `MeasurementService(new RotatingShapeGame(), repository)`로 연결 |
| `openWindow(Supplier<JComponent>)` | headless 환경을 차단하고 글꼴 설치 후 EDT에서 창 생성; 최소 크기 1120×900 |
| `createContent(...)` | 상위 `CardLayout`, 사용자 서비스·기록 서비스·교실 서비스, 학원생 선택 및 등록 콜백 구성 |
| `launch(FileRepository)` | 지정 저장소로 사용자 화면을 연다. 이 경로는 추가 측정 서비스가 `null`이므로 기본 `main()`과 기능 구성이 다르다. |

기본 콘텐츠의 선호 크기는 1220×940이다. `createContent(null)`은 저장소 없는
`OnboardingPanel`로 들어가는 별도 경로이며, 정상 실행의 시작 화면을 뜻하지 않는다.

### 상위 화면과 내부 화면

`FrontendApp`의 상위 카드는 `users`, `registration`, `onboarding`이다.
학생 안의 화면들은 `OnboardingPanel`의 별도 `CardLayout`이 관리한다.

```mermaid
flowchart LR
    U[학원생 선택] -->|빈칸| N[닉네임 선택]
    N --> B[생년월일]
    B --> M[마스코트 꾸미기]
    M -->|등록 저장 성공| I[시작 테스트 안내]
    I --> T[6분야 테스트와 분야별 결과 확인]
    T --> R[전체 결과와 저장]
    R --> H[나의 교실]
    U -->|등록된 학원생| L[최신 시작 테스트 결과 불러오기]
    L --> H
    H --> G[분야별 게임 목록]
    H --> C[마스코트 변경]
    H --> I
    H --> U
```

- 등록된 학생은 테스트를 강제로 다시 하지 않고 교실에 입장한다. 기록이 없으면 그래프는 “기록 없음”이다.
- 새 등록 후에는 테스트 안내로 이동한다. 등록 저장과 테스트 결과 저장은 별개의 작업이다.
- 과거 사용자 파일에 `StudentCard`가 없으면 기존 ID를 유지하고 기본 아바타로 입장한다.
- 학원생 목록으로 돌아오면 목록을 제외한 상위 콘텐츠를 제거하고 목록을 다시 읽는다.
- 전체 시작 테스트는 안내의 시작 버튼에서 바로 시작한다. 공통 `3·2·1` 카운트다운은
  학습 게임과 **개별 분야 테스트 재플레이**에서 사용한다. 추가 공간 측정은 실행 시 바로 측정 회차를 시작한다.

## 3. 학원생 선택·등록·프로필

### 화면과 데이터의 책임

| 파일 | 역할 |
|---|---|
| [UserSelectionPanel.java](../src/brainclassroom/frontend/UserSelectionPanel.java) | 한 페이지 4열×2행의 슬롯 표시, 이전·다음 페이지, 비동기 `reload()`, 읽기 실패 후 새로고침 |
| [StudentRegistrationPanel.java](../src/brainclassroom/frontend/StudentRegistrationPanel.java) | `nickname → details → avatar` 카드 전환, 준비된 사용자와 최종 등록 요청 관리 |
| [NicknamePickerPanel.java](../src/brainclassroom/frontend/NicknamePickerPanel.java) | 호칭 선택 후 접두사 선택; 각 단계 16개, 2열×8행 |
| [NicknameChoices.java](../src/brainclassroom/onboarding/NicknameChoices.java) | 허용 호칭·접두사와 `combine(prefix, role)`; 저장 이름은 “접두사 + 공백 + 호칭” |
| [BirthDatePicker.java](../src/brainclassroom/frontend/BirthDatePicker.java) | 연·월·일 화살표 입력, 만 나이 표시, 날짜 경계·월말 보정, 확인 콜백 |
| [MascotCustomizerPanel.java](../src/brainclassroom/frontend/MascotCustomizerPanel.java) | 옷·헤어·모자·안경 선택과 현재 꾸미기 코드 반환; 자체 파일 저장은 하지 않음 |
| [UserService.java](../../src/brainclassroom/service/UserService.java) | 사용자 ID 발급, 등록 요청 준비·저장, 목록·슬롯 조회와 슬롯 충돌 검사 |
| [User.java](../../src/brainclassroom/model/User.java) | 사용자 ID·이름·학년 |
| [StudentCard.java](../../src/brainclassroom/model/StudentCard.java) | 사용자와 슬롯·나이·성별·아바타·생년월일을 연결하는 영구 프로필 |
| [StudentProfile.java](../src/brainclassroom/onboarding/StudentProfile.java) | 화면에서 사용하는 프로필; 정상 등록 경로는 `User`의 ID를 그대로 사용 |
| [ProfileService.java](../src/brainclassroom/onboarding/ProfileService.java) | 저장소 없는 소개 경로의 검증·프로필 생성; `UserService`를 대체하지 않음 |
| [BirthDates.java](../../src/brainclassroom/model/BirthDates.java) | 날짜 검증과 만 나이 계산 |
| [MascotStyle.java](../../src/brainclassroom/model/MascotStyle.java) | 꾸미기 값 검증·버전별 해석·직렬화 |

`UserService.getStudentSlots()`는 저장 슬롯을 고정하고, 카드가 없는 이전 사용자에게 남은 칸을
배정한다. 마지막 페이지의 8칸이 차면 등록 가능한 다음 페이지를 제공한다.
사용자는 이름이 같더라도 ID로 구분한다.

### 현재 이름·생년월일 설정

- **이름:** 키보드 입력 대신 호칭 16개 중 하나를 고른 뒤, 나를 표현하는 말 16개 중 하나를 고른다.
  각 화면은 2열×8행이고 최종 이름은 `접두사 + 공백 + 호칭`이다. 예를 들어 `반짝반짝 빛나는 공주님`이 된다.
  256개 조합은 모두 저장 이름의 20자 제한 안에 들어간다. 이름 길이 검증은 직접 입력 화면이 있다는 뜻이 아니다.
- **생년월일:** `BirthDatePicker`에서 연도·월·일을 위아래 화살표로 바꾼다.
  초기값은 `2018-01-01`, 허용 범위는 `1900-01-01`부터 실행일의 오늘까지다.
  월은 같은 연도에서 12월↔1월, 일은 같은 연·월에서 마지막 날↔1일로 독립 순환한다.
  존재하지 않는 월말 날짜는 마지막 유효 일자로 보정하고, 미래 날짜와 최소 날짜 밖으로 이동하지 않는다.
- **나이:** 나이를 별도로 선택하지 않는다. `BirthDates.ageOn()`이 생년월일과 기준일 사이의
  연수를 `Period.between(...).getYears()`로 계산해 만 나이를 표시한다.
- **저장:** `StudentProfile`에는 `id`, `name`, `age`, `gender`, `avatar`, `birthDate`가 있다.
  생년월일이 있으면 해당 날짜로 나이를 계산하며, `StudentCard`에도 실제 생년월일을 저장해 재실행 시 복원한다.
  생년월일 없는 이전 데이터·생성자의 6 ~ 13세 제한과 현재 등록 경로를 구분해야 한다.
- **다시 선택:** 생년월일 화면의 `이름 다시 고르기`로 돌아가도 생년월일과 마스코트 선택은 유지된다.

### 등록과 저장 재시도

1. 닉네임을 고르고 생년월일을 확인한다.
2. `chooseAvatar()`가 `UserService.prepareRegistration(name, birthday)`로 ID가 포함된 사용자를 준비한다.
   이 시점에는 저장하지 않는다. 같은 입력이면 준비 객체를 재사용한다.
3. `save()`가 `StudentCard pending`을 한 번 만든 뒤 `SwingWorker.doInBackground()`에서
   `users.saveStudent(pending)`을 호출한다.
4. `done()`은 저장 성공 시에만 다음 화면을 연다. `busy`와 버튼 비활성화로 중복 저장을 막는다.
5. 실패하면 동일한 `pending`으로 재시도한다. 등록 내용 편집은 잠그며, 재시도와 목록 복귀를 제공한다.
   등록을 마치기 전에 취소하면 빈칸을 채우지 않는다.

신규 입력에는 성별·학년 선택 화면이 없다. 성별은 `선택 안 함`이며 학년은
출생연도와 3월 학기 시작을 기준으로 계산한 뒤 1 ~ 6으로 제한한다.
`BirthDates`의 날짜 허용 범위는 1900-01-01부터 오늘까지이고 기본 입력은 2018-01-01이다.
**현재 생년월일 등록을 “6 ~ 13세만 가능”이라고 설명하면 틀리다.**
6 ~ 13세 제한은 생년월일 없이 나이만 받는 이전 호환 생성자에 남아 있다.

`MascotStyle.encode()`의 현재 형식은 `mascot-v2|옷|헤어|모자|안경`이다.
옷 8종, 헤어 4종, 모자 4종, 안경 8종을 검증한다.
과거 동물 아바타 4종은 기본 마스코트로 해석하며, `mascot-v1`의 마지막 수염 값은
안경으로 잘못 해석하지 않고 “안경 없음”으로 호환한다.
교실에서 꾸미기를 저장할 때 사용자 ID·슬롯·생년월일을 보존한다.

## 4. OnboardingPanel과 답안 처리

파일: [OnboardingPanel.java](../src/brainclassroom/frontend/OnboardingPanel.java),
[AreaGameResultPanel.java](../src/brainclassroom/frontend/AreaGameResultPanel.java)

현재 내부 카드에는 `profile`, `avatar`, `intro`, `assessment`, `area-summary`, `game`,
`loading`, `result`, `home`, `library`, `customizer`가 있다.
`profile`·`avatar`는 저장 프로필 없이 생성한 경로에서만 추가한다.
`result`·`home`·`library` 등은 필요할 때 생성하고 이전 컴포넌트를 교체한다.

| 주요 상태 | 의미 |
|---|---|
| `registeredUser`, `profile` | 저장 사용자와 화면 프로필 |
| `assessmentFactory`, `assessment` | 테스트 서비스 생성 경계와 현재 회차; 검사에서 시계·난수 주입 가능 |
| `gameLauncher`, `measurement` | 학습 게임과 추가 공간 측정의 서로 다른 실행 경계 |
| `history`, `classroom` | 전체 테스트 저장·조회, 꾸미기와 개별 게임 기록 서비스 |
| `homeResult` | 교실에 표시할 전체 시작 테스트 결과 |
| `pendingResult`, `savingResult` | 전체 결과의 동일 요청 재시도와 중복 저장 방지 |
| `replayArea`, `areaGameResult` | 개별 분야 테스트 여부와 그 결과 화면 |
| `visiblePage`, `visibleQuestionId`, `visiblePhase` | 현재 화면·문제·제시 단계 판별 |
| `selectedChoice`, `selectedOptions` | 한 개 선택과 서로 다른 두 묶음 선택 |
| `phaseTimer` | 100ms 주기로 서비스 시간·단계 변화 반영 |
| `activeGameStop` | 현재 미리보기·카운트다운·학습·공간 측정의 종료 콜백 |

### 입력부터 다음 화면까지

```mermaid
sequenceDiagram
    participant Input as 문제 화면
    participant UI as OnboardingPanel
    participant Service as StarterAssessmentService
    Input->>UI: 선택 또는 마지막 숫자 입력
    UI->>UI: isCurrentAnswer / 필요한 선택 수 확인
    UI->>Service: submit / submitPair / submitSequence
    Service->>Service: 시간 만료·문제 ID 검사 후 판정
    Service-->>UI: SubmissionStatus
    UI->>UI: advanceAfterSubmission
    alt 분야 결과 확인 대기
        UI->>UI: showAreaSummary
    else 전체 완료
        UI->>UI: showResults
    else 같은 분야 진행
        UI->>UI: showQuestion
    end
```

- `submitChoices()`는 전체 시작 테스트와 개별 테스트 재플레이용이다.
  `game/`의 학습 게임 전체가 이 메서드를 거치는 것은 아니다.
- `isCurrentAnswer()`는 `assessment` 화면, `ANSWER` 단계, 현재 문제 ID가 모두 맞을 때만 입력을 받는다.
- 한 개 선택은 즉시 판정한다. 둘둘 덧샘은 서로 다른 두 개를 선택해야 판정한다.
  첫 번째 선택을 다시 누르면 해제되며 한 개만 선택한 상태에서는 제출하지 않는다.
- 기억 문제는 2초 제시 중 입력을 받지 않고, 필요한 마지막 숫자 입력 시 자동 판정한다.
- `showQuestion()`은 새 화면에서 이전 선택을 지운다.
- `advanceAfterSubmission()`과 `refreshPhase()`는 전체 완료보다 **분야 결과 확인 대기**를 먼저 처리한다.
  전체 테스트는 마지막 분야도 요약을 확인한 뒤 전체 결과로 간다.
- `showAreaSummary()`는 타이머를 멈춘다. “다음 분야 시작”에서 `confirmArea()`를 호출해야
  다음 분야 문제와 30초가 시작된다.
- 일반 전체 테스트와 개별 테스트에는 건너뛰기 버튼이 없고 제한시간에 따라 분야를 마친다.

`showHome()`은 분야 선택·꾸미기 콜백을 연결한다. 전체 테스트 기록 서비스가 있으면 시작 테스트,
사용자 목록 복귀 콜백이 있으면 학생 변경 버튼을 추가한다. 기본 앱은 둘 다 연결한다.
`showAreaGames()`는 목록을 만들고, `showEmbeddedGame()`은 학습 흐름을 게임 호스트에 넣는다.
`stopActiveGame()`과 `removeNotify()`는 해당 화면의 종료 콜백과 평가 타이머를 정리한다.

## 5. 테스트 게임 6종의 출제·시간·점수

파일: [StarterAssessmentService.java](../src/brainclassroom/onboarding/StarterAssessmentService.java),
[AssessmentResult.java](../src/brainclassroom/onboarding/AssessmentResult.java),
[AssessmentScoreMethod.java](../../src/brainclassroom/model/AssessmentScoreMethod.java)

전체 시작 테스트와 게임 목록에서 실행하는 분야별 테스트는 모두 `StarterAssessmentService`의
같은 출제·판정 규칙을 사용한다. 분야별 실행은 `singleArea(areaId)`로 한 분야만 새로 시작하며,
일반 전체·개별 테스트는 분야의 첫 문제를 1단계로 시작한다. 발표용 연습 경로는
선택한 1~3단계를 연습과 본 평가 시작에 적용한다. 게임 목록에서는 학습·테스트 게임의 시작 난이도를 각각 선택한다.
아래 6종의 규칙은 별도 서비스로 실행하는 8장의 추가 회전 도형 측정과 구분한다.

### 서비스 API와 진행 정책

| API / 타입 | 역할 |
|---|---|
| `current()` / `QuestionView` | 화면용 문제·보기·장면·진행 정보; 정답 인덱스·해설 없음 |
| `refresh()` / `RefreshStatus` | 시간 경과를 반영; `UNCHANGED`, `AREA_ADVANCED`, `COMPLETE` |
| `submit()`, `submitPair()`, `submitSequence()` | 한 개 선택, 두 묶음 선택, 숫자 순서 입력 판정 |
| `SubmissionStatus` | `ACCEPTED`, `AREA_EXPIRED`, `COMPLETE` |
| `isAwaitingAreaConfirmation()`, `areaSummary()` | 분야 결과와 종료 이유 조회 |
| `AreaSummary`, `AreaEndReason` | `AreaResult`와 `TIME_EXPIRED` 또는 `SKIPPED` |
| `confirmArea()` | 분야 확인 대기를 해제하고 다음 분야가 있으면 새 문제·시각 초기화 |
| `isComplete()`, `result()` | 완료 여부; `result()`는 전체 6분야 완료 결과에만 사용 |
| `singleArea(areaId)` | 같은 규칙으로 한 분야만 진행하는 새 서비스; 결과는 `areaSummary()`로 받음 |
| `responses()` / `Response` | 이번 회차의 문제 ID·분야·난이도·정오답·응답시간; 완료 저장 형식에는 문항별 응답을 포함하지 않음 |
| `skipArea(id)` | 일반 회차는 3단계에서만 분야 종료; 빠른 CLI 발표는 모든 난이도에서 스킵 후 다음 분야/최종 결과로 이동 |
| `enablePresentation(level)`, `beginTimedArea()` | 분야별 무제한 연습 한 문제 후 새 문제와 30초 본 평가 시작 |
| `skipPresentationArea(id)` | 연습 경로의 발표 평가에서 현재 분야를 끝내고 분야 결과 확인; 미제출 문제는 미집계 |
| `forPreview()`, `previewInputs()` | 게임 목록의 자동 시연 회차와 입력 대본; 일반 전체·개별 테스트의 대본 조회는 거부 |

- 분야 순서는 `math → logic → spatial → memory → attention → flexibility`이다.
- 분야당 `AREA_DURATION_MILLIS = 30_000`, 기억 제시는 `MEMORY_PRESENTATION_MILLIS = 2_000`이다.
- 난이도는 `min(3, correctInArea / 2 + 1)`이다. 정답이 이어지면 1·1·2·2·3·3…으로 진행한다.
  오답은 제출 수에는 포함되지만 누적 정답 수를 지우거나 올리지 않는다.
  유효한 답안을 제출하면 정오답에 관계없이 새 문제를 만들며, 3단계에서도 제한시간까지 계속 출제한다.
- 시간은 `System.nanoTime()` 기반이다. 생성자에 `LongSupplier`와 `Random`을 주입해 검사할 수 있다.
- 만료 뒤 늦은 제출과 이미 처리한 문제 ID를 구분한다. 확인 대기 동안 다음 분야 시간은 흐르지 않는다.
- 기억 문제의 응답시간에서는 2초 제시 시간을 빼지만, 그 제시 시간 자체는 분야의 30초 안에 포함된다.

### 분야별 화면 계약

| ID | 테스트 이름 | 생성기 / 표시 계약 |
|---|---|---|
| `math` | 둘둘 덧샘 | `mathTask()`; `색\|물체\|개수` 묶음 중 두 개 선택 |
| `logic` | 저울 추리 | `logicTask()`; `왼쪽물체,...>오른쪽물체,...` 또는 `<` |
| `spatial` | 회전 도형 판별 | `spatialTask()`; 색·도형·회전각도 |
| `memory` | 순간 기억 | `memoryTask()`; 숫자 제시 후 같은 순서 입력 |
| `attention` | 목표 그림 찾기 | `attentionTask()`; 아래 보기 3개 중 위쪽 장면에 있는 그림 하나 선택; `target`은 비어 있음 |
| `flexibility` | 바뀌는 규칙 | `flexibilityTask()`에서 색/모양 생성기로 분기 |

장면의 도형 문자열은 `색|도형|회전각도`, 기억 제시는 `3 → 8 → 1` 형태다.
이는 네트워크 API가 아닌 서비스와 Swing 렌더러 사이의 내부 계약이다.
형식을 바꾸면 `QuestionVisualPanel`, `ShapeSearchPanel`, `MemoryKeypadPanel`과 검사를 함께 확인한다.

### 테스트 6종의 목표·정답 조건·난이도

각 게임의 문제 생성은 아래에 적은 `StarterAssessmentService`의 메서드가 담당한다.
보기 하나는 `submit()`, 수학의 두 묶음은 `submitPair()`, 기억의 숫자 순서는
`submitSequence()`로 판정한다. 필요한 선택이나 입력을 끝내면 자동 판정한다.

#### 둘둘 덧샘 — 수학 (`math`)

- **목표:** 위쪽 목표 묶음의 물체 수와 같아지도록 아래 네 묶음에서 두 개를 고른다.
- **정답 조건:** 서로 다른 두 보기의 개수 합이 목표 개수와 같아야 한다. 선택 순서는 무관하고,
  색과 물체 종류는 정답 조건이 아니다. 생성기는 합이 맞는 조합을 정확히 하나만 만든다.
- **생성·입력:** `mathTask()`와 `mathDistractors()`가 문제를 만든다. 정답 두 묶음의 개수는
  서로 다른 양수이며, 네 보기의 개수도 모두 다르다. 같은 보기를 두 번 선택할 수 없고,
  첫 선택을 다시 누르면 취소한다. 두 번째 묶음을 고르는 순간 판정한다.

| 난이도 | 목표 묶음의 개수 | 보기와 선택 수 |
|---|---|---|
| 1단계 | 3 ~ 8개 | 보기 4개 중 2개 |
| 2단계 | 6 ~ 11개 | 보기 4개 중 2개 |
| 3단계 | 12 ~ 20개 | 보기 4개 중 2개 |

표의 범위는 **목표 개수**이며 오답 보기에는 목표보다 큰 묶음도 나온다.
오답에는 정답 묶음과 같은 개수나 목표 자체를 넣지 않고, 오답끼리도 목표 합을 만들지 않는다.
목표보다 큰 오답은 목표가 3 ~ 9일 때 최소 1개, 10 ~ 19일 때 최소 3개, 20일 때 최소 6개 차이가 난다.
보기는 양·기차·로봇·공룡을 하나씩 사용하고 색과 표시 순서를 섞는다.

#### 저울 추리 — 논리추론 (`logic`)

- **목표:** 저울들의 기울기로 무게 관계를 파악해 가장 무거운 물체를 고른다.
- **정답 조건:** 세 후보 중 물체 한 개의 무게가 가장 큰 후보 하나가 정답이다.
  모든 단계에서 같은 질문을 사용하며, 가장 가벼운 물체나 가운데 순서를 묻지 않는다.
- **생성·입력:** `logicTask()`는 곰·토끼·새·로봇·자동차·기차 중 서로 다른 세 종류를 뽑는다.
  아래 표에서 `A`는 가장 무거운 물체, `B`는 중간, `C`는 가장 가벼운 물체다.
  보기 3개 중 하나를 누르면 판정한다.

| 난이도 | 저울 수 | 생성하는 무게 관계 |
|---|---:|---|
| 1단계 | 2개 | `A > B`, `B > C`; 모든 접시에 물체 1개 |
| 2단계 | 3개 | 1단계 관계에 `2A > 2B` 추가 |
| 3단계 | 4개 | 2단계 관계에 `3A > 2B` 추가 |

`2A`, `3A`는 같은 물체 두 개·세 개의 총무게를 뜻한다. 관계가 담긴 저울의 순서와
각 저울의 무거운 접시가 놓이는 좌우, 보기 순서를 무작위로 바꾼다.
[QuestionVisualPanel.java](../src/brainclassroom/frontend/QuestionVisualPanel.java)는 무거운 쪽을
낮게 그리며 1·2단계는 저울을 한 줄에, 3단계의 네 저울은 2×2로 배치한다.

#### 회전 도형 판별 — 공간지각 (`spatial`)

- **목표:** 기준 그림을 지시한 각도만큼 오른쪽(시계 방향)으로 돌린 결과를 찾는다.
- **정답 조건:** `(기준 회전각 + 지시 각도) % 360`과 같은 회전각의 보기 하나를 고른다.
  기준 그림 자체도 0·90·180·270도 중 하나로 회전되어 있으므로 그 방향에서 더 돌려야 한다.
- **생성·입력:** `spatialTask()`는 기준과 색·도형이 같고 회전각만 서로 다른 보기 3개를 만든다.
  정답 각도 하나와 나머지 각도 중 뽑은 오답 두 개를 섞으며, 보기 하나를 누르면 판정한다.

| 난이도 | 출제 도형·사물 | 지시하는 회전각 |
|---|---|---|
| 1단계 | 정삼각형·사각형 | 90도 또는 180도 |
| 2단계 | 정삼각형·사각형·별·반원 | 90·180·270도 중 하나 |
| 3단계 | 곰인형·집·자동차·초승달 | 90·180·270도 중 하나 |

기본 도형의 방향을 읽을 수 있도록 `QuestionVisualPanel.drawShape()`는 정삼각형·사각형·별에
흰색 기준점을 함께 그린다. 기준점도 도형과 함께 회전하므로 외곽선뿐 아니라 그 위치도 확인한다.
이 테스트에는 반전 보기나 3D 도형을 생성하는 규칙이 없다.

#### 순간 기억 — 기억 (`memory`)

- **목표:** 2초 동안 한꺼번에 나타나는 숫자들을 기억한 뒤, 사라지면 원래 순서대로 입력한다.
- **정답 조건:** 입력 길이와 각 자리 숫자가 제시된 순서와 모두 일치해야 한다.
  학습 게임의 역순 아이콘 입력과 달리 이 테스트의 현재 구현은 **숫자의 정순 입력**이다.
- **생성·입력:** `memoryTask()`는 0 ~ 9를 섞고 앞에서 필요한 개수만 뽑으므로 한 문제 안에
  중복 숫자가 없다. 0도 첫 자리에 나올 수 있다. `submitSequence()`가 전체 순서를 비교한다.

| 난이도 | 기억·입력할 숫자 수 | 제시 시간 |
|---|---:|---:|
| 1단계 | 3자리 | 2초 |
| 2단계 | 5자리 | 2초 |
| 3단계 | 7자리 | 2초 |

[MemoryKeypadPanel.java](../src/brainclassroom/frontend/MemoryKeypadPanel.java)는 제시 중 숫자패드와
수정 버튼을 비활성화한다. 숫자가 사라진 뒤 0 ~ 9를 입력하며, 완성 전에는 `하나 지우기`와
`처음부터`로 수정할 수 있다. 마지막 자리를 채우면 `OnboardingPanel`이 자동 제출한다.
제시 2초는 분야 제한시간 30초에 포함되지만 문항 응답시간과 속도 보너스 계산에서는 제외한다.

#### 목표 그림 찾기 — 주의집중 (`attention`)

- **목표:** 위쪽에 흩어진 그림들을 살펴보고, 아래 보기 3개 중 위쪽에 실제로 있는 그림을 찾는다.
- **정답 조건:** 위쪽 그림 하나와 **색과 모양이 모두 같은** 보기 하나가 정답이다.
  색만 같거나 모양만 같은 보기는 정답이 아니다. 현재 출제에서는 모든 회전각이 0도다.
- **생성·입력:** `attentionTask()`는 11색과 9도형의 조합을 섞어 위쪽 장면을 구성한다.
  그 장면에서 정답 하나를 뽑고, 장면에 없는 조합 두 개를 오답으로 넣어 보기를 섞는다.
  따라서 아래 보기 중 위쪽에 있는 조합은 정확히 하나다.

| 난이도 | 위쪽 장면의 그림 수 | 아래 보기 수 |
|---|---:|---:|
| 1단계 | 3 ~ 5개 | 3개 |
| 2단계 | 6 ~ 8개 | 3개 |
| 3단계 | 9 ~ 11개 | 3개 |

도형은 원·정삼각형·사각형·별·마름모·오각형·육각형·반원·초승달이다.
같은 색이나 같은 모양은 반복될 수 있으나, 위쪽 장면에 동일한 색·모양 조합을 중복 배치하지 않는다.
[ShapeSearchPanel.java](../src/brainclassroom/frontend/ShapeSearchPanel.java)는 위쪽 그림을 고정 위치에
흩어 놓고 아래 보기 클릭을 받는다. 별도의 목표 그림을 위에 한 개 더 제시하지 않으며
`QuestionView.target()`은 비어 있다. 학습 게임처럼 움직이는 도형을 직접 클릭하는 방식이 아니다.

#### 바뀌는 규칙 — 사고전환 (`flexibility`)

- **목표:** 현재 질문이 요구하는 색 또는 모양에 맞춰 기준 그림과 일치하는 보기를 고른다.
- **정답 조건:** 색 질문에서는 색만 비교한다. 모양 질문에서는 색을 무시하고
  **도형 종류와 회전 방향**이 모두 같은 보기를 고른다. 보기 3개 중 정답은 하나다.
- **생성·입력:** `flexibilityTask()`가 제출 횟수의 홀짝으로 색 질문과 모양 질문을 번갈아 만든다.
  첫 문제는 색 질문이며, 정답·오답 모두 다음 질문으로 넘어가므로 난이도가 오르지 않아도 규칙은 바뀐다.
  `flexibilityColorTask()`와 `flexibilityShapeTask()`가 각각 문제를 만들고 한 번의 선택으로 판정한다.

| 난이도 | 색 질문의 보기 | 모양 질문의 보기 |
|---|---|---|
| 1단계 | 빨강·파랑·초록·노랑·보라 중 서로 다른 3색; 모양은 모두 원 | 원·정삼각형·사각형·별 중 서로 다른 3종; 색은 모두 보라 |
| 2단계 | 1단계와 같은 색 범위; 보기 모양도 서로 다르게 구성 | 1단계와 같은 도형 범위; 보기 색도 서로 다르게 구성 |
| 3단계 | 유사한 3색 계열 중 한 묶음; 보기 모양은 서로 다름 | 비슷한 도형·방향 계열 중 한 묶음; 보기 색은 서로 다름 |

- 2·3단계 색 질문의 보기 모양은 원·정삼각형·사각형·별·마름모 중 서로 다른 3종이다.
- 3단계 색 질문은 `빨강·주황·노랑`, `초록·청록·민트`, `파랑·남색·하늘` 중 한 묶음을 사용한다.
- 2·3단계 모양 질문의 보기 색은 빨강·초록·파랑·주황·보라 중 서로 다른 3색이다.
- 3단계 모양 질문은 `사각형·오각형·육각형`, `정삼각형 0·90·180도`, `원·반원·초승달` 중
  한 묶음을 사용한다. 정삼각형 묶음에서는 같은 도형 이름이어도 방향이 다르면 오답이다.

위 규칙은 생성·판정 코드와 [StarterAssessmentCheck.java](../checks/brainclassroom/onboarding/StarterAssessmentCheck.java)의
`verifyMath()`·`verifyLogic()`·`verifySpatial()`·`verifyMemory()`·`verifyAttention()`·`verifyFlexibility()`를
대조해 정리했다. 실제 자동 제출·선택 취소·기억 입력 전환은
[OnboardingCheck.java](../checks/brainclassroom/frontend/OnboardingCheck.java)의 화면 검사와 함께 확인한다.

### 원점수와 최종점수

`scoreAnswer(difficulty, elapsedMillis, correct)`는 정답에 난이도별 100·200·300점을 주고,
10초 이내 풀이에는 선형으로 감소하는 최대 50% 보너스를 더한다. 오답은 0점이다.

```text
기본점수 = 난이도 × 100
정답 문항점수 = 기본점수
             + round(기본점수 × 0.5 × (1 - min(응답시간, 10000) / 10000))
분야 원점수 = 정답 문항점수의 합
```

`AreaResult.score()`와 저장 기록의 `score`는 **원점수**다.
`AssessmentScoreMethod.finalScore()`가 분야 합계에 다음 비율을 한 번 적용하고 반올림한다.

| 분야 | `DIFFICULTY_TIME` 최종점수 |
|---|---|
| 수학·기억 | 원점수 ÷ 3 |
| 논리 | 원점수 ÷ 4 |
| 공간 | 원점수 × 83 ÷ 1000 |
| 주의집중 | 원점수 ÷ 10 |
| 사고전환 | 원점수 ÷ 18 |

`LEGACY_PERCENT`는 이전 0 ~ 100점 값을 그대로 사용한다.
한 전체 테스트에는 같은 점수 방식의 6분야가 정해진 순서로 있어야 한다.

`AssessmentResult`는 정답·제출 수, 정답 응답시간 합, 최고 도달 단계, 원점수·방식을 보관한다.
`maximumScore()`와 `relativeScore()`는 **응답한 분야의 최종점수**를 기준으로
같은 회차 안의 육각형 그래프 비율을 계산한다.
미응답은 0점 성과로 취급하지 않으며 강점·연습 문구의 비교 대상에서 제외한다.
이 그래프는 IQ나 표준화된 인지 검사 결과가 아니다.

## 6. 교실 → 게임 목록 → 학습 실행

파일: [HomePanel.java](../src/brainclassroom/frontend/HomePanel.java),
[LearningArea.java](../src/brainclassroom/frontend/LearningArea.java),
[AreaGamesPanel.java](../src/brainclassroom/frontend/AreaGamesPanel.java),
[GameLauncher.java](../src/brainclassroom/frontend/GameLauncher.java),
[EmbeddedGameLauncher.java](../src/brainclassroom/frontend/EmbeddedGameLauncher.java)

`HomePanel`은 프로필·전체 테스트 그래프·분야 설명을 표시한다.
`setAreaHandler()`로 목록 이동, `setCustomizeHandler()`로 꾸미기를 연결한다.
`selectedArea`와 `updateSelection()`은 설명·마스코트 활동을 갱신한다.
실제 분야 선택은 `setAreaHandler(Consumer<LearningArea>)`로 연결하며,
`OnboardingPanel`이 `showAreaGames(area, false)`를 호출해 학습 항목이 선택된 게임 목록을 연다.
`HomePanel`에는 게임 실행기나 학습·테스트 모드 상태를 두지 않는다.
현재 분야 카드에는 추천 표시가 없고, 결과 피드백에서 강점과 연습할 분야를 안내한다.
강점은 응답한 분야 중 최종점수가 0보다 크면서 이번 회차의 최고점인 분야다.
연습할 분야는 응답했지만 강점이 아닌 분야이며, 미응답 분야는 포함하지 않는다.

`doLayout()`은 화면 폭에 맞춰 그래프와 분야 설명의 위치, 분야 카드 열 수와 라벨 폭을
조정한다. 콘텐츠는 스크롤할 수 있어 좁은 창에서도 아래쪽 분야를 확인할 수 있다.

`LearningArea.catalog()`는 6분야 제목·색·기호·학습/테스트 게임명과 설명을 가진 화면용 카탈로그다.
백엔드 `CognitiveArea`·`GameType`·문제 판정 모델을 대신하지 않는다.

`AreaGamesPanel`의 선택은 `TRAINING`, `TEST`, `ROTATION`이다.
왼쪽 4개 행에 학습·테스트·추가 측정 또는 준비 중 항목을 표시한다.
추가 회전 측정은 공간 분야이면서 `MeasurementService`가 연결된 경우에만 제공한다.
준비 중 칸은 비활성화한다.

`select()`는 이전 시연을 멈추고 실제 패널 기반 미리보기를 교체한다.
`play()`는 버튼을 잠그고 시연을 멈춘 뒤 선택된 실행 콜백을 호출한다.
학습은 선택한 쉬움·보통·어려움 난이도로 공통 카운트다운 뒤 시작한다.
테스트도 `난이도 설정` 버튼으로 시작 단계를 고르며, 카운트다운 뒤 그 난이도로 새 분야 세션을 만든다.
난이도 선택 목록을 열면 자동 시연을 멈추고, 닫으면 다시 시작한다.
`loadRecords()`는 `ClassroomService.bestRecords()`를 비동기로 읽는다.
읽기 실패는 “기록 없음”으로 바꾸지 않고 오류와 재시도를 표시한다.

### 게임 실행 매핑

| 분야 | 학습 패널 | 퍼즐 / 세션 |
|---|---|---|
| `math` | [BrainHammer.java](../../game/BrainHammer.java) | [NumberPuzzle.java](../../game/NumberPuzzle.java), [BrainHammerSession.java](../../game/BrainHammerSession.java) |
| `logic` | [LiarGame.java](../../game/LiarGame.java) | [LiarPuzzle.java](../../game/LiarPuzzle.java), `TimedTrainingSession` |
| `spatial` | [RailGame.java](../../game/RailGame.java) | [RailPuzzle.java](../../game/RailPuzzle.java), [RailGameSession.java](../../game/RailGameSession.java) |
| `memory` | [ReverseMemoryGame.java](../../game/ReverseMemoryGame.java) | [ReverseMemoryPuzzle.java](../../game/ReverseMemoryPuzzle.java), `TimedTrainingSession` |
| `attention` | [TreasureGame.java](../../game/TreasureGame.java) | [TreasurePuzzle.java](../../game/TreasurePuzzle.java), `TimedTrainingSession` |
| `flexibility` | [SortingGame.java](../../game/SortingGame.java) | [SortingPuzzle.java](../../game/SortingPuzzle.java), `TimedTrainingSession` |

`GameLauncher`는 `isAvailable(areaId)`와 `launch(areaId)`를 제공하고 `NONE`은 미연결 실행기다.
`EmbeddedGameLauncher`는 EDT에서 패널을 생성하며 플레이어 표시를 주입한다.
`GameHost.showGame(areaId, title, view, startAction, stopAction)`으로 패널과 시작·종료 콜백을 넘긴다.

### 공통 카운트다운과 완료 흐름

파일: [GameCountdownPanel.java](../src/brainclassroom/frontend/GameCountdownPanel.java),
[TrainingGameFlowPanel.java](../src/brainclassroom/frontend/TrainingGameFlowPanel.java),
[TrainingGamePanel.java](../../game/TrainingGamePanel.java),
[TrainingSummary.java](../../game/TrainingSummary.java)

```mermaid
stateDiagram-v2
    [*] --> countdown: 이 게임 하기
    countdown --> game: 3·2·1 완료 / startAction.accept(0)
    game --> result: TrainingSummary 이벤트
    result --> result: 기록 저장 실패 / 동일 기록 재시도
    result --> [*]: 저장 성공 후 교실 또는 다음 분야
    countdown --> [*]: 뒤로 가기
    game --> [*]: 진행 중 뒤로 가기
```

- `GameCountdownPanel`은 1초 타이머로 3·2·1을 표시하고 완료 콜백을 한 번 실행한다.
- `TrainingGameFlowPanel`은 `countdown`, `game`, `result` 카드를 관리한다.
  `startGame()`은 실제 게임 카드를 표시한 뒤 `startAction.accept(0)`으로 쉬움부터 시작한다.
- 여섯 패널은 `TrainingGamePanel`을 상속한다. `startGame(int)`의 0·1·2는 쉬움·보통·어려움이다.
  생성만으로 플레이 시계를 시작하지 않는다.
- 게임은 자연 종료 시 `TrainingSummary.PROPERTY`(`trainingSummary`) 이벤트로
  정답 수·종료 이유·선택적인 점수를 보낸다.
- `showResult()`는 중복 표시를 막고 게임을 멈춘 뒤 완료 화면을 만든다.
  `setRecordStore()`로 서비스가 연결되어 있으면 `LocalTrainingRecord`를 준비해 저장한다.
- 저장 중·실패 상태에서는 결과 화면 이동을 잠근다. `recordPending` 이벤트는 상단 뒤로 가기도 잠근다.
  성공한 뒤 교실 또는 다음 분야로 이동한다.
- `stopFlow()`는 반복 호출을 방어하고 카운트다운·게임 타이머를 정리한다.
  진행 도중 나간 회차를 완료 기록으로 저장하지 않는다.
- `TrainingGamePanel`은 공통 테마·플레이어 사이드바·시연 연결을 제공하며 저장소는 직접 참조하지 않는다.

## 7. 6개 학습 게임의 모델과 세션

### 공통 시간·난이도

학습 세션은 고정 60초이며 정답으로 시간을 추가하지 않는다.
쉬움·보통에서 현재 단계의 정답 2개를 누적하면 다음 단계로 올라간다.
어려움에서는 더 승급하지 않고 제한시간까지 계속한다.

[TimedTrainingSession.java](../../game/TimedTrainingSession.java)은 논리·기억·주의집중·사고전환 게임의
시간·점수·난이도를 공유한다. `start()`, `recordAnswer()`, `expireIfNeeded()`,
`remainingSeconds()`로 상태를 관리한다. 정답은 현재 난이도에 따라 10·20·30점이며
오답은 0점이고 누적 정답을 지우지 않는다. 승급 시 단계 정답 수만 초기화한다.

숫자 망치는 `BrainHammerSession`, 선로 게임은 `RailGameSession`을 별도로 사용한다.
세션 자체에는 파일 저장 기능이 없고 완료 이벤트를 받은 프론트엔드 흐름이 저장을 연결한다.

### 숫자 블록 망치

`NumberPuzzle`은 쉬움 3 ~ 4개, 보통 5 ~ 7개, 어려움 7 ~ 9개의 블록을 만든다.
숫자 종류는 각각 2·3·4종이며 실제 부분집합 합에서 목표를 골라 풀이 가능성을 보장한다.
정답 부분집합이 반드시 하나라고 가정하지 않는다.
`remove()`, `undo()`, `reset()`이 제거 상태를 바꾸고 `sum()`·`solved()`가 현재 합과 해결 여부를 반환한다.

`BrainHammer`의 `hit()`·`completeHit()`이 타격과 제거를 연결한다.
`BrainHammerSession.recordCorrect()`는 점수·승급 조건을 기록하고,
`recordFailure()`는 실패를 표시한다. `advancePuzzle()`에서 정답 누적에 따른 승급 또는
실패에 따른 한 단계 강등을 반영하며 실제 단계 변경 시 단계 정답 수를 초기화한다.
`resetAttempt()`는 같은 문제의 시도 상태를 초기화한다.

블록 폭은 200px이며 전체 탑에 맞춰 높이를 계산한다.
`clock`(100ms), `next`(700ms), `Tower.animation`(16ms)을 사용하고 `stopGame()`에서 정리한다.

### 거짓말쟁이 찾기

`LiarPuzzle`은 곰·로봇의 위치·종류·전체 상태에 대한 짧은 증언을 생성한다.
어려움은 전체 인형이 모두 참·거짓이라는 증언을 일반 생성과 대체 문제에서 제외하고 위치·종류 증언만 사용한다.
“한 인형만 거짓말한다”는 가정에 모순 없이 맞는 후보가 정확히 하나인 문제를 사용한다.
`dolls()`, `isConsistentCandidate()`, `isCorrect()`가 표시 데이터와 판정을 제공한다.

`LiarGame`은 쉬움·보통·어려움에서 2·3·4개 인형을 표시하고 어려움은 2×2로 배치한다.
선택을 퍼즐과 공통 세션에 전달한다.
`clock`(100ms)과 `advance`(700ms)를 `stopGame()`에서 정리한다.

### 기차 선로 건설

`RailPuzzle`은 3×3 보드, 서로 반대편인 입구·출구, 최소 5칸 경로와 1 ~ 3개의 숨김 타일을 만든다.
`Turn`은 왼쪽·직진·오른쪽이며, 생성 시 정답이 유일한 숨김 조합을 선택한다.
`trace(choices)`가 실제 이동 경로와 성공 여부인 `Journey`를 반환한다.
`answer()`, `accepts()`, `solutionCount()`도 모델에 있다.

`RailGame`은 숨김 타일의 방향을 모두 채우면 자동으로 기차를 출발시킨다.
`RailGameSession.recordAnswer()`와 `promoteIfReady()`가 정답 수·승급을 관리한다.
이 게임은 **점수를 산출하지 않으므로 `TrainingSummary.score()`가 `null`**이다.
기록 화면은 0점 대신 “점수 미산출 · 최고 정답”으로 표시한다.

`clock`(100ms), `train`(16ms), `advance`(800ms)을 종료 시 정리한다.

### 거꾸로 기억하기

`ReverseMemoryPuzzle`은 난이도별 2·3·4종의 아이콘으로 3·4·6칸 순서를 생성한다.
선택지는 쉬움·보통 4개, 어려움 6개이다. 원래 순서와 역순이 같은 문제는 만들지 않는다.
`sequence()`, `choices()`, `answer()`, `matches()`가 제시·입력·판정을 담당한다.

`ReverseMemoryGame`은 첫 아이콘을 즉시, 이후 왼쪽부터 1초마다 하나씩 누적 공개한다.
마지막 아이콘을 1초 유지한 뒤 모두 숨기고 오른쪽부터 역순 입력을 받는다.
완료 전 한 칸/전체 지우기를 제공하고 마지막 칸을 채우면 자동 판정한다.
`clock`(100ms), `presentation`(1000ms), `advance`(700ms)을 정리한다.
[MemoryIconPainter.java](../../game/MemoryIconPainter.java)가 악기·동물 그림을 공통으로 그린다.

### 움직이는 도형 찾기

`TreasurePuzzle`은 색 또는 모양 규칙에 맞는 목표 하나와 방해 도형을 생성한다.
쉬움은 색·6개, 보통은 모양·9개, 어려움은 무작위 색/모양·12개이다.
`matches()`·`isCorrect()`가 판정하고 `speedPixelsPerSecond()`는 70·95·125를 반환한다.

`TreasureGame`은 벽에서 튕기는 도형의 현재 위치로 클릭을 판정한다.
`clock`, 이동용 `motion`, 결과 후 다음 문제용 `advance`를 사용하고 종료 시 모두 멈춘다.

### 장난감 분류 공장

`SortingPuzzle`은 곰·로봇 인형과 좌우 두 출구를 만든다.
쉬움은 같은 모양·다른 색, 보통은 같은 색·다른 모양이다.
어려움에서는 색 또는 모양을 기준으로 고르되 오답 출구가 다른 속성과 일치하도록 구성한다.

`SortingGame`은 `lastHardRule`을 사용해 어려움의 색/모양 규칙을 번갈아 출제한다.
분기점 누르기 → 출구까지 드래그 → 유효한 출구에서 놓기의 순서로 제출한다.
출구 밖에서 놓으면 제출하지 않으며 트레일러 이동 중 중복 입력을 막는다.
`clock`(100ms), `advance`(350ms), `trailerAnimation`(16ms)을 정리한다.

## 8. 추가 회전 도형 측정

파일: [SpatialMeasurementPanel.java](../src/brainclassroom/frontend/SpatialMeasurementPanel.java),
[MeasurementService.java](../../src/brainclassroom/service/MeasurementService.java),
[RotatingShapeGame.java](../../src/brainclassroom/service/RotatingShapeGame.java),
[MeasurementConfig.java](../../src/brainclassroom/model/MeasurementConfig.java)

공간 목록의 “회전 도형 측정”은 시작 테스트의 “회전 도형 판별”과 별개의 실행 경로다.
현재 `RotatingShapeGame.createProblem()`과 `judge()`는 구현되어 있다.

| API | 역할 |
|---|---|
| `startMeasurement(userId, gameId)` | 설정의 초기 난이도로 문제를 만들고 회차 ID 발급 |
| `getMeasurementView()`, `handleMeasurementTimeout()` | 경과시간과 종료를 확인; 화면 요청만으로 임의 종료하지 않음 |
| `submitMeasurementInput()` | 문제 ID·중복·시간을 먼저 검사한 뒤 판정, 답안 기록, 보너스 시간·다음 난이도 적용 |
| `cancelMeasurement()` | 진행 회차 취소; 완료 통계로 저장하지 않음 |
| `finishMeasurement()` | 완료 회차만 결과·답안을 저장; 실패 시 같은 ID와 결과로 재시도 |

`MeasurementConfig.proposedDefaults()`의 **현재 기본 실행값**은 다음과 같다.
명칭과 정책 버전은 제안 상태이며 확정된 제품 정책이라는 뜻은 아니다.

| 시작 단계 | 시작 시간 | 정답 보너스 | 잔여 시간 상한 | 전체 시간 상한 | 최대 문항 | 정책 버전 |
|---|---:|---:|---:|---:|---:|---|
| `LEVEL_1` | 45초 | +5초 | 60초 | 120초 | 15 | `draft-v1` |

연속 정답 2개면 한 단계 상승하고 연속 오답 2개면 한 단계 하락하며 1 ~ 5단계로 제한한다.
화면의 200ms 타이머는 서비스를 조회한다. 시간 만료 시 제시 중인 문제는
`UNANSWERED`로 기록한다. 결과 점수는 `NOT_CALCULATED`·`null`이고 IQ로 환산하지 않는다.
현재 기본 실행의 측정 설정은 `proposedDefaults()`로 구성한다.

`RotatingShapeGame`은 난이도와 seed로 재현 가능한 문제를 만든다.
정답은 회전된 도형 하나이며 4·5단계에는 반전 오답도 포함한다.
현재 5단계는 3D가 아니라 2D `ShapeGrid`의 복잡한 도형을 사용한다.

관련 데이터는 다음과 같다.

| 파일 | 역할 |
|---|---|
| [RotationProblem.java](../../src/brainclassroom/model/RotationProblem.java) | 정답·반전 오답 번호를 소유한 내부 문제; `toView()`로 화면 데이터 생성 |
| [RotationProblemView.java](../../src/brainclassroom/model/RotationProblemView.java) | 정답 없는 기준 도형·보기 |
| [ShapeGrid.java](../../src/brainclassroom/model/ShapeGrid.java) | 방어적으로 복사하는 2차원 채움 격자 |
| [RotationAnswer.java](../../src/brainclassroom/model/RotationAnswer.java) | 문제 ID와 1부터 시작하는 선택 번호 |
| [RotationJudgement.java](../../src/brainclassroom/model/RotationJudgement.java) | 제출 후 정오답·정답 번호·반전 오류 여부 |
| [MeasurementView.java](../../src/brainclassroom/model/MeasurementView.java) | 현재 문제·남은 시간·난이도·정오답 수·회차 상태 |
| [MeasurementSubmission.java](../../src/brainclassroom/model/MeasurementSubmission.java) | 갱신된 화면 상태와 해당 제출 판정 |

## 9. 저장소·기록 복원·오류 처리

### 저장 구현의 실제 위치

파일: [SessionStatus.java](../../src/brainclassroom/model/SessionStatus.java)

이 파일에서 현재 게임이 사용하는 구성은 상태 enum과 중첩 `SessionStatus.Storage`의 다음 항목이다.

- 저장 API `FileRepository`와 구현 `TextFileRepository`
- `ScoreStatus`, `AnswerOutcome`
- `MeasurementResult`, `MeasurementAnswer`

따라서 `FileRepository.java`나 `TextFileRepository.java`라는 독립 파일을 찾는 구조가 아니다.
기본 앱 데이터는 사용자 홈의 `.brainclassroom`에 저장한다.
`UserService()`의 독립 기본값 `data`와 실제 앱이 주입하는 저장 경로는 다르다.

| 파일명 | 내용 / 사용 범위 |
|---|---|
| `users.txt` | 사용자 ID·이름·학년 |
| `student-cards.txt` | 고정 슬롯·프로필·아바타·생년월일; 이전 생년월일 없는 행도 읽음 |
| `starter-assessments.txt` | 완료한 전체 시작 테스트의 분야별 집계·원점수·점수 방식 |
| `area-game-results.txt` | 개별 분야 테스트 완료 집계 |
| `local-training-records.txt` | 학습 6종의 완료 기록; 점수가 없는 게임은 `null` |
| `measurement-results.txt`, `measurement-answers.txt` | 추가 공간 측정의 회차 결과·문항별 응답 |

파일은 UTF-8 TSV이며 종류·버전 헤더와 필드 이스케이프를 검증한다.
형식·ID 중복·연결 사용자·결과와 답안 집계가 잘못되면 오류를 전달한다.

단일 파일은 임시 파일에 쓴 뒤 이동하며 지원되는 환경에서 원자적 이동을 사용한다.
연관 파일 묶음은 `.pending-write.txn` 저널을 기록하고 `recover()`로 복구한다.
원자적 이동을 지원하지 않으면 일반 교체 이동으로 대체한다.
메서드의 `synchronized`는 해당 저장소 인스턴스 안의 보호이며 별도 프로세스 간 잠금이나
데이터베이스 트랜잭션을 제공한다고 설명하지 않는다.

### 기록 모델과 그래프·최고 기록의 차이

| 파일 | 역할 |
|---|---|
| [StarterAssessmentStore.java](../src/brainclassroom/onboarding/StarterAssessmentStore.java) | `prepare()`로 완료 ID 발급, `save()`, `latest()`로 최신 완료 전체 결과 복원 |
| [StarterAssessmentRecord.java](../../src/brainclassroom/model/StarterAssessmentRecord.java) | 정해진 순서의 6분야 완료 집계와 점수 방식; `Area`의 `score`는 원점수 |
| [AreaGameRecord.java](../../src/brainclassroom/model/AreaGameRecord.java) | 개별 테스트 한 분야의 완료 ID·시각·집계 |
| [LocalTrainingRecord.java](../../src/brainclassroom/model/LocalTrainingRecord.java) | 학습 게임 분야·정답 수·종료 이유·선택적인 점수 |
| [ClassroomService.java](../../src/brainclassroom/service/ClassroomService.java) | 꾸미기 저장, 완료 기록 준비·저장, 게임별 최고 기록 집계 |

`ClassroomService.bestRecords()`의 키는 `training:분야`, `test:분야`,
`test-legacy:분야`, `measurement:spatial`이다.
전체 테스트와 개별 테스트는 같은 방식의 최종점수끼리 최고 기록을 비교한다.
이전 점수 방식은 분리하고, 추가 공간 측정은 완료된 `rotating-shape` 기록만 집계한다.
`BestRecord`의 최고점과 최고 정답 수는 각각의 최댓값이므로 반드시 같은 회차에서 나온 값은 아니다.

교실 육각형 그래프는 `StarterAssessmentStore.latest()`의 **최신 전체 테스트 한 회차**를 사용한다.
분야별 최고 기록을 합친 그래프가 아니며, 개별 테스트·학습·추가 측정 완료가
그 그래프를 자동으로 교체하지 않는다.

### 비동기 저장과 실패 표시

- `prepare...()`에서 발급한 ID·완료 데이터를 유지하고 실패 시 같은 요청으로 재시도한다.
  저장소는 동일 완료 ID를 중복 삽입하지 않도록 검사한다.
- 사용자 목록·전체 결과·게임별 최고 기록의 읽기 실패를 성공이나 빈 기록으로 숨기지 않는다.
- 전체 시작 테스트, 개별 테스트, 학습 완료는 저장 성공 전 결과 화면의 이동을 잠근다.
- 등록 실패는 동일 등록 요청 재시도 또는 목록 복귀를 제공한다.
  마스코트 실패는 동일 선택 재시도 또는 취소를 제공한다.
- 추가 공간 측정은 저장 시도 종료 후 뒤로 가기를 다시 허용하고, 실패 시 저장 재시도를 제공한다.
  모든 화면이 저장 실패 후 이동을 동일하게 잠그는 것은 아니다.
- 진행 중 회차·타이머·개별 입력 상태는 메모리 상태다. 완료 기록을 저장한다고 해서
  앱 재실행 시 진행 중 문제를 이어 하는 기능이 있는 것은 아니다.
- 학습 중 이탈·측정 취소를 정상 완료로 저장하지 않는다.
  시연용 회차도 실제 사용자 기록을 저장하지 않는다.

## 10. 공통 UI와 그림·미리보기

### 재사용 UI

| 파일 | 책임 |
|---|---|
| [Ui.java](../src/brainclassroom/frontend/Ui.java) | 공통 패널·라벨·버튼·여백, HTML 이스케이프와 `GameFonts` 글꼴 적용 |
| [ClickFeedback.java](../../game/ClickFeedback.java) | 버튼·토글·직접 그린 클릭 대상의 공통 빨간 모서리 피드백 |
| [GameTheme.java](../../game/GameTheme.java) | 학습·화면에서 공유하는 분야별 색·배경·게임판 표현 |
| [GameFonts.java](../../game/GameFonts.java) | 번들 한컴 말랑말랑 Bold 로드·등록, `at()`·`family()`·`install()` |
| [AssessmentTheme.java](../src/brainclassroom/frontend/AssessmentTheme.java) | 테스트 화면의 분야별 색·기호 |
| [AssessmentBackdropPanel.java](../src/brainclassroom/frontend/AssessmentBackdropPanel.java) | 분야별 테스트 배경 |
| [ChalkboardPanel.java](../src/brainclassroom/frontend/ChalkboardPanel.java) | 선택·등록·결과 등에 쓰는 칠판 배경과 공통 구성 |
| [RoundedPanel.java](../src/brainclassroom/frontend/RoundedPanel.java) | 둥근 카드 표면 |
| [WrappingLabel.java](../src/brainclassroom/frontend/WrappingLabel.java) | 사용 가능한 폭에 맞춘 HTML 라벨 |
| [AvatarBadge.java](../src/brainclassroom/frontend/AvatarBadge.java) | 저장 아바타·마스코트 그리기 |
| [PlayerMascotPanel.java](../src/brainclassroom/frontend/PlayerMascotPanel.java) | 현재 플레이어 이름·마스코트 표시와 예시 프로필 |

`Ui.label()`은 기본 글자색과 지정 글자색의 두 경로를 제공한다. `HomePanel`도
공통 `Ui.panel()`·`Ui.label()`을 사용해 패널 생성과 글꼴 처리를 재사용한다.

`GameFonts`는 [HancomMalangMalang-Bold.ttf](../../game/resources/fonts/HancomMalangMalang-Bold.ttf)를
클래스패스에서 읽으며 리소스가 없으면 예외를 발생시킨다.
시스템 글꼴로 임의 대체하는 구조가 아니다. HTML 문자열은 `Ui.html()`로 같은 글꼴을 적용한다.

[공통 상호작용 규칙](../../docs/UI_INTERACTION_RULES.md)에 따라 호버·누름 피드백은
빨간 모서리만 사용한다. 버튼 본체·글자·아이콘의 색·크기·위치를 바꾸지 않는다.
선택·키보드 포커스만으로 빨간 모서리를 남기지 않고 내부 그림·글자 위에서도 같은 버튼으로 처리한다.
**둘둘 덧샘의 두 묶음만** `setSelectionBorderEnabled()`로 선택 테두리를 유지한다.
재클릭 시 선택·테두리를 해제하고 다음 문제에 선택을 남기지 않는다.
이는 정오답 표시나 실제 게임 물체의 이동을 없애라는 의미가 아니다.

### 평가 그림과 레이아웃

| 파일 | 책임 |
|---|---|
| [QuestionVisualPanel.java](../src/brainclassroom/frontend/QuestionVisualPanel.java) | 장면 문자열을 해석해 물체·저울·회전 도형 등을 그리며 `choiceButton()`으로 그림 선택지 생성 |
| [ShapeSearchPanel.java](../src/brainclassroom/frontend/ShapeSearchPanel.java) | 주의집중 장면과 목표 선택 UI |
| [MemoryKeypadPanel.java](../src/brainclassroom/frontend/MemoryKeypadPanel.java) | 기억 숫자 제시·입력·지우기와 완료 입력 콜백 |
| [MathObjectLayout.java](../src/brainclassroom/frontend/MathObjectLayout.java) | 물체 외곽을 고려한 숨은 12×12 격자 배치; 겹침 방지 |
| [AssessmentShapes.java](../src/brainclassroom/frontend/AssessmentShapes.java) | 정삼각형 등 공용 도형 계산 |
| [RadarChart.java](../src/brainclassroom/frontend/RadarChart.java) | 최종점수의 회차 내 상대 비율, 미응답·이전 방식·기록 없음 표시 |

### 실제 플레이 기반 미리보기

| 파일 | 책임 |
|---|---|
| [ActualGameplayPreview.java](../src/brainclassroom/frontend/ActualGameplayPreview.java) | 실제 패널을 1120×820으로 배치하고 비율을 유지해 렌더링; 50ms 갱신 |
| [GameDemoPanel.java](../src/brainclassroom/frontend/GameDemoPanel.java) | 학습 6종의 독립 플레이와 시연 입력 연결 |
| [MeasurementDemoPanel.java](../src/brainclassroom/frontend/MeasurementDemoPanel.java) | `OnboardingPanel.measurementPreview()`를 통한 개별 테스트 시연 |
| [RotationDemoPanel.java](../src/brainclassroom/frontend/RotationDemoPanel.java) | 별도 `MeasurementService`·`SpatialMeasurementPanel`을 통한 추가 회전 측정 시연 |
| [DemoPlayback.java](../../game/DemoPlayback.java) | 실제 마우스 이동·누름·해제·드래그 경로로 세 문제를 시연 |

실제 패널은 미리보기 컴포넌트의 조작 가능한 자식으로 붙이지 않고 그리기 대상으로 사용한다.
세 문제 시연이 끝나면 독립 회차를 다시 만들며,
`startDemo()`·`stopDemo()`와 표시 상태 변화로 수명을 관리한다.
화면 전환·실행 버튼·컴포넌트 제거 시 기존 시연과 게임 타이머를 정리한다.
시연 전용 정답 입력 대본을 일반 플레이의 화면 데이터와 혼동하지 않는다.

## 11. 게임에서 사용하는 공통 타입

| 파일 | 현재 사용 역할 |
|---|---|
| [CognitiveArea.java](../../src/brainclassroom/model/CognitiveArea.java) | 측정 게임의 인지 영역 구분 |
| [Difficulty.java](../../src/brainclassroom/model/Difficulty.java) | 추가 공간 측정의 인지 5단계 `LEVEL_1`~`LEVEL_5` |
| [GameMode.java](../../src/brainclassroom/model/GameMode.java) | 측정 서비스가 게임의 측정 모드를 확인 |
| [GameType.java](../../src/brainclassroom/model/GameType.java) | 추가 공간 측정의 `ROTATING_SHAPE`와 `rotating-shape` 식별자 |
| [SessionStatus.java](../../src/brainclassroom/model/SessionStatus.java) | 측정의 진행·완료·취소 상태와 공통 저장 계층 |

시작 테스트의 1 ~ 3단계, 학습 패널의 0 ~ 2 인덱스, 추가 공간 측정의 5단계는 구분해서 사용한다.

## 12. 빌드·실행·검사

프로젝트는 JDK 21·UTF-8을 사용하고 Maven/Gradle 없이 제공 스크립트로 컴파일한다.
생산 컴파일 대상은 **`frontend/src/` + `src/` + `game/`의 `*Test.java` 제외 클래스**다.
게임에서 사용하는 글꼴 리소스도 함께 복사한다.

| 파일 | 역할 |
|---|---|
| [build.cmd](../scripts/build.cmd) | Windows 빌드; JDK 탐색·버전 확인, 기본 출력 `frontend/build` 또는 지정 경로 |
| [run.cmd](../scripts/run.cmd) | 빌드 후 앱 실행; 기본 빌드 출력은 `%TEMP%\BrainTraining-build`, `BRAIN_TRAINING_BUILD_ROOT`로 변경 가능 |
| [build.sh](../scripts/build.sh) | Bash 빌드; `frontend/build/classes` 생성 |
| [run.sh](../scripts/run.sh) | Bash 빌드 후 앱 실행 |
| [check.sh](../scripts/check.sh) | 생산·검사 컴파일 후 headless 검사 실행 |

저장소 루트에서 일반 실행:

```powershell
.\frontend\scripts\run.cmd
```

Bash 빌드·실행·검사:

```bash
bash frontend/scripts/build.sh
bash frontend/scripts/run.sh
bash frontend/scripts/check.sh
```

`check.sh`는 Git Bash 등 Windows 환경의 클래스 경로 구분자(`;`)도 처리한다.
검사 소스 전체를 컴파일하지만 각 보조 검사에 별도 `main()`이 있는 것은 아니다.
현재 게임과 관련된 주요 검사와 호출 관계는 다음과 같다.

| 직접 실행 검사 | 포함되는 범위 |
|---|---|
| [FrontendCheck.java](../checks/brainclassroom/frontend/FrontendCheck.java) | 교실·실행 경계·공통 UI, 아래 입력·꾸미기·배치·그래프·시연 보조 검사 |
| [StarterAssessmentCheck.java](../checks/brainclassroom/onboarding/StarterAssessmentCheck.java) | 출제·시간·난이도·점수·분야 경계·결과 |
| [OnboardingCheck.java](../checks/brainclassroom/frontend/OnboardingCheck.java) | 전체 테스트·화면 전환·학습 연결·카운트다운·입력·타이머 |
| [UserIntegrationCheck.java](../checks/brainclassroom/frontend/UserIntegrationCheck.java) | 사용자 등록·재실행·저장·연결 기능, 아래 개별 게임·점수·생년월일 저장 검사 |
| `game/*Test.java` | 퍼즐·세션·패널·클릭 피드백·학습 종료 검사 전체 |

`FrontendCheck`에서 호출하는 보조 검사:
[BirthDatePickerCheck.java](../checks/brainclassroom/frontend/BirthDatePickerCheck.java),
[NicknamePickerCheck.java](../checks/brainclassroom/frontend/NicknamePickerCheck.java),
[MascotCustomizerCheck.java](../checks/brainclassroom/frontend/MascotCustomizerCheck.java),
[MathObjectLayoutCheck.java](../checks/brainclassroom/frontend/MathObjectLayoutCheck.java),
[RadarScoreCheck.java](../checks/brainclassroom/frontend/RadarScoreCheck.java),
[GameplayPreviewCheck.java](../checks/brainclassroom/frontend/GameplayPreviewCheck.java).

`UserIntegrationCheck`에서 호출하는 보조 검사:
[AreaGameIntegrationCheck.java](../checks/brainclassroom/frontend/AreaGameIntegrationCheck.java),
[ScoreStorageCheck.java](../checks/brainclassroom/frontend/ScoreStorageCheck.java),
[BirthDateStorageCheck.java](../checks/brainclassroom/frontend/BirthDateStorageCheck.java).

게임 검사는 각 퍼즐·패널·세션의 `*Test.java` 외에
[ClickFeedbackTest.java](../../game/ClickFeedbackTest.java)와
[TrainingCompletionTest.java](../../game/TrainingCompletionTest.java)를 포함한다.

headless 검사는 컴포넌트·입력·렌더링·서비스 계약 검증이며 실제 데스크톱의 모든 수동 동작을
완전히 보장하는 것은 아니다. 테스트 생성 이미지와 임시 저장 자료를 실제 사용자 데이터와 구분한다.

## 13. 변경 시 함께 확인할 위치

| 변경 목적 | 함께 확인할 코드·검사 |
|---|---|
| 실행·서비스 연결 | `FrontendApp`, `UserIntegrationCheck`, 빌드 스크립트 |
| 등록·슬롯·생년월일 | `StudentRegistrationPanel`, `UserService`, `StudentCard`, `BirthDates`, 저장 형식과 날짜·사용자 검사 |
| 마스코트 추가 | `MascotStyle`, `MascotCustomizerPanel`, `AvatarBadge`, `PlayerMascotPanel`, 꾸미기·저장 검사 |
| 시작 테스트 출제·입력 | `StarterAssessmentService`, 그림 렌더러, `OnboardingPanel`, `StarterAssessmentCheck`·`OnboardingCheck` |
| 점수·그래프 변경 | `scoreAnswer()`, `AssessmentScoreMethod`, `AssessmentResult`, `ClassroomService`, 점수 저장·그래프 검사 |
| 게임 목록·실행·종료 | `AreaGamesPanel`, `EmbeddedGameLauncher`, `TrainingGameFlowPanel`, `TrainingSummary`, 개별 게임·종료 검사 |
| 학습 공통 정책 | 세 세션 클래스, 영향받는 `game/` 패널·퍼즐·테스트 |
| 저장·복원 | `SessionStatus.Storage`, 기록 모델, 각 서비스의 준비·재시도 경로, 사용자 통합 검사 |
| 추가 공간 측정 | `MeasurementService`, `RotatingShapeGame`, `MeasurementConfig`, `SpatialMeasurementPanel`, 측정 검사 |
| 공통 버튼·글꼴 | `ClickFeedback`, `Ui`, `GameFonts`, `GameTheme`, 내부 그림·글자 위 입력과 자원 복사 검사 |
| 새 분야 | `LearningArea`, 서비스 분야 목록, 결과 모델의 순서, 점수 환산, 테마·렌더러·그래프·저장 계약 전체 |

새 분야를 추가하면 현재 6분야 순서·6축 그래프·완료 기록 검증도 함께 바뀐다.
새 게임은 시작·종료·완료 결과·시연·저장 연결까지 확인해야 한다.

개발 규칙은 [frontend/AGENTS.md](../AGENTS.md)와
[공통 상호작용 규칙](../../docs/UI_INTERACTION_RULES.md)을 따른다.
[ONBOARDING_FLOW.md](ONBOARDING_FLOW.md), [UPSTREAM_RULES.md](UPSTREAM_RULES.md),
[game/README.md](../../game/README.md), [백엔드 문서 목록](../../docs/README.md)은 관련 배경 자료다.
이 문서의 검토 기준과 다른 시점의 설명·제안은 해당 코드 및 최신 변경 이력과 대조해야 한다.
