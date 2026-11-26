# 두뇌 성장 교실 프로젝트 구조·아키텍처·저장 스키마

## 1. 시스템 개요

두뇌 성장 교실은 Java Swing 데스크톱 애플리케이션이다. `FrontendApp`이 창과 서비스를 구성하고, UI·서비스·도메인·로컬 저장소가 한 JVM 안에서 동작한다. 기본 실행 경로에는 별도 웹 서버, REST API, 원격 데이터베이스가 없다.

실제 영구 저장소는 RDBMS가 아니라 사용자 홈의 `.brainclassroom` 디렉터리에 있는 UTF-8 버전형 TSV 파일이다. 아래 DB 스키마는 이 파일 저장 구조를 설명하고 다른 저장소로 옮길 때 참고하도록 관계형 개념으로 정리한 논리 스키마이며, 현재 실행 중 생성되는 SQL 테이블은 아니다.

## 2. 저장소 계층 구조

```text
Brain_training/
├── frontend/
│   ├── src/brainclassroom/frontend/       Swing 창, 화면, 입력·표시, 화면 전환
│   ├── src/brainclassroom/onboarding/     시작 테스트, 프로필 어댑터, 결과·기록 연결
│   ├── resources/                         기본 지식 문제은행
│   ├── scripts/                           Windows·Bash 빌드, 실행, 검사 스크립트
│   ├── checks/                            프론트·시작 흐름 통합 검사
│   └── docs/                              화면 흐름, UI·코드 구조 문서
├── src/brainclassroom/
│   ├── model/                             사용자·문제·회차·결과·저장 계약과 파일 저장 구현
│   └── service/                           사용자·교실·퀴즈·공간 측정 업무 규칙
├── game/                                  6개 학습 게임, 퍼즐·세션·공통 Swing UI
│   └── resources/fonts/                   게임 UI 글꼴
├── checks/                                백엔드 모델·서비스 검사
└── docs/                                  요구·설계·저장 계약 문서
```

## 3. 아키텍처

```mermaid
flowchart LR
    U[사용자] --> UI[FrontendApp · Swing 화면]
    UI --> APP[화면 흐름·응용 서비스]
    APP --> SVC[UserService · ClassroomService<br/>StarterAssessmentService · MeasurementService]
    APP --> GAME[game 모듈<br/>게임 화면 · 세션 · 퍼즐 규칙]
    SVC --> DOMAIN[도메인 모델·결과 객체]
    GAME --> DOMAIN
    SVC --> REPO[FileRepository 계약]
    REPO --> TXT[TextFileRepository]
    TXT --> FILES[(사용자 홈/.brainclassroom<br/>UTF-8 버전형 TSV)]
```

### 계층별 책임

| 계층 | 주요 코드 | 책임 |
|---|---|---|
| 표현 계층 | `FrontendApp`, `UserSelectionPanel`, `OnboardingPanel`, `HomePanel`, 결과 패널 | 사용자 입력, 화면 표시, `CardLayout` 기반 화면 전환, 게임 진입 |
| 응용·서비스 계층 | `UserService`, `ClassroomService`, `StarterAssessmentService`, `MeasurementService` | 프로필 등록, 테스트 진행·채점, 추천·완료 기록, 공간 측정 흐름 조정 |
| 게임 계층 | `game/`의 게임 패널, 퍼즐, 세션, `EmbeddedGameLauncher` | 실시간 퍼즐 생성, 정답 판정, 시간·난이도·게임 완료 처리 |
| 도메인 계층 | `User`, `StudentCard`, `StarterAssessmentRecord`, `LocalTrainingRecord`, `MeasurementResult` 등 | 식별자, 상태, 분야, 결과의 유효성·불변 조건 정의 |
| 저장소 계층 | `FileRepository`, `TextFileRepository` (`SessionStatus.java` 내부) | 저장 계약, TSV 파싱·검증, 파일 저장·복구 |

### 주요 실행 흐름

1. `FrontendApp`이 `.brainclassroom`을 사용하는 `TextFileRepository`와 서비스를 구성한다.
2. 학원생 선택·등록 화면이 `UserService`를 통해 프로필을 읽고 저장한다.
3. `OnboardingPanel`이 `StarterAssessmentService`를 호출해 6개 분야 테스트를 진행하고, `StarterAssessmentStore`가 완료 결과를 저장한다.
4. 교실에서 분야·게임을 고르면 `EmbeddedGameLauncher`와 `TrainingGameFlowPanel`이 실제 게임 화면과 세션을 시작한다.
5. `ClassroomService`가 완료한 테스트·학습 결과를 저장하고, 교실은 최신 시작 테스트 결과와 게임별 기록을 다시 읽어 표시한다.
6. 별도 회전 도형 측정은 `SpatialMeasurementPanel` → `MeasurementService` → `RotatingShapeGame` 경로로 진행되며 시작 테스트 점수와 분리 저장된다.

UI는 주로 표시와 입력을 담당하며, 문제 생성·채점·시간·난이도 규칙은 서비스나 게임 도메인이 담당한다. 파일 저장을 여러 개 함께 바꿔야 할 때는 `.pending-write.txn` 저널을 사용해 다음 접근 시 복구한다. 저장소의 `synchronized`는 한 저장소 인스턴스 내부만 보호하며, 프로세스 간 잠금이나 데이터베이스 트랜잭션을 뜻하지 않는다.

## 4. 논리 DB 스키마

아래 표는 현재 TSV 행을 관계형 구조로 해석한 논리 모델이다. `PK`, `FK`, `UNIQUE`는 향후 SQL로 옮길 경우의 권장 키이며, 현재 파일 저장소에는 DB 엔진의 제약 조건이 아니라 코드의 ID·참조 검증이 적용된다.

### 핵심 사용자·테스트·게임 엔터티

| 엔터티 | 논리 컬럼 | 관계·제약 | 현재 파일 |
|---|---|---|---|
| `users` | `user_id`, `name`, `grade` | PK: `user_id` | `users.txt` |
| `student_cards` | `user_id`, `slot`, `age`, `gender`, `avatar`, `birth_date` | PK/FK: `user_id` → `users`; UNIQUE: `slot`; `birth_date` nullable | `student-cards.txt` |
| `starter_assessments` | `assessment_id`, `user_id`, `completed_at` | PK: `assessment_id`; FK: `user_id` → `users`; 한 회차에 분야 상세 6건 | `starter-assessments.txt`의 반복 행으로 저장 |
| `starter_assessment_areas` | `assessment_id`, `area_id`, `title`, `correct_count`, `attempted_count`, `correct_response_millis`, `reached_difficulty`, `raw_score`, `score_method` | PK: (`assessment_id`, `area_id`); FK: `assessment_id` → `starter_assessments` | `starter-assessments.txt`의 한 행이 분야 한 건 |
| `area_game_results` | `result_id`, `user_id`, `completed_at`, `area_id`, `title`, `correct_count`, `attempted_count`, `correct_response_millis`, `reached_difficulty`, `raw_score`, `score_method` | PK: `result_id`; FK: `user_id` → `users` | `area-game-results.txt` |
| `local_training_records` | `record_id`, `user_id`, `area_id`, `completed_at`, `score`, `correct_count`, `end_reason` | PK: `record_id`; FK: `user_id` → `users`; `score` nullable | `local-training-records.txt` |
| `measurement_results` | `session_id`, `user_id`, `game_id`, `area`, `status`, `started_at`, `ended_at`, `end_reason`, `difficulty_at_start`, `highest_difficulty`, `correct_count`, `incorrect_count`, `unanswered_count`, `score_status`, `score_value`, `policy_version`, `reassessment_of_session_id` | PK: `session_id`; FK: `user_id` → `users`; `score_value`·`reassessment_of_session_id` nullable | `measurement-results.txt` |
| `measurement_answers` | `session_id`, `problem_id`, `game_id`, `area`, `difficulty_at_presentation`, `submitted_input`, `outcome`, `response_millis`, `error_type`, `rule_version` | PK: (`session_id`, `problem_id`); FK: `session_id` → `measurement_results`; 선택·응답 정보는 nullable 가능 | `measurement-answers.txt` |

시작 테스트 결과 파일은 정규화된 SQL처럼 회차 헤더와 분야 상세 파일로 분리되어 있지 않다. 한 행에 `assessment_id`, 사용자·완료 시각, 분야 결과가 함께 들어가며, 한 회차당 6개 분야 행을 저장하고 읽을 때 ID 기준으로 묶는다.

### 확장·분리된 지식 문제 저장

코드에는 지식 문제은행과 지식퀴즈 저장 모델도 있다. 이는 시작 테스트의 실시간 생성 문제와 다른 데이터 경로다. 지식퀴즈는 문제은행에서 기존 문항을 읽으며, 현재 기본 교실 화면의 주 진입 흐름과는 분리된 서비스다.

| 엔터티/자료 | 주요 컬럼·내용 | 현재 파일 |
|---|---|---|
| `knowledge_questions` | `question_id`, 분야, 난이도, 문항, 유형, 보기, 정답, 해설 | 기본 `frontend/resources/knowledge-questions.txt`; 사용자 파일이 있으면 `.brainclassroom/knowledge-questions.txt` 사용 |
| `knowledge_results` | `session_id`, `user_id`, 활동 유형, 상태, 시작·종료, 시간초과, 배정·응답·정답 수, 점수 상태 | `knowledge-results.txt` |
| `knowledge_area_assignments` | `session_id`, 분야, 배정 문항 수 | `knowledge-area-assignments.txt` |
| `knowledge_answers` | `session_id`, `question_id`, 분야, 난이도, 제출 답, 정오답, 제출 시각 | `knowledge-answers.txt` |
| 설정 자료 | 게임 ID, 난이도, 제한시간·출제 설정 등 | `measurement-configs.txt` |

## 5. 물리 저장 형식과 무결성

- 저장 디렉터리: `Path.of(System.getProperty("user.home"), ".brainclassroom")`.
- 파일 형식: UTF-8 TSV. 첫 줄은 `#brainclassroom`, 파일 종류, 버전을 담은 헤더다. 구분 문자·개행 등은 필드 이스케이프 규칙을 적용한다.
- 무결성: 파일 종류·버전·필드 수, 중복 ID, 사용자 참조, 회차별 상세 집계가 파싱 시 검증된다.
- 단일 파일 저장: 임시 파일에 쓴 뒤 교체 이동을 시도한다.
- 여러 관련 파일 저장: 저널을 기록해 중단 뒤 복구한다.
- 운영상 주의: 사용자별 데이터는 로컬 PC에만 있으며, 서버 동기화·다중 장치 동기화·SQL 질의 기능은 현재 제공하지 않는다.

## 6. 경계와 비목표

- 이 문서의 핵심 앱은 웹앱이 아니라 Swing 데스크톱 프로그램이다.
- 테스트·학습게임·추가 회전 측정은 각각 다른 회차 및 점수 체계를 사용한다.
- 전체 테스트의 육각형 그래프는 최신 완료 전체 테스트 한 회차를 기준으로 하며, 개별 게임 기록을 합쳐 만들지 않는다.
- `checks/`와 `frontend/checks/`는 검증 코드이고 배포 런타임 데이터베이스가 아니다.
