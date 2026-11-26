# Practice 1단계 GUI·입출력·상태 계약 (PR #5)

## 범위와 결정
- **공개 GUI API: `PracticeSession` 객체 방식**. 회차를 시작한 화면은 반환된 세션 객체를 보관해 조회·제출·종료에 전달한다. 세션 ID만으로 조회하는 레지스트리/API는 이번 단계에서 만들지 않는다.
- **GUI에서 정답/전체 이력 전달 금지**. `PracticeService.PracticeDataProvider`는 백엔드 데이터 계층이 구현하며 사용자별 문제은행과 오래된 순의 *해당 사용자* 답안 이력만 제공한다. GUI는 로그인/사용자 선택 기능에서 얻은 `User.getUserId()`만 전달한다. 실제 파일 I/O, 사용자 확인, 문제은행 및 이력 저장은 2단계.
- `PracticeService()` 기본 생성자는 아직 provider가 없는 1단계 모드이다. 이때 userId만 받는 GUI 시작 메서드는 `UnsupportedOperationException`을 명시적으로 던진다. 정답을 포함한 `List<Question>`을 받는 시작 오버로드는 백엔드 조립 계층/검증 코드 전용이다.
- 인지 측정 게임, 실제 영속화, GUI 화면, 사용자 인증은 이 PR에서 구현하지 않는다.

## GUI 호출 예시 (2단계 provider 연결 이후)
```java
String userId = selectedUser.getUserId(); // 로그인/사용자 선택 계층
PracticeService service = new PracticeService(clock, random, dataProvider); // 백엔드 조립 계층
PracticeSession session = service.startLearning(userId, "언어", 2, 10, 300);
QuestionView question = service.getCurrentQuestion(session); // 정답/해설 없음
SessionProgress progress = service.getProgress(session);
PracticeSession.Feedback feedback = service.submitAnswer(session, question.getId(), "2");
if (service.getCurrentQuestion(session) == null) {
    PracticeSession.ResultSnapshot result = service.getResult(session); // 계산 결과, 아직 저장 아님
}
// 사용자 조기 완료: service.finishEarly(session); 이후 getResult(session) 가능
// 사용자 취소: service.cancel(session); 이후 getResult(session)은 IllegalStateException
```
`startTest(userId, count, timeLimitSeconds)`, `startReview(userId, count, timeLimitSeconds)`도 같은 패턴을 따른다. 진행 중 화면은 `getCurrentQuestion(session)`, `getProgress(session)`을 다시 조회하고, 최종 상태는 백엔드가 판정한다.

## 지식 답안·분야·난이도
- `QuestionType`: 공통 `CHOICE`, `SHORT_ANSWER`, `SEQUENCE`.
- 답안: `String` 한 개. 지식 `area: String`, `difficulty: int`는 1~5. 인지 게임 전용 `CognitiveArea`/`Difficulty` enum과 구분한다.
- 객관식: **1 기반** 보기 번호, 예를 들어 3개 보기라면 `"2"`는 정상, `"0"`, `"4"`, `"abc"`는 형식 오류.
- 단답형: `"Blue Whale"`에 대한 `"  blue   whale "`은 정답(앞뒤·중복 공백/대소문자 무시). `"shark"`는 유효한 오답, `""`와 공백 문자열은 형식 오류.
- 순서형: 정답 저장 예 `"38164"`; `"38164"`, `"3,8,1,6,4"`, `"3 8 1 6 4"`는 정상. `"3,8,1,4,6"`은 유효한 오답. `"3,8,1,6"`(누락), `"3,8,1,6,6"`(중복/필요 숫자 누락), `"3,,8,1,6,4"`는 형식 오류. 현재 순서형은 **한 자리 숫자 토큰**의 순서를 정하는 방식이며 다자리 토큰/문자열 배열은 2단계 요구사항 확정 후 확장한다.
- 잘못된 입력은 `submitAnswer`에서 `IllegalArgumentException`. 정상 형식의 틀린 답은 기록에 `correct=false`로 남기고 다음 문제로 진행.
- `TEST`는 즉시 피드백 `null`, `LEARNING/REVIEW`는 `Feedback` 반환. 단답형·순서형·객관식 모두 정답 정보는 `QuestionView`에 포함되지 않는다.

## 시간/상태/종료 규칙
- `timeLimitSeconds`: 초 단위, 0이면 무제한. `SessionProgress.remainingSeconds`: 초 단위, 무제한 -1, 시간이 만료되거나 종료되면 제한 회차는 0.
- `Instant`/백엔드 `Clock`으로 실제 만료 판정. GUI의 분:초 변환 및 표시 타이머는 **표시 전용**이다. GUI 시계가 0을 보여도 백엔드 조회/제출 결과로 상태를 확정한다.
- `getStatus/getProgress/getCurrentQuestion/submitAnswer/getResultSnapshot`이 만료를 반영. 만료 = `COMPLETED + timedOut=true`, 완료 시 결과 조회 가능. 취소는 `CANCELLED`.
- 최종 결과 `getResult`는 `COMPLETED`만 가능; 진행/취소 시 `IllegalStateException`.

| 발생 상황 | 상태 | 현재 문제 | 결과 조회 |
| --- | --- | --- | --- |
| 마지막 문제 제출 | `COMPLETED`, `timedOut=false` | `null` | 가능 |
| `finishEarly` | `COMPLETED`, `timedOut=false` | `null` | 가능 (미제출은 오답 취급) |
| 제한 시간 만료 | `COMPLETED`, `timedOut=true` | `null` | 가능 (미제출은 오답 취급) |
| `cancel` | `CANCELLED` | `null` | 불가 |

종료 후 `submitAnswer`, 중복 `finishEarly`/`cancel`는 `IllegalStateException`. 제출 문제 ID 불일치와 답안 형식 오류는 `IllegalArgumentException`. 검증 실패한 답안은 답안 목록/진행도에 추가하지 않는다.

## 사용자·회차 식별자 / 저장 담당 연결
- `PracticeSession.getUserId()`/`getId()`: 사용자/회차 식별자.
- `PracticeSession.ResultSnapshot.getUserId()`/`getSessionId()`/`getAnswerRecords()`: 이도하 님의 저장 계층으로 전달할 사용자·회차·문항별 결과 묶음. `AnswerRecord`는 세션 소속의 문항 기록이며, 레코드마다 중복 `userId/sessionId`를 저장하지 않는다.
- `ResultSnapshot`은 **메모리 계산이 완료된 스냅샷**이며 **파일/DB 저장 성공을 뜻하지 않는다**. 저장 계층의 영속화 응답, 이력 재조회, 사용자 조회 및 실패 처리는 2단계에서 통합한다.

## 인지 측정 미구현
`startMeasurement(String,CognitiveArea,Difficulty,int,int)`,
`updateMeasurementProgress(String,int)`,
`getMeasurementProgress(String)`은 입력 검증 후 **`UnsupportedOperationException`**. 실제 게임 입력/판정/단계별 결과 서명은 안성연 님과 2단계에서 협의한다. `SessionProgress.getTotalSteps/getCompletedSteps` 별칭은 측정 구현 완료를 의미하지 않는다.

## 검사 방법 (JDK 21, 추가 테스트 프레임워크 없음)
PowerShell, 저장소 루트에서 실행:
```powershell
$src = @(Get-ChildItem .\src\brainclassroom -Filter *.java -Recurse | ForEach-Object FullName)
$dest = Join-Path $env:TEMP 'brainclassroom-practice-check'
New-Item -ItemType Directory -Force $dest | Out-Null
javac -encoding UTF-8 -Xlint:all -d $dest $src .\checks\PracticeContractCheck.java
if ($LASTEXITCODE -ne 0) { throw "compile failed" }
java -cp $dest checks.PracticeContractCheck
if ($LASTEXITCODE -ne 0) { throw "checks failed" }
```
검증 시나리오: 객관식/단답형/순서형 채점 및 형식 오류, 정상 제출/마지막 완료/조기 종료, 취소, 모의 Clock으로 시간 초과, userId/sessionId 전달, 오답 복습 최신 기록 선택, provider 미연결과 인지 측정 미구현 예외. 원격/통합 테스트 실행 증거는 별도로 기록한다.
