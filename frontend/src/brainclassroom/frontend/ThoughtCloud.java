package brainclassroom.frontend;

import brainclassroom.game.GameFonts;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JPanel;

/** 플레이어 머리 위에 떠 있는 생각 구름. */
@SuppressWarnings("serial")
final class ThoughtCloud extends JPanel {
    private boolean thinking = true;
    void setThinking(boolean value) { thinking = value; repaint(); }
    ThoughtCloud() {
        setName("game-player-cloud"); setOpaque(false);
        setPreferredSize(new Dimension(135, 78));
        getAccessibleContext().setAccessibleName("생각 중 · 물음표 구름");
    }
    @Override protected void paintComponent(Graphics graphics) {
        if (!thinking) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double scale = Math.min(getWidth() / 135.0, getHeight() / 78.0);
            g.translate((getWidth() - 135 * scale) / 2, 0); g.scale(scale, scale);
            g.setColor(new Color(255, 255, 245, 235));
            g.fillOval(9, 17, 48, 39); g.fillOval(31, 5, 49, 48); g.fillOval(65, 7, 43, 47);
            g.fillOval(86, 21, 40, 34); g.fillRoundRect(28, 25, 77, 34, 23, 23);
            g.fillOval(46, 62, 14, 10); g.fillOval(60, 73, 8, 5);
            g.setFont(GameFonts.at(34)); g.setColor(new Color(110, 91, 65));
            g.drawString("?", 58, 44);
        } finally { g.dispose(); }
    }
}
