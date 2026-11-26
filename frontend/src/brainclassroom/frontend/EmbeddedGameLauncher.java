package brainclassroom.frontend;

import brainclassroom.game.BrainHammer;
import brainclassroom.game.LiarGame;
import brainclassroom.game.RailGame;
import brainclassroom.game.ReverseMemoryGame;
import brainclassroom.game.SortingGame;
import brainclassroom.game.TreasureGame;
import java.util.Objects;
import java.util.function.IntConsumer;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

/** 연결된 훈련 게임 패널을 현재 애플리케이션 창의 호스트에 전달한다. */
public final class EmbeddedGameLauncher implements GameLauncher {
    @FunctionalInterface
    public interface GameHost {
        void showGame(String areaId, String title, JComponent view,
                IntConsumer startAction, Runnable stopAction);
    }

    private final GameHost host;

    public EmbeddedGameLauncher(GameHost host) {
        this(host, () -> null);
    }

    public EmbeddedGameLauncher(GameHost host, java.util.function.Supplier<brainclassroom.onboarding.StudentProfile> player) {
        Objects.requireNonNull(host); Objects.requireNonNull(player);
        this.host = (id, title, view, start, stop) -> {
            var profile = player.get();
            if (profile == null) profile = PlayerMascotPanel.example();
            ((brainclassroom.game.TrainingGamePanel) view).setPlayer(new PlayerMascotPanel(profile, true));
            view.putClientProperty("player-profile", profile);
            host.showGame(id, title, view, start, stop);
        };
    }

    @Override
    public boolean isAvailable(String areaId) {
        if (areaId == null) {
            return false;
        }
        return switch (areaId) {
            case "math", "logic", "spatial", "memory", "attention", "flexibility" -> true;
            default -> false;
        };
    }

    @Override
    public void launch(String areaId) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("게임 화면은 EDT에서 열어야 합니다.");
        }
        if (!isAvailable(areaId)) {
            throw new IllegalArgumentException("연결되지 않은 게임 분야입니다: " + areaId);
        }
        switch (areaId) {
            case "math" -> {
                BrainHammer game = new BrainHammer();
                host.showGame(areaId, "숫자 블록 망치", game,
                        game::startGame, game::stopGame);
            }
            case "logic" -> {
                LiarGame game = new LiarGame();
                host.showGame(areaId, "거짓말쟁이 찾기", game,
                        game::startGame, game::stopGame);
            }
            case "spatial" -> {
                RailGame game = new RailGame();
                host.showGame(areaId, "기차 선로 건설", game,
                        game::startGame, game::stopGame);
            }
            case "memory" -> {
                ReverseMemoryGame game = new ReverseMemoryGame();
                host.showGame(areaId, "거꾸로 기억하기", game,
                        game::startGame, game::stopGame);
            }
            case "attention" -> {
                TreasureGame game = new TreasureGame();
                host.showGame(areaId, "움직이는 도형 찾기", game,
                        game::startGame, game::stopGame);
            }
            case "flexibility" -> {
                SortingGame game = new SortingGame();
                host.showGame(areaId, "장난감 분류 공장", game,
                        game::startGame, game::stopGame);
            }
            default -> throw new IllegalStateException("지원 게임 매핑이 누락되었습니다: " + areaId);
        }
    }
}
