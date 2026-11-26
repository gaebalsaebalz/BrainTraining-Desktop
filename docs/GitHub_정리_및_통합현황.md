# GitHub 예전 Java·설명 문서 삭제 및 백엔드 통합 현황

확인일: 2026-11-10 · 저장소: won04066/Brain_training

## 적용한 요청

main에 잘못 올라온 예전 Java와 한승우의 PR #5 최신 코드를 구분했습니다. 사용자가 삭제 목록을 확인하고 진행을 승인했으며, 1-practice-models도 삭제 대상 브랜치에 포함했습니다. 처음 제안했던 legacy 보관은 취소했습니다.

## 삭제한 파일

아래 6개는 각 브랜치의 저장소 루트에서 삭제했습니다.

```text
AnswerRecord.java
PracticeService.java
PracticeSession.java
Question.java
QuestionView.java
SessionProgress.java
```

PR #6에서 legacy/practice-prototype로 옮겼던 같은 파일도 제거했습니다. Git 과거 이력과 삭제 전 로컬 bundle 백업은 유지합니다.

사용자가 추가로 삭제를 승인한 아래 설명 문서 2개도 main·백엔드·문서 브랜치에서 삭제했습니다. main의 DOCX 삭제 커밋은 `81646a8`이며 PR #6의 docs/references 복사본과 전용 안내 파일도 제거했습니다.

- 브레인마사지_팀원2_전체_클래스_변수_메서드_정리.docx
- 팀원2 코드 설명.docx

현재 개발계획·설계안과 외부에서 제공된 두뇌_성장_교실_기획안.docx는 이번 설명 문서 삭제 대상이 아닙니다.

## 브랜치별 결과

| 브랜치 | 처리 |
|---|---|
| main | 예전 Java/DOCX 삭제 후 공통 PR #7(df1b1f6), 지식학습 PR #5(af05c18) 병합 완료 |
| feat/backend/1-common-models | Java 6개·DOCX 2개 삭제, 공통 코드·JDK21 안내를 PR #7로 main에 병합 |
| feat/backend/1-storage-models | Java 6개·DOCX 2개 삭제, 공통 코드 보존 |
| feat/backend/1-game-contracts | Java 6개·DOCX 2개 삭제, 공통 코드 보존 |
| feat/backend/1-practice-models | 보완 커밋 f1d905e의 계약·사용자 연결·검사를 최종 검토해 PR #5 main 병합 완료 |
| docs/backend-plan | Java 6개·DOCX 2개 삭제, 보관 안내를 현재 결과로 수정 |
| chore/repository-cleanup | legacy·DOCX 참고자료 복사본 제거. 협업 안내만 PR #6에서 검토 |
| feat/backend/common-models | 원래 중복 파일이 없어 정리 변경 없음. 같은 공통 소스가 PR #7로 반영되어 초기 PR #3도 병합 완료 |
| feat/frontend/integrate-startup-flow | 추가 발견한 별도 영역. Java 6개 삭제안을 로컬에서만 준비. 원격 push는 자동 승인 검토에서 범위 초과로 거절되어 보류. 원격의 Java 6개·DOCX 2개와 frontend 전체·README는 변경 없음 |

main 삭제 이력을 작업 브랜치에 연결하여 이미 main에서 지운 루트 파일이 기능 PR에 중복 삭제로 표시되지 않도록 했습니다. 한승우의 src가 루트 파일의 이동으로 해석되는 Git 충돌은 최신 src를 그대로 유지하여 해결했으며 파일 내용은 바뀌지 않았습니다.

## 보존한 내용과 PR 상태

- 삭제 정리 당시 PR #5의 src·checks가 ee010cb와 동일함을 확인하고 보존했습니다. 이후 한승우가 사용자 연결·공급자/API·계약 문서·검사를 보완한 f1d905e를 최종 검토해 main에 병합했습니다.
- 공통 enum·User·UserService·팀원 소스·현재 설계 문서는 삭제하지 않았습니다. 예전 코드 설명 DOCX 2개는 추가 승인 후 삭제했습니다.
- [공통 코드 PR #7](https://github.com/won04066/Brain_training/pull/7)과 [한승우 PR #5](https://github.com/won04066/Brain_training/pull/5)를 사용자 요청에 따라 검토·병합했습니다. 같은 공통 구현의 초기 PR #3도 병합 완료입니다. 계획·설계는 [문서 PR #4](https://github.com/won04066/Brain_training/pull/4), 저장소 안내는 [PR #6](https://github.com/won04066/Brain_training/pull/6)에서 관리하며 각 PR의 병합 후 main 공통 기준으로 사용합니다.
- [PR #6](https://github.com/won04066/Brain_training/pull/6)은 보관 이동안을 취소했습니다. Java·DOCX 삭제는 별도 승인에 따라 main과 해당 브랜치에 이미 반영했으며, PR #6의 범위는 루트 README·CONTRIBUTING·PR 양식 3개입니다.
- 브랜치 삭제·강제 push·이력 초기화는 하지 않았습니다.

## 확인한 이력

855f077에서 루트 Java 6개와 DOCX 2개가 main에 추가되었고, 이후 83ee7fd를 기준으로 생성한 1단계 브랜치들이 같은 파일을 상속했습니다. 여러 브랜치에서 같은 업로드 시간이 보인 것은 공통 이력을 상속한 결과입니다. 한승우의 ee010cb는 최신 패키지 코드 6개를 src에 추가한 작업입니다. 이번 삭제는 과거 이력을 지우지 않고 별도 삭제 커밋으로 반영했습니다.

## 검증

- 삭제 정리로 제거한 파일은 승인된 루트 Java 6개와 DOCX 2개뿐입니다. 이후 공통 코드/검사/안내 11개 파일을 PR #7로, 지식학습 모델/API/검사/계약/CI 9개 파일을 PR #5로 main에 반영했습니다.
- 승인된 main·백엔드·문서·정리 원격 브랜치에서 Java 6개·DOCX 2개 및 보관 복사본 부재를 확인했습니다. 별도 승인이 남은 프론트 원격 브랜치에는 여전히 Java 6개·DOCX 2개가 있습니다.
- PR #5 최종 main 병합 결과는 검토한 f1d905e의 파일 트리와 동일합니다. 공통 코드와 이전 삭제 결과를 보존했습니다.
- 중복을 삭제한 1-practice-models에서 src·checks Java 15개를 javac 25.0.2의 --release 21 -encoding UTF-8로 컴파일했습니다.
- Java 25에서 UserCheck와 임시 학습 통합 검사를 통과했습니다. 학습·잘못된 답안 거부·테스트·최신 오답 복습·취소·시간 초과·측정 미구현 예외를 확인했습니다.
- JDK 21 런타임 직접 실행·전체 GUI·파일 저장·게임 전체를 검증한 결과는 아닙니다. 최신 Question.java의 기존 끝 공백 1건도 이번 작업에서 바꾸지 않았습니다.
- 추가 DOCX 삭제 전후 src·checks는 그대로이며 Java 소스를 수정하지 않았습니다. 문서 삭제를 이유로 기능 검사를 반복하지 않고 파일 범위·링크·소스 동일성을 확인했습니다.

## 다음 업무

2026-11-10 후속 검토: 공통 PR #7 병합 후 한승우 PR #5에 검토 댓글을 남겼고 보완된 f1d905e를 최종 승인·병합했습니다. 최신 main과 시험 통합 후 Java 16개 컴파일·UserCheck·44개 계약 검사를 통과했으며 JDK 21 GitHub Actions도 성공했습니다. main의 af05c18이 검토 커밋을 포함하고 파일 트리가 같은지 확인했습니다. 객체 기반 GUI API, String/1 기반 답안, 초 단위 시간, 사용자/회차 결과 계약을 채택했습니다. 실제 공급자·저장·인지 측정은 미구현이며 후속 단계입니다.

이도하의 저장/결과 계약과 안성연의 첫 게임 입출력 계약, 프론트의 실제 호출 요구를 받아 나머지 1단계 통합 기준을 확정합니다. 지식학습은 main의 practice_1step_contract.md를 기준으로 연결합니다. 한승우 PR 병합만으로 팀 전체 1단계 완료를 선언하지 않습니다.

팀원은 수정 중인 로컬 작업을 보존한 뒤 자기 브랜치에서 git pull --ff-only로 최신 상태를 받습니다. 로컬이 분기되면 강제 push하지 말고 변경을 확인합니다. 지운 루트 Java를 다시 업로드하지 않습니다.
