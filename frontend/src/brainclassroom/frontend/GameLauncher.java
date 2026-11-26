package brainclassroom.frontend;

/** 메인 화면이 구체적인 게임 화면 구현에 직접 의존하지 않도록 하는 실행 경계. */
public interface GameLauncher {
    GameLauncher NONE = new GameLauncher() {
        @Override
        public boolean isAvailable(String areaId) {
            return false;
        }

        @Override
        public void launch(String areaId) {
            throw new IllegalStateException("연결된 게임이 없습니다: " + areaId);
        }
    };

    boolean isAvailable(String areaId);

    void launch(String areaId);
}
