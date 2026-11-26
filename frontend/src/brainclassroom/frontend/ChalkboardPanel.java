package brainclassroom.frontend;

import brainclassroom.game.GameFonts;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JComponent;
import javax.swing.JPanel;

/** 등록·선택·꾸미기·평가 결과 화면에서 함께 쓰는 칠판과 하단 분필 받침. */
@SuppressWarnings("serial")
class ChalkboardPanel extends JPanel {
    static final Color BOARD = new Color(22, 151, 96);
    static final Color CHALK = new Color(255, 251, 215);
    static final Color SOFT_CHALK = new Color(222, 241, 215);

    ChalkboardPanel(LayoutManager layout) {
        super(layout);
        setBackground(BOARD);
        setBorder(BorderFactory.createEmptyBorder(28, 38, 100, 38));
    }

    static JLabel label(String text, int size) {
        JLabel label = Ui.label(text, size, true);
        label.setForeground(CHALK);
        return label;
    }

    static JPanel field(String title, JComponent input) {
        JPanel panel = Ui.panel(new BorderLayout(0, 10));
        JLabel label = label(title, 17);
        label.setLabelFor(input);
        input.setFont(GameFonts.at(21));
        input.setPreferredSize(new java.awt.Dimension(220, 44));
        input.setBackground(new Color(255, 253, 227));
        panel.add(label, BorderLayout.NORTH);
        panel.add(input, BorderLayout.CENTER);
        return panel;
    }

    static JPanel page(String title, String description) {
        JPanel page = new ChalkboardPanel(new BorderLayout(18, 20));
        JPanel heading = Ui.panel(new BorderLayout(0, 10));
        JLabel name = label(title, 30);
        name.setHorizontalAlignment(JLabel.CENTER);
        JLabel hint = label(description, 17);
        hint.setForeground(SOFT_CHALK);
        hint.setHorizontalAlignment(JLabel.CENTER);
        heading.add(name, BorderLayout.NORTH);
        heading.add(hint, BorderLayout.SOUTH);
        page.add(heading, BorderLayout.NORTH);
        return page;
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // 가장자리의 연한 낙서는 입력 영역의 가독성을 가리지 않는다.
            g.setColor(new Color(228, 249, 214, 22));
            g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawOval(12, 155, 27, 27);
            g.drawPolygon(new int[] {getWidth() - 28, getWidth() - 13, getWidth() - 42},
                    new int[] {230, 258, 258}, 3);
            g.setFont(GameFonts.at(28));
            g.drawString("+", 12, getHeight() / 2);
            g.drawString("3", getWidth() - 32, getHeight() - 150);

            int shelf = getHeight() - 30;
            g.setColor(new Color(8, 82, 56, 90));
            g.fillRect(0, shelf - 4, getWidth(), 10);
            g.setColor(new Color(204, 156, 83));
            g.fillRect(0, shelf, getWidth(), 12);
            g.setColor(new Color(155, 108, 55));
            g.fillRect(0, shelf + 12, getWidth(), 18);
            g.setColor(new Color(242, 203, 129));
            g.fillRect(0, shelf, getWidth(), 3);

            int x = Math.max(35, getWidth() - 245);
            g.setColor(new Color(11, 72, 49, 65));
            g.fillOval(x - 5, shelf - 6, 120, 12);
            g.setColor(new Color(73, 83, 77));
            g.fillRoundRect(x, shelf - 19, 108, 20, 8, 8);
            g.setColor(new Color(229, 182, 104));
            g.fillRoundRect(x, shelf - 40, 108, 29, 9, 9);
            g.setColor(new Color(246, 209, 145));
            g.fillRoundRect(x + 5, shelf - 37, 98, 8, 7, 7);
            g.setColor(new Color(190, 140, 75));
            g.drawRoundRect(x, shelf - 40, 107, 29, 9, 9);
            chalk(g, x + 128, shelf - 13, 55, new Color(255, 253, 232), -0.08);
            chalk(g, x + 156, shelf - 26, 45, new Color(255, 209, 169), 0.12);
        } finally {
            g.dispose();
        }
    }

    private static void chalk(Graphics2D graphics, int x, int y, int length, Color color, double angle) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(x, y);
        g.rotate(angle);
        g.setColor(new Color(5, 72, 44, 60));
        g.fill(new RoundRectangle2D.Double(1, 4, length, 10, 5, 5));
        g.setColor(color);
        g.fillRoundRect(0, 0, length, 10, 5, 5);
        g.setColor(new Color(255, 255, 255, 170));
        g.drawLine(5, 2, length - 5, 2);
        g.dispose();
    }
}
