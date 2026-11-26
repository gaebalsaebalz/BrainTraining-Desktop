# 백엔드 공통 enum·User·UserService 초안

기획안을 반영한 문서 PR #4의 1단계 설계 개정안에 맞춘 공통 코드다. 초기 Draft PR #3과 같은 소스를 `feat/backend/1-common-models`에서 검토·반영한다. 인지 측정·인지 훈련·지식학습을 구분한다. 이번 범위는 데이터·메서드 계약이며 실제 사용자 서비스 동작 완료를 뜻하지 않는다.

## 파일

`src/brainclassroom/model/`에 다음 파일이 있다.

| 파일 | 의미 |
|---|---|
| `CognitiveArea.java` | 인지 게임의 수학·논리추론·공간지각·기억·주의집중·사고전환 6개 영역 |
| `Difficulty.java` | 인지 게임 난이도 LEVEL_1~LEVEL_5 |
| `GameMode.java` | 인지 게임의 MEASUREMENT·TRAINING |
| `QuestionType.java` | 지식퀴즈의 객관식·단답형·순서형 |
| `ActivityType.java` | 지식 문제의 테스트·학습·복습 활동 초안 |
| `SessionStatus.java` | 진행 중·완료·취소 |
| `User.java` | 사용자 ID·이름·학년, 생성자 검증과 getter |

`src/brainclassroom/service/UserService.java`에는 사용자 서비스의 메서드 틀이 있다.

## 사용 예

```java
import brainclassroom.model.CognitiveArea;
import brainclassroom.model.Difficulty;
import brainclassroom.model.GameMode;
import brainclassroom.model.User;

User user = new User("sample-user-1", "홍길동", 3);
String userId = user.getUserId();
CognitiveArea area = CognitiveArea.MEMORY;
Difficulty difficulty = Difficulty.LEVEL_1;
GameMode mode = GameMode.MEASUREMENT;
```

`sample-user-1`은 예시 ID이며 ID 생성 규칙을 확정하는 값이 아니다.

## 인지 게임과 지식학습의 타입 구분

| 인지 영역 값 | 의미 |
|---|---|
| MATH | 수학능력 |
| LOGICAL_REASONING | 논리추론능력 |
| SPATIAL_PERCEPTION | 공간지각능력 |
| MEMORY | 기억력 |
| ATTENTION | 주의집중력 |
| COGNITIVE_FLEXIBILITY | 사고전환능력 |

- `GameMode.MEASUREMENT`는 측정, `GameMode.TRAINING`은 인지 훈련이다.
- `Difficulty.LEVEL_1`~`LEVEL_5`는 인지 게임용이다. 지식퀴즈의 난이도·분야는 별도로 합의한다.
- `ActivityType`은 지식 문제 회차용이며 TEST 지원 여부와 REVIEW 범위는 미확정이다.
- `QuestionType`은 지식 문제 표현이다. 블록 제거·로봇 명령·선로 배치 같은 게임 조작을 이 enum에 강제로 맞추지 않는다.
- enum의 `ordinal()`을 저장 코드나 난이도 숫자로 사용하지 않는다. 저장 규격은 별도 합의한다.
- 기존 `CognitiveArea.LOGIC`, `PROBLEM_SOLVING`과 `Difficulty.EASY`, `NORMAL`, `HARD`는 제거되었다. 기존 호출자는 새 영역과 1~5단계를 명시적으로 선택해야 하며 3단계를 5단계로 자동 변환하지 않는다.
- 이번 변경은 공통 타입만 정의한다. 시간 보너스·자동 난이도 조절·측정 결과·훈련 실행은 후속 작업이다.

## User 계약

- `userId`, `name`: null, 빈 문자열, 공백·탭·줄바꿈만 있는 문자열을 거부한다.
- `grade`: 1~6만 허용한다.
- 잘못된 값은 `IllegalArgumentException`으로 전달한다.
- 문자열은 검증 후 원문 그대로 보관한다. 앞뒤 공백을 자동 제거하지 않는다.
- 필드는 `private final`이며 getter만 제공한다.
- ID는 외부에서 받으며 클래스가 생성하거나 중복 여부를 조회하지 않는다.
- 사용자 식별은 `getUserId()`로 한다. 이름만으로 동일 사용자를 판단하지 않는다.
- 프로필 수정이나 ID 기반 `equals`/`hashCode` 정책은 이번 초안에서 추가하지 않았다.

## UserService 계약과 현재 상태

패키지는 `brainclassroom.service`를 사용한다. 아래 메서드는 모두 `throws IOException`을 선언한다.

| 메서드 | 반환 타입 | 2단계에서 구현할 동작 |
|---|---|---|
| `createUser(String name, int grade)` | `User` | 입력 검증·ID 생성·저장 후 사용자 반환 |
| `getUsers()` | `List<User>` | 사용자 목록, 없으면 빈 목록 반환 |
| `findUser(String userId)` | `Optional<User>` | ID로 조회, 없으면 빈 Optional 반환 |

**현재는 세 메서드 모두 `UnsupportedOperationException("2단계에서 구현")`을 던진다.** 아직 ID 생성, 서비스 입력 검증, 파일 저장·조회는 수행하지 않는다. 빈 목록이나 임시 사용자를 성공 결과로 반환하지 않는다. 프론트는 메서드 서명을 참고할 수 있으며, 실제 사용자 기능 연결은 2단계 구현 후 진행한다.

## 검토할 사항

- `brainclassroom.model`, `brainclassroom.service`는 기존 설계안의 제안 패키지다. 실제 프로젝트 구조와 맞춰 확정한다.
- 공통 개발 기준은 JDK 21 LTS·UTF-8이며 `javac --release 21`로 컴파일한다. 기존 초안이 Java 8 문법 범위라는 사실과 팀의 빌드 기준은 구분한다. 상세 환경과 GUI 계약은 문서 PR #4에서 검토한다.
- 앞뒤 공백 정규화, ID 생성 방식, 프로필 수정 요구는 팀 검토 후 결정한다.
- `UserService` 실제 처리, 파일 저장·조회, GUI 연결은 다음 작업 범위다.

## 컴파일·검사

JDK가 PATH에 설정된 PowerShell에서 저장소 루트(src, checks가 있는 위치)를 현재 위치로 두고 실행한다.

```powershell
New-Item -ItemType Directory -Force -Path build/manual | Out-Null
$draftSources = @(Get-ChildItem -LiteralPath src,checks -Filter '*.java' -Recurse -File |
    Select-Object -ExpandProperty FullName)
javac --release 21 -encoding UTF-8 -d build/manual $draftSources
if ($LASTEXITCODE -ne 0) { throw '컴파일 실패' }
java '-Dfile.encoding=UTF-8' -cp build/manual brainclassroom.model.UserCheck
if ($LASTEXITCODE -ne 0) { throw '검사 실패' }
```

검사는 모든 정상 학년과 getter, 필수 문자열 누락·공백, 잘못된 학년 경계값, 같은 이름의 다른 ID 보존을 확인한다. enum 6개와 `UserService`도 함께 컴파일한다. `UserCheck`는 `User`의 검증이며 서비스 실제 동작을 검증하는 테스트는 아니다. `build/`는 생성 결과이므로 저장소에 올리지 않는다.

실제 확인 결과(2026-11-10): `javac 25.0.2`의 `--release 21 -encoding UTF-8`로 컴파일하고 동일 도구 묶음의 Java 25 런타임에서 `UserCheck`를 실행했다. JDK 21 런타임에서 직접 실행한 검증이나 전체 GUI·저장 기능 검증은 아니다. UserService의 세 메서드는 여전히 미구현 틀이다.
