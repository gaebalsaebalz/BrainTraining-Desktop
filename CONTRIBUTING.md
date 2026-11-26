# 브랜치 사용과 PR 제출

## 작업 원칙

- 자기 담당 브랜치에서 작업하고 `main`에는 PR 검토 후 병합합니다.
- 공통 타입을 새로 복사하거나 다른 이름으로 재정의하기 전에 공통 담당자와 맞춥니다.
- Java 코드는 `src/brainclassroom/`의 맞는 패키지에, 검사는 `checks/`에, 설명은 `docs/`에 둡니다.
- PR #5의 최신 코드와 겹치는 옛 루트 Java 6개는 삭제합니다. 다른 폴더에 복사해 보관하지 않으며, 과거 내용은 Git 이력에서 확인합니다.
- 다른 담당자의 브랜치에 같은 파일을 반복 업로드하지 않습니다. 공통 변경은 PR로 검토한 뒤 Git으로 가져옵니다.
- 작업 중 브랜치를 삭제·이름 변경하거나 강제 push하지 않습니다. 공통 수정이 필요하면 PR에서 범위를 알립니다.

## 처음 받기: 이도하 담당 브랜치 예시

Git과 JDK 21을 설치한 뒤 PowerShell에서 실행합니다. 한승우·안성연·정명권은 `1-storage-models` 부분을 자기 브랜치 이름으로 바꿉니다.

```powershell
git clone https://github.com/won04066/Brain_training.git
cd Brain_training
git fetch origin
git switch --track origin/feat/backend/1-storage-models
git status
```

이미 저장소와 로컬 브랜치가 있다면 다시 clone하거나 `--track`으로 만들지 않고 `git switch feat/backend/1-storage-models`를 사용합니다. VS Code에서는 저장소 폴더 전체를 열고 왼쪽 아래 브랜치 이름을 확인합니다.

## 매번 작업하고 올리기

작업 시작 전 `git status`로 수정 중인 파일이 없는지 확인합니다. 수정 파일이 남았다면 먼저 자기 작업을 커밋하고 브랜치를 바꿉니다. `git pull --ff-only`가 실패하면 강제 push로 해결하지 말고 분기 상태를 확인합니다.

```powershell
git switch feat/backend/1-storage-models
git pull --ff-only
# 자기 파일 수정 후 컴파일·검사
git status
git diff
git add src/brainclassroom/model/자기파일.java
git commit -m "feat: 1단계 저장 모델과 메서드 계약 정리"
git push origin feat/backend/1-storage-models
```

`git add`의 예시 경로는 실제 수정 파일로 바꿉니다. 본인 작업 파일만 선택하고 `build`·class 파일·개인 IDE 설정은 올리지 않습니다. VS Code에서도 Source Control에서 파일별 Stage → Commit → Push로 같은 작업을 할 수 있습니다.

## PR 만들기와 보완하기

1. GitHub의 Pull requests → New pull request를 엽니다.
2. `base: main`, `compare: 자기 담당 브랜치`를 선택합니다.
3. 제목은 `[백엔드-이름][1단계] 작업 내용` 형식으로 작성합니다.
4. 데이터 클래스·공개 메서드·검사 결과·미구현 부분·협의가 필요한 계약을 적습니다. 작성 중이면 Draft로 만듭니다.
5. 같은 브랜치에 추가 커밋을 push하면 기존 PR이 갱신됩니다. 수정할 때마다 PR을 새로 만들지 않습니다.

공통 코드는 PR #7로 main에 반영했습니다. 담당 PR에 공통 변경도 함께 보이면 수정 중인 파일을 커밋한 뒤 git fetch origin → git merge origin/main으로 기준을 맞춥니다. 이를 없애려고 파일을 지우거나 브랜치를 강제로 다시 만들지 않습니다.

## 검토와 통합 순서

1. docs/README.md에서 범위·공통 규칙·main 반영 계약과 미확정 제안을 확인합니다. 문서 변경도 PR로 검토합니다.
2. PR #7로 main에 반영한 공통 코드·검사를 기준으로 담당 브랜치를 맞춥니다. 초기 같은 구현의 PR #3도 병합 완료입니다.
3. 승인된 예전 루트 Java 6개와 설명 DOCX 2개 삭제는 main과 해당 브랜치에 반영했습니다. 지운 파일을 다시 업로드하지 않으며 PR #6의 README·협업 안내·PR 양식을 기준으로 작업합니다.
4. 한승우의 PR #5는 검토·main 병합을 완료했습니다. 이도하·안성연의 제출 PR과 프론트 연결은 해당 main의 공통·지식 계약을 기준으로 검토합니다. 같은 소스를 다시 복사하지 않습니다.
5. 백엔드 통합 담당자가 메서드·타입·시간·상태·답안 형식을 맞추고 전체 컴파일 및 필요한 검사를 확인합니다. 문서와 다르면 합의 결과에 맞춰 문서·코드를 함께 수정합니다.
6. 검토가 끝난 PR만 순서대로 main에 병합합니다. 중복 Java 삭제를 main에 반영하는 작업과 기능 PR #3·#5를 승인·병합하는 작업은 각각 기록합니다.

PR 번호순 병합 자체가 승인 기준은 아닙니다. 특히 지식학습의 보기 번호·난이도·시간 초과 표현과 인지 측정 계약은 일치 여부를 따로 확인합니다. 컴파일 성공만으로 1단계 전체 완료 또는 2단계 착수를 선언하지 않습니다.

## 병합된 공통 변경 가져오기

필요한 PR이 **원격 main에 실제 병합된 뒤**, 수정 중인 파일을 커밋하고 자기 브랜치에서 실행합니다.

```powershell
git fetch origin
git switch feat/backend/1-storage-models
git merge origin/main
# 충돌이 있다면 양쪽 변경을 검토해 해결하고 컴파일·검사
git push origin feat/backend/1-storage-models
```

아직 병합되지 않은 PR은 `git pull`만으로 자기 브랜치에 들어오지 않습니다. 현재 팀원 브랜치를 일괄 덮어쓰거나 초기화하지 않습니다. 2단계 브랜치는 1단계 통합 기준이 확정된 main에서 별도로 생성합니다.
