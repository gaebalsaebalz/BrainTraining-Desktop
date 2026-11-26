package brainclassroom.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** 실제 게임의 만료 이벤트와 이탈의 구분을 모의 시계로 확인한다. */
public final class TrainingCompletionTest {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (int index = 0; index < 6; index++) {
                AtomicLong time = new AtomicLong();
                TimedTrainingSession timed = new TimedTrainingSession(time::get);
                BrainHammerSession hammer = new BrainHammerSession(time::get);
                RailGameSession rail = new RailGameSession(time::get);
                JPanel game = switch (index) {
                    case 0 -> new BrainHammer(hammer, new Random(97));
                    case 1 -> new RailGame(rail);
                    case 2 -> new LiarGame(timed, new Random(97));
                    case 3 -> new ReverseMemoryGame(timed, new Random(97));
                    case 4 -> new TreasureGame(timed, new Random(97));
                    default -> new SortingGame(timed, new Random(97));
                };
                List<TrainingSummary> summaries = new ArrayList<>();
                game.addPropertyChangeListener(TrainingSummary.PROPERTY,
                        event -> summaries.add((TrainingSummary) event.getNewValue()));
                try {
                    game.getClass().getMethod("startGame", int.class).invoke(game, 0);
                    game.getClass().getMethod("stopGame").invoke(game);
                    require(summaries.isEmpty(), "이탈을 완료로 집계하지 않음");
                    game.getClass().getMethod("startGame", int.class).invoke(game, 0);
                    if (index == 0) {
                        hammer.recordCorrect();
                    } else if (index == 1) {
                        rail.recordAnswer(true);
                    } else {
                        timed.recordAnswer(true);
                    }
                    var clockField = game.getClass().getDeclaredField("clock");
                    clockField.setAccessible(true);
                    Timer clock = (Timer) clockField.get(game);
                    time.set(60_000);
                    for (var listener : clock.getActionListeners()) {
                        listener.actionPerformed(null);
                        listener.actionPerformed(null);
                    }
                    require(summaries.size() == 1 && summaries.getFirst().correctCount() == 1
                                    && summaries.getFirst().endReason().equals("시간 종료")
                                    && (index == 1 ? summaries.getFirst().score() == null
                                            : summaries.getFirst().score().equals(index == 0 ? hammer.score() : timed.score())),
                            game.getClass().getSimpleName() + " 정답 수·종료 이유를 한 번만 전달");
                    require(!clock.isRunning(), "결과 표시 중 시간 정지");
                } catch (ReflectiveOperationException error) {
                    throw new AssertionError(error);
                } finally {
                    try {
                        game.getClass().getMethod("stopGame").invoke(game);
                    } catch (ReflectiveOperationException error) {
                        throw new AssertionError(error);
                    }
                }
            }
        });
        System.out.println("PASS: six game completion summaries, duplicate timeout and cancellation");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
