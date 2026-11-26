package brainclassroom.frontend;

import brainclassroom.game.GameTheme;
import java.awt.Color;

/** 테스트 화면은 학습 게임과 동일한 공통 테마를 사용한다. */
record AssessmentTheme(Color background, Color surface, Color playfield,
        Color accent, Color accentDark, String symbol) {
    static AssessmentTheme forArea(String areaId) {
        GameTheme theme = GameTheme.forArea(areaId);
        return new AssessmentTheme(theme.background(), theme.surface(), theme.playfield(),
                theme.accent(), theme.accentDark(), theme.symbol());
    }

    GameTheme shared() { return new GameTheme(background, surface, playfield, accent, accentDark, symbol); }
}
