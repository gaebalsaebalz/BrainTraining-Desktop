# 게임 글꼴

사용자가 제공한 `HancomMalangMalang-Bold.ttf` 원본을 포함한다.
Java Swing에서 TTF를 직접 읽으므로 별도의 시스템 글꼴 설치가 필요하지 않다.
동일한 Bold의 OTF 파일을 중복 포함하지 않는다.

- 공통 진입점: `brainclassroom.game.GameFonts`
- 클래스패스 리소스: `/fonts/HancomMalangMalang-Bold.ttf`
- 글자 크기만 조절하고 원본 Bold 위에 인위적인 굵게 효과를 더하지 않는다.
- HTML 안내문은 영문 패밀리 이름 `Hancom MalangMalang Bold`를 명시한다.
- 프론트엔드 Windows/Bash 빌드와 독립 게임 실행 스크립트가 이 폴더를 빌드 결과로 복사한다.
