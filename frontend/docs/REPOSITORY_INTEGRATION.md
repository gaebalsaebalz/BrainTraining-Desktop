# Brain_training 저장소로 통합

사용자 요청에 따라 프론트엔드 개발 위치를 `won04066/Brain_training/frontend/`로 통일했다.

- 기존 프론트엔드 원본: `won04066/Brain_training_frontend`의 `feat/frontend/profile-assessment`.
- 가져온 최종 커밋: `3b00400` (프로필·아바타·6분야 테스트·결과/메인 그래프).
- 대상: `won04066/Brain_training`, 최신 main `855f077`에서 시작한 `feat/frontend/integrate-startup-flow`.
- 기존 프론트엔드 커밋을 통합 커밋의 부모로 보존했다. 원본 파일은 `frontend/` 접두 경로로 가져왔다.
- `.git` 디렉터리·생성 결과는 가져오지 않았다. 서브모듈이 아닌 일반 추적 파일이다.
- 기존 루트 Java 백엔드 소스·DOCX는 변경하지 않았다.
- 기존 별도 저장소는 작업 이력 보존용으로 남겨 둔다. 삭제·강제 push는 하지 않는다.

앞으로 변경·커밋·PR의 대상은 `Brain_training`이다.
프론트엔드의 로컬 시작 서비스는 이전과 동일한 간이 구현이며, 저장소 통합이 정식 백엔드 연동 완료를 의미하지 않는다.

저장소 루트 실행: `bash frontend/scripts/run.sh`.
저장소 루트 검증: `bash frontend/scripts/check.sh`.
