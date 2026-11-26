package brainclassroom.game;

import brainclassroom.game.ReverseMemoryPuzzle.MemoryIcon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.Objects;
import javax.swing.Icon;

/** 폰트나 외부 이미지 없이 기억 게임 아이콘을 그린다. */
public final class MemoryIconPainter {
    private static final Color OUTLINE = new Color(63, 55, 70);

    private MemoryIconPainter() {
    }

    public static Icon swingIcon(MemoryIcon memoryIcon, int size) {
        Objects.requireNonNull(memoryIcon);
        if (size < 24) {
            throw new IllegalArgumentException("아이콘 크기는 24 이상이어야 합니다.");
        }
        return new Icon() {
            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }

            @Override
            public void paintIcon(java.awt.Component component, Graphics graphics,
                    int x, int y) {
                paint((Graphics2D) graphics, memoryIcon,
                        x + size / 2, y + size / 2, size);
            }
        };
    }

    public static void paint(Graphics2D graphics, MemoryIcon memoryIcon,
            int centerX, int centerY, int size) {
        Objects.requireNonNull(graphics);
        Objects.requireNonNull(memoryIcon);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.translate(centerX - size / 2.0, centerY - size / 2.0);
            double scale = size / 100.0;
            g.scale(scale, scale);
            g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND));
            switch (memoryIcon) {
                case DRUM -> drawDrum(g);
                case TRUMPET -> drawTrumpet(g);
                case BELL -> drawBell(g);
                case GUITAR -> drawGuitar(g);
                case DOG -> drawDog(g);
                case CAT -> drawCat(g);
                case COW -> drawCow(g);
                case DUCK -> drawDuck(g);
            }
        } finally {
            g.dispose();
        }
    }

    private static void drawDrum(Graphics2D g) {
        g.setColor(new Color(227, 91, 83));
        g.fillRoundRect(20, 35, 60, 43, 12, 12);
        g.setColor(new Color(255, 218, 132));
        g.fillOval(20, 27, 60, 22);
        g.setColor(OUTLINE);
        g.drawOval(20, 27, 60, 22);
        g.drawRoundRect(20, 35, 60, 43, 12, 12);
        g.setColor(new Color(255, 224, 154));
        g.drawLine(28, 46, 72, 69);
        g.drawLine(72, 46, 28, 69);
        g.setColor(new Color(126, 80, 45));
        g.drawLine(27, 18, 48, 37);
        g.drawLine(73, 18, 52, 37);
    }

    private static void drawTrumpet(Graphics2D g) {
        g.setColor(new Color(244, 184, 52));
        g.fillRoundRect(18, 43, 51, 18, 8, 8);
        g.fillPolygon(new Polygon(new int[] {64, 88, 88, 64},
                new int[] {40, 28, 76, 64}, 4));
        g.fillRoundRect(8, 47, 17, 10, 5, 5);
        g.setColor(OUTLINE);
        g.drawRoundRect(18, 43, 51, 18, 8, 8);
        g.drawPolygon(new Polygon(new int[] {64, 88, 88, 64},
                new int[] {40, 28, 76, 64}, 4));
        for (int x = 36; x <= 54; x += 9) {
            g.drawLine(x, 42, x, 29);
            g.drawLine(x - 3, 29, x + 3, 29);
        }
    }

    private static void drawBell(Graphics2D g) {
        Path2D bell = new Path2D.Double();
        bell.moveTo(24, 70);
        bell.curveTo(34, 58, 31, 31, 50, 24);
        bell.curveTo(69, 31, 66, 58, 76, 70);
        bell.closePath();
        g.setColor(new Color(247, 190, 55));
        g.fill(bell);
        g.setColor(OUTLINE);
        g.draw(bell);
        g.drawLine(20, 71, 80, 71);
        g.setColor(new Color(221, 132, 40));
        g.fillOval(43, 68, 14, 16);
        g.setColor(OUTLINE);
        g.drawOval(43, 68, 14, 16);
        g.fillOval(45, 17, 10, 9);
    }

    private static void drawGuitar(Graphics2D g) {
        Graphics2D guitar = (Graphics2D) g.create();
        try {
            guitar.rotate(-0.52, 50, 50);
            guitar.setColor(new Color(205, 117, 60));
            guitar.fillOval(20, 48, 42, 35);
            guitar.fillOval(30, 31, 36, 32);
            guitar.setColor(OUTLINE);
            guitar.drawOval(20, 48, 42, 35);
            guitar.drawOval(30, 31, 36, 32);
            guitar.setColor(new Color(91, 55, 42));
            guitar.fillOval(40, 49, 12, 12);
            guitar.fillRoundRect(57, 42, 32, 10, 4, 4);
            guitar.setColor(OUTLINE);
            guitar.drawRoundRect(57, 42, 32, 10, 4, 4);
            guitar.drawLine(47, 52, 88, 47);
        } finally {
            guitar.dispose();
        }
    }

    private static void drawDog(Graphics2D g) {
        g.setColor(new Color(139, 88, 52));
        g.fillOval(15, 28, 26, 48);
        g.fillOval(59, 28, 26, 48);
        g.setColor(new Color(220, 165, 98));
        g.fillOval(24, 22, 52, 61);
        faceOutline(g, 24, 22, 52, 61);
        drawFace(g, new Color(255, 225, 177), 36, 51, 28, 24);
    }

    private static void drawCat(Graphics2D g) {
        g.setColor(new Color(151, 157, 177));
        g.fillPolygon(new Polygon(new int[] {23, 39, 31},
                new int[] {18, 31, 43}, 3));
        g.fillPolygon(new Polygon(new int[] {77, 61, 69},
                new int[] {18, 31, 43}, 3));
        g.fillOval(23, 26, 54, 57);
        g.setColor(OUTLINE);
        g.drawPolygon(new Polygon(new int[] {23, 39, 31},
                new int[] {18, 31, 43}, 3));
        g.drawPolygon(new Polygon(new int[] {77, 61, 69},
                new int[] {18, 31, 43}, 3));
        g.drawOval(23, 26, 54, 57);
        drawFace(g, new Color(223, 178, 178), 38, 52, 24, 21);
        g.drawLine(36, 64, 15, 59);
        g.drawLine(36, 69, 15, 72);
        g.drawLine(64, 64, 85, 59);
        g.drawLine(64, 69, 85, 72);
    }

    private static void drawCow(Graphics2D g) {
        g.setColor(new Color(232, 220, 183));
        g.fillOval(12, 34, 28, 20);
        g.fillOval(60, 34, 28, 20);
        g.setColor(Color.WHITE);
        g.fillRoundRect(24, 23, 52, 62, 22, 22);
        g.setColor(OUTLINE);
        g.drawRoundRect(24, 23, 52, 62, 22, 22);
        g.fillOval(31, 31, 17, 20);
        g.fillOval(61, 49, 12, 17);
        drawFace(g, new Color(243, 169, 167), 34, 59, 32, 21);
        g.setColor(new Color(238, 215, 153));
        g.fillPolygon(new Polygon(new int[] {27, 17, 30},
                new int[] {31, 17, 24}, 3));
        g.fillPolygon(new Polygon(new int[] {73, 83, 70},
                new int[] {31, 17, 24}, 3));
    }

    private static void drawDuck(Graphics2D g) {
        g.setColor(new Color(247, 205, 69));
        g.fillOval(18, 47, 58, 37);
        g.fillOval(49, 22, 35, 36);
        g.setColor(OUTLINE);
        g.drawOval(18, 47, 58, 37);
        g.drawOval(49, 22, 35, 36);
        g.setColor(new Color(239, 133, 49));
        g.fillPolygon(new Polygon(new int[] {82, 96, 82},
                new int[] {39, 47, 51}, 3));
        g.setColor(OUTLINE);
        g.drawPolygon(new Polygon(new int[] {82, 96, 82},
                new int[] {39, 47, 51}, 3));
        g.fillOval(70, 33, 5, 6);
        g.setColor(new Color(232, 175, 45));
        g.fillOval(28, 54, 31, 20);
    }

    private static void faceOutline(Graphics2D g, int x, int y, int width, int height) {
        g.setColor(OUTLINE);
        g.drawOval(x, y, width, height);
    }

    private static void drawFace(Graphics2D g, Color muzzle,
            int x, int y, int width, int height) {
        g.setColor(muzzle);
        g.fillOval(x, y, width, height);
        g.setColor(OUTLINE);
        g.fillOval(37, 43, 6, 7);
        g.fillOval(57, 43, 6, 7);
        g.fillOval(47, 58, 7, 6);
        g.drawArc(41, 61, 18, 10, 200, 140);
    }
}
