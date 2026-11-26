package brainclassroom.frontend;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JPanel;

/** Swing 기본 사각 패널 대신 부드러운 모서리의 게임판을 제공한다. */
@SuppressWarnings("serial")
final class RoundedPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final Color fill;
    private final int arc;

    RoundedPanel(Color fill, int arc, java.awt.LayoutManager layout) {
        super(layout);
        this.fill = fill;
        this.arc = arc;
        setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(fill);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
        } finally {
            g.dispose();
        }
        super.paintComponent(graphics);
    }
}
