# GUI 호출 계약 초안

기준일: 2026-11-10 (PR #5 실제 코드 재확인)
작성: 정명권
상태: 프론트·백엔드 검토용 문서. 사용자·지식학습의 main 반영 API는 2·6·9절에서 구분하며, 인지 게임·추천 등의 제안 API는 아직 확정된 구현이 아니다.

## 1. 책임과 공통 흐름

대상은 사용자 선택 → 기능/게임 선택 → 시작 → 화면 표시·입력 → 종료·결과 → 기록 조회다. 인지 측정·인지 훈련·지식학습을 별도 흐름으로 연결한다.

| 구분 | 책임 |
|---|---|
| 프론트 | 화면·입력 수집·표시 시간 갱신·중복 클릭 억제·서비스 호출·오류 안내 |
| 정명권 | UserService·공통 타입·연결 조율·서비스 생성과 공유 방식·추천 입출력 |
| 한승우 | 지식학습과 공통 회차·시간·난이도·진행, 저장 요청 |
| 안성연 | 인지 게임별 입력 검증·판정·제시/입력 단계·훈련 성공 조건 |
| 이도하 | 사용자·문제·결과·답안·진도 저장/조회, 기록 집계 |

GUI는 FileRepository를 직접 호출하거나 사용자·회차 내부 상태를 수정하지 않는다. 각 화면에서 서비스 객체를 새로 만들어 진행 중 회차를 잃지 않도록 앱 시작 시 만든 인스턴스를 연결해 사용한다. 구체적인 생성자 주입 방식은 구현 담당자와 맞춘다.

## 2. 사용자 등록·선택 연결

2단계 작업에서 `UserService`가 `FileRepository`를 받아 등록·목록·조회를 처리한다. 파일 저장소를 `FrontendApp.launch(repository)`에 전달하면 사용자 선택 화면을 거쳐 기존 시작 평가로 들어간다. 기본 실행의 저장소 연결은 실제 파일 구현과 함께 적용한다.

| 화면·행동 | 메서드 | 입력 | 정상 반환 계약 | GUI 후속 처리 |
|---|---|---|---|---|
| 사용자 선택 화면 열기 | getUsers() | 없음 | `List<User>`, 없으면 빈 목록 | 목록 표시, 빈 목록이면 등록 안내 |
| 사용자 등록 버튼 | prepareRegistration(name, grade) → saveRegistration(user) | 이름 String, 직접 선택한 학년 int 1~6 | 저장된 User | 저장 성공 후 userId 보관·선택. 실패 시 같은 등록 요청 재사용 |
| 기존 사용자 선택 확인 | findUser(userId) | 선택한 사용자 ID | `Optional<User>` | 존재하면 선택 유지, 없으면 목록 갱신·재선택 안내 |

단일 호출용 `createUser(name, grade)`도 같은 등록 흐름을 사용한다. 저장과 조회의 `IOException`은 화면에 안내한다. 화면은 파일 호출을 Swing 작업 스레드에서 실행하고, 등록 재시도 때 최초에 생성한 UUID를 그대로 보낸다. 저장소는 같은 ID와 내용의 등록을 중복 삽입하지 않아야 한다.

`User`에는 사용자 ID·이름·학년을 저장한다. 다음 화면의 프로필에는 백엔드에서 반환한 사용자 ID와 이름을 사용한다. 나이·성별·아바타와 시작 평가 결과는 현재 실행 중에 유지한다. 정식 인지 측정의 시작 난이도는 첫 연결에서 `LEVEL_1`을 기본으로 두는 안을 검토한다. 학년·기록 기반 난이도는 PR #9·#13에서 합의한다.

## 3. GUI가 보관할 값과 데이터 제안

다음은 계약을 검토하기 위한 이름·필드 제안이다. 아직 해당 Java 클래스가 전부 존재하는 것은 아니다.

| 값/데이터 | 용도 |
|---|---|
| selectedUserId | 등록·선택한 사용자 ID |
| gameId / GameMode / stageId | 선택한 게임·측정/훈련·스테이지. 지식학습 분야와 구분 |
| sessionId | 백엔드가 발급한 진행 회차 ID |
| questionId·stepId | 현재 입력 대상 문항·게임 단계를 식별. 응답에서 제공받고 그대로 제출 |
| GameDefinitionView | gameId·표시 이름·인지 영역·지원 모드·선택 가능 상태 |
| MeasurementView | sessionId·status·phase·questionId/stepId·화면 표시 데이터·remainingMillis·elapsedMillis·처리 문항 수·현재/최고 난이도 |
| TrainingView | sessionId·게임·스테이지·status·phase·입력 식별자·화면 데이터·시도/힌트 횟수·진행 상태 |
| RecommendationView | 추천 gameId·영역·시작 난이도·이유. 추천 부재/기록 부족 상태 구분 |

SessionStatus는 전체 회차의 IN_PROGRESS·COMPLETED·CANCELLED다. 게임의 phase(예: 제시 중·입력 대기·피드백·저장 대기)는 별도 계약이며 enum 이름·필드는 첫 게임을 정한 뒤 확정한다. 값이 없다는 이유로 미측정·미산출 점수를 0으로 채우지 않는다.

화면용 데이터에는 판정용 정답·비공개 규칙을 불필요하게 넣지 않는다. 기억력 문제에서 기억할 자극 자체는 제시 단계에 제공하되, 입력 단계에는 화면에서 숨기고 제시시간·입력 허용 조건을 백엔드 규칙과 맞춘다.

## 4. 인지 측정 화면 호출 제안

MeasurementService는 **서비스 역할을 설명하기 위한 제안 이름**이다. 공통 진행 담당 한승우와 게임 담당 안성연이 아래 호출을 구현 가능한 공개 서명으로 확정한다. GUI는 공통 서비스 호출 한 번으로 게임 판정과 공통 시간·난이도 반영 결과를 받도록 한다.

| 순서·행동 | 제안 호출 | 입력 | 출력 계약 | GUI 처리 |
|---|---|---|---|---|
| 1. 게임 목록 열기 | getAvailableGames(userId, mode) | 사용자 ID·MEASUREMENT | 선택 가능한 GameDefinitionView 목록 | 이름·영역·지원 여부 표시 |
| 2. 측정 시작 | startMeasurement(userId, gameId) | 사용자·게임 ID | sessionId를 포함한 초기 MeasurementView | 회차 ID 보관, 시작 버튼 잠금, 초기 화면 표시 |
| 3. 진행 조회 | getMeasurementView(sessionId) | 회차 ID | 현재 화면·진행 스냅샷 | 남은 시간·난이도·상태 표시. 조회만으로 문제 이동·시간 초기화 금지 |
| 4. 게임 입력 | submitMeasurementInput(sessionId, stepId, input) | 회차·현재 입력 식별자·게임별 입력 | 갱신된 MeasurementView 및 허용된 피드백 | 응답을 받은 뒤 다음 제시/입력/종료 화면으로 이동 |
| 5. 표시상 시간 소진 | handleMeasurementTimeout(sessionId) | 회차 ID | 백엔드 시간 검증 후 진행 또는 종료 스냅샷 | 표시 타이머만으로 정오답·종료를 확정하지 않음 |
| 6. 저장·결과 확정 | finishMeasurement(sessionId) | 모든 종료 조건이 충족된 회차 | 저장된 MeasurementResult | 저장 성공 시에만 결과 화면 표시 |
| 7. 뒤로가기·취소 | cancelMeasurement(sessionId) | 회차 ID | 취소 상태 | 성공 후 화면 이동·표시 타이머 중지 |

getAvailableGames의 실제 소속 서비스와 목록 DTO는 전체 연결 시 확정한다. startMeasurement는 1단계에서 합의한 설정·시작 난이도 정책을 백엔드에서 적용하며, GUI가 임의로 보너스·난이도를 확정하여 전달하지 않는다.

입력 구조는 게임별로 정한다. 예를 들어 숫자 패널 게임은 선택한 패널 ID 목록, 로봇 게임은 명령 순서, 선로 게임은 위치·회전 정보 등이 필요할 수 있다. 첫 게임이 미정이므로 범용 Map이나 문자열 답안으로 전부 고정하지 않는다.

마지막 입력 후 다음 문제가 있다고 가정하여 조회하지 않는다. 반환된 회차·게임 단계와 종료 이유를 확인하고 저장 대기일 때 finishMeasurement를 호출한다. 종료 이유는 시간·문항 한도·총 시간 한도 등으로 구분하되 실제 타입·이름은 미확정이다.

### 기억력 제시·입력 전환

제시 시작 시점·제시시간·입력 허용 시점은 백엔드 기준으로 정한다. 화면의 ‘숨김 완료’ 이벤트가 필요하면 별도 명령 계약을 추가하며 조회 호출이 상태 전환 명령을 대신하지 않게 한다. 정확한 callback·폴링·전환 책임은 프론트와 첫 게임 설계에서 확정한다. 이 부분이 합의되기 전에는 두 측이 각각 제시시간을 독립적으로 계산하지 않는다.

## 5. 인지 훈련 화면 호출 제안

TrainingService도 미구현 제안 이름이다. 공통 회차·저장 요청은 한승우, 게임별 상태·성공 조건은 안성연이 연결한다.

| 행동 | 제안 호출·입력 | 출력·GUI 처리 |
|---|---|---|
| 훈련 선택·시작 | startTraining(userId, gameId, stageId) | 초기 TrainingView, 스테이지 표시 |
| 진행 조회 | getTrainingView(sessionId) | 현재 단계·힌트/시도 수·시간제한 여부 |
| 입력 | submitTrainingInput(sessionId, stepId, input) | 판정·갱신된 화면, 게임별 성공/실패 확인 |
| 힌트 | requestHint(sessionId, stepId) | 허용된 힌트와 갱신된 사용 횟수 |
| 재도전 | retryStage(sessionId, stepId) | 합의한 초기화 규칙을 적용한 TrainingView |
| 스테이지 완료 | finishTrainingStage(sessionId, stepId) | 저장된 완료 결과·지급 보상·다음 단계 가능 여부 |
| 취소 | cancelTraining(sessionId) | 취소 상태, 화면 이동 |

게임별로 지원하지 않는 동작은 화면에서 숨기거나 비활성화한다. 무제한 시간은 remainingMillis=-1로 표현한다. 보상은 저장 성공 후 백엔드 반환값으로만 표시하고, 완료 버튼 반복 입력이 보상을 중복 지급하지 않게 한다. 재도전·완료 반복 요청의 허용/거부·같은 결과 반환 정책은 담당자와 확정한다.

## 6. 지식학습 화면 호출 계약

PR #5의 객체 기반 API를 사용한다. 지식퀴즈 패널은 `PracticeService(FileRepository)`를 통해 상식 문항을 출제하고 완료 결과를 저장한다. 기존 학습·복습 API의 세부 계약은 [지식학습 계약](practice_1step_contract.md)에 있다.

| 행동 | 공개 호출 | 입력·반환 계약 |
|---|---|---|
| 테스트 시작 | startTest(userId, count, timeLimitSeconds) | PracticeSession 반환 |
| 지식퀴즈 시작 | startQuiz(userId, maxQuestions) | 문제은행에서 최대 maxQuestions개를 출제하고 시간 제한 없는 PracticeSession 반환 |
| 학습 시작 | startLearning(userId, area, difficulty, count, timeLimitSeconds) | 지식 분야 String·난이도 int 1~5, PracticeSession 반환 |
| 오답 복습 시작 | startReview(userId, count, timeLimitSeconds) | 사용자별 최신 오답 기준 PracticeSession 반환 |
| 현재 문제 | getCurrentQuestion(session) | 정답·해설 없는 QuestionView. 완료·취소 시 null |
| 진행·종료 확인 | getProgress(session) | SessionProgress: status·timedOut·문항 수·remainingSeconds |
| 답안 제출 | submitAnswer(session, questionId, answer) | answer String. TEST는 null, LEARNING/REVIEW는 Feedback |
| 조기 완료 | finishEarly(session) | COMPLETED, 계산 결과 조회 가능 |
| 취소 | cancel(session) | CANCELLED, 결과 조회 불가 |
| 결과 계산 | getResult(session) | 완료 회차의 ResultSnapshot. 저장 성공을 의미하지 않음 |
| 완료 회차 저장 | saveResult(session) | 결과와 제출한 답안을 저장. IOException 발생 시 같은 회차로 재시도 |
| 지난 지식퀴즈 결과 | getSavedTests(userId) | 해당 사용자의 완료한 TEST 결과 목록을 최신순으로 반환 |

객관식 답은 1 기반 보기 번호다. 단답형·순서형도 String 한 개를 사용한다. 제한 시간과 남은 시간은 초, 제한 0은 무제한·남은 시간 -1이다. GUI는 시간 표시만 변환하고 종료는 백엔드의 상태를 따른다.

GUI는 반환된 세션 객체를 보관한다. 제출 후 진행 상태를 확인해 완료면 계산 결과, 취소면 화면 이동, 진행 중이면 다음 문제를 표시한다. 정답 포함 문제은행과 사용자별 이력은 백엔드가 처리한다. 출제용 파일 읽기, 저장, 이력 조회는 화면 스레드 밖에서 실행한다.

## 7. 결과·기록·추천 화면의 입력·반환 초안

| 화면 | 입력 | 반환·표시할 데이터 | 담당·상태 |
|---|---|---|---|
| 지식퀴즈 기록 목록 | userId | getSavedTests(userId)의 `List<KnowledgeResult>`, 완료한 퀴즈를 최신순으로 표시 | 기본 앱에 연결 |
| 지식 회차 상세 | sessionId | getAnswerRecords(sessionId)의 문항별 기록, 출제 순서 | 목표 계약 |
| 측정 기록 | userId·gameId·기간 등 | 측정 결과·정답 수/응답시간/최고 난이도, 점수 산출 상태 | 이도하·한승우·안성연, 공개 메서드 미확정 |
| 훈련 진도 | userId·gameId | 완료 스테이지·최고 기록·힌트/시도·보상 | 이도하·한승우·안성연, 미구현 |
| 추천 | userId | 추천 영역·훈련 gameId·시작 난이도·이유, 기록 부족 구분 | 정명권, 산식·공개 메서드 미확정 |
| 재평가 비교 | userId·이전/새 평가 ID | 같은 게임·난이도·정책 조건의 지표와 비교 가능 여부 | 정명권·이도하·관련 담당자, 미구현 |

기록이 없으면 빈 목록·안내를 표시한다. 점수 미산출이나 비교 불가는 0점·능력 저하로 표시하지 않는다. 점수는 게임 수행 지표이며 IQ로 표현하지 않는다.

## 8. 중복 요청·실패·스레드 처리

- GUI는 제출·시작·완료 요청 중 해당 버튼을 잠그고 회차별 상태 변경 요청을 순서대로 처리한다. 백엔드도 sessionId·입력 식별자·현재 상태를 검사한다.
- 늦게 도착한 응답의 회차·입력 대상이 현재 화면과 다르면 현재 화면을 덮어쓰지 않는다. 사용자 변경·취소 후 응답도 같은 기준으로 처리한다.
- GUI 표시 타이머는 백엔드 상태를 보여주는 용도다. 시간의 최종 판정·난이도·보너스는 백엔드가 계산한다.
- 오래 걸리는 서비스 호출은 Swing EDT 밖에서 수행하고 화면 갱신은 EDT에서 한다. 동일 회차에 여러 상태 변경 호출을 동시에 보내지 않는다.
- IllegalArgumentException은 잘못된 입력/선택·지식 문제 부족 안내, IllegalStateException은 현재 상태 재조회와 진행/종료 상태 안내로 처리한다. 같은 예외라도 원인별 안내를 구분한다.
- IOException은 저장·조회 실패로 안내한다. 저장 실패 상태에서는 성공 화면으로 넘어가지 않고 회차 데이터를 유지하여 같은 완료 요청을 재시도한다.
- 미구현 UnsupportedOperationException은 기능 준비 중으로 표시하거나 실제 연결을 비활성화한다. 성공한 것처럼 화면을 전환하지 않는다.
- GUI는 서비스에서 받은 정답 판정·허용된 피드백만 표시하며 저장 파일·원본 정답을 직접 읽지 않는다.

## 9. main 반영 계약과 남은 연결

2026-11-10 PR #5의 f1d905e를 최종 검토하고 main에 병합했다. 이전 초안의 sessionId 기반 지식 API·`List<String>` 답안·0 기반 보기·지식 밀리초 단위는 현재 계약에서 채택하지 않았다.

| 항목 | main에 반영한 내용 | 남은 업무 |
|---|---|---|
| 사용자 서비스 | UserService의 등록·조회와 저장소 주입을 2단계 작업에서 검증 | 실제 파일 저장소와 기본 실행 연결 |
| 지식 시작·진행 | userId로 시작해 PracticeSession 반환. 조회·제출·조기 완료·취소는 객체 전달 | 프론트 연결과 공급자 조립 |
| 답안·분류 | String, 객관식 1 기반, area String·difficulty int 1~5 | 화면·저장 규격에 같은 표현 적용 |
| 시간·종료 | 초 단위, 무제한 -1, COMPLETED + timedOut 또는 CANCELLED. 조회도 만료 반영 | GUI 표시/폴링·입력 잠금 연결 |
| 결과·사용자 | ResultSnapshot에 userId·sessionId·답안 목록 포함 | 이도하 저장 모델 매핑·저장 성공/실패·재조회 |
| 계약 검사 | 로컬 컴파일·UserCheck·44개 계약 검사, JDK 21 CI 성공 | 전체 GUI·파일 저장 통합 검증 |
| 인지 측정 | startMeasurement/updateMeasurementProgress/getMeasurementProgress는 명시적 미구현 | 안성연의 게임별 입력·판정·진행 타입과 연결 |

지식 계약 반영은 팀 전체 1단계 완료나 실제 저장·인지 게임 완성을 의미하지 않는다. 프론트는 정답 없는 표시 데이터만 사용하고 ResultSnapshot을 저장 성공 응답으로 취급하지 않는다.

## 10. 검토 완료 조건

- [x] 화면 행동·입력·반환·오류·담당을 초안으로 작성했다.
- [x] 실제 사용자 틀·팀원 코드·미구현 제안 API를 구분했다.
- [ ] 프론트가 필요한 화면 데이터·호출 순서를 확인했다.
- [ ] 첫 게임 쌍·제시/입력 단계·입력 식별자·종료·재도전 계약을 확정했다.
- [x] 백엔드 지식 API·String 답안·1 기반 보기·초 단위 시간을 PR #5 계약에 맞췄다. 프론트의 실제 호출 검토·연결은 별도다.
- [ ] 저장 실패·중복 클릭·늦은 응답·사용자 변경 처리를 함께 확인했다.
- [ ] 샘플 데이터로 화면 연결 후 실제 서비스와 통합 검증했다.

초안 작성 완료와 팀 합의·동작 검증 완료는 구분한다. 관련 문서: [개발환경·실행](개발환경_및_빌드실행.md), [1단계 설계안](두뇌교실_백엔드_1단계_설계안.md), [공통 개발규칙](백엔드_공통_개발규칙.md).
