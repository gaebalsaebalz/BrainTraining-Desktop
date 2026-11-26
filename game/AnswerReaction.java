package brainclassroom.game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** 판정이 끝난 뒤에만 그리는 공통 O/X와 승급 배너. 버튼 상호작용 효과와 분리한다. */
public record AnswerReaction(boolean correct, int promotedLevel) {
    public static final String PROPERTY = "answerReaction";
    public static final int DISPLAY_MILLIS = 900;

    public AnswerReaction {
        if (promotedLevel < 0 || promotedLevel > 3 || (!correct && promotedLevel != 0)) {
            throw new IllegalArgumentException("정오답과 승급 단계를 확인해 주세요.");
        }
    }

    public String message() { return correct ? "굉장해!!" : "괜찮아, 다시 해보자!"; }
    public String description() {
        return (correct ? "정답 O · 기뻐하는 마스코트 · " : "오답 X · 당황하는 마스코트 · ")
                + message() + (promotedLevel > 0 ? " · 레벨 업! " + promotedLevel + "단계" : "");
    }

    public void paint(Graphics2D graphics, Rectangle bounds) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            double size = Math.max(1, Math.min(bounds.width * .64, bounds.height * .68));
            g.translate(bounds.getCenterX(), bounds.getCenterY() - 12);
            g.scale(size / 320.0, size / 320.0);
            Shape mark;
            if (correct) mark = new Ellipse2D.Double(-122, -122, 244, 244);
            else {
                Path2D cross = new Path2D.Double();
                cross.moveTo(-98, -98); cross.lineTo(98, 98);
                cross.moveTo(98, -98); cross.lineTo(-98, 98);
                mark = cross;
            }
            g.setStroke(new BasicStroke(67, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(255, 255, 244)); g.draw(mark);
            g.setStroke(new BasicStroke(49, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(correct ? new Color(132, 184, 66, 220) : new Color(255, 94, 63, 225));
            g.draw(mark);
            if (promotedLevel > 0) {
                g.setColor(new Color(255, 117, 0));
                g.fill(new RoundRectangle2D.Double(-175, -29, 350, 63, 23, 23));
                Path2D arrow = new Path2D.Double();
                arrow.moveTo(-174, -52); arrow.lineTo(-207, -10); arrow.lineTo(-186, -10);
                arrow.lineTo(-186, 33); arrow.lineTo(-162, 33); arrow.lineTo(-162, -10);
                arrow.lineTo(-141, -10); arrow.closePath();
                g.setColor(new Color(255, 226, 46)); g.fill(arrow);
                g.setColor(new Color(255, 117, 0)); g.setStroke(new BasicStroke(5)); g.draw(arrow);
                outlinedText(g, "레벨 업! " + promotedLevel + "단계", 30, 11, Color.WHITE, new Color(255, 117, 0), 1);
            }
            outlinedText(g, message(), correct ? 37 : 27, 176, Color.WHITE, new Color(88, 65, 38), 8);
        } finally { g.dispose(); }
    }

    private static void outlinedText(Graphics2D g, String text, int size, int baseline,
            Color fill, Color outline, float stroke) {
        var font = GameFonts.at(size);
        var glyphs = font.createGlyphVector(g.getFontRenderContext(), text);
        double width = glyphs.getVisualBounds().getWidth();
        Shape letters = glyphs.getOutline((float) (-width / 2), baseline);
        g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(outline); g.draw(letters); g.setColor(fill); g.fill(letters);
    }
}
