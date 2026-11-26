package brainclassroom.game;

import java.awt.Color;

/** 참고 화면처럼 분야별로 배경·게임판·강조색을 일관되게 묶는다. */
public record GameTheme(Color background, Color surface, Color playfield,
        Color accent, Color accentDark, String symbol) {
    public static final Color HEADER = new Color(251, 235, 214);
    public static final Color CARD = new Color(255, 252, 247);
    public static final Color INK = new Color(62, 58, 49);

    /** 테스트와 학습 화면이 같은 무늬·좌표를 사용한다. */
    public void paintBackdrop(java.awt.Graphics graphics, int width, int height) {
        java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
        try {
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(background); g.fillRect(0, 0, width, height);
            g.setComposite(java.awt.AlphaComposite.SrcOver.derive(0.12f));
            g.setColor(Color.WHITE); g.setStroke(new java.awt.BasicStroke(4));
            int[][] marks = {{70, 150, 72}, {190, 520, 54}, {1040, 160, 66},
                    {1110, 610, 82}, {75, 770, 46}, {1010, 820, 48}};
            for (int i = 0; i < marks.length; i++) {
                int x = marks[i][0], y = marks[i][1], size = marks[i][2];
                if (i % 3 == 0) {
                    g.drawOval(x, y, size, size); g.drawOval(x + size / 4, y + size / 4, size / 2, size / 2);
                } else if (i % 3 == 1) g.drawRoundRect(x, y, size, size, 16, 16);
                else { g.drawLine(x, y + size / 2, x + size, y + size / 2); g.drawLine(x + size / 2, y, x + size / 2, y + size); }
            }
        } finally { g.dispose(); }
    }

    public static GameTheme forArea(String areaId) {
        return switch (areaId) {
            case "math" -> new GameTheme(
                    new Color(255, 145, 132), new Color(255, 188, 169), new Color(255, 222, 211),
                    new Color(239, 91, 66), new Color(151, 54, 43), "＋");
            case "logic" -> new GameTheme(
                    new Color(249, 177, 70), new Color(255, 211, 130), new Color(255, 232, 185),
                    new Color(231, 113, 43), new Color(151, 73, 28), "?");
            case "spatial" -> new GameTheme(
                    new Color(132, 207, 116), new Color(185, 233, 167), new Color(220, 244, 211),
                    new Color(55, 149, 101), new Color(34, 101, 67), "◇");
            case "memory" -> new GameTheme(
                    new Color(173, 151, 232), new Color(211, 198, 246), new Color(235, 229, 251),
                    new Color(120, 83, 196), new Color(80, 54, 140), "◆");
            case "attention" -> new GameTheme(
                    new Color(139, 211, 123), new Color(190, 235, 174), new Color(224, 246, 216),
                    new Color(54, 143, 95), new Color(35, 98, 64), "◎");
            case "flexibility" -> new GameTheme(
                    new Color(114, 183, 218), new Color(167, 219, 240), new Color(215, 239, 249),
                    new Color(54, 121, 174), new Color(36, 81, 122), "↔");
            default -> throw new IllegalArgumentException("알 수 없는 분야: " + areaId);
        };
    }
}
