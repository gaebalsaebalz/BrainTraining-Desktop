package brainclassroom.frontend;

import brainclassroom.game.GameFonts;

import brainclassroom.model.MascotStyle;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JPanel;

/** 원통 몸통·타원 얼굴·팔 없이 떠 있는 작은 손을 공통으로 그리는 마스코트. */
@SuppressWarnings("serial")
public final class AvatarBadge extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final Color OUTLINE = new Color(96, 76, 58);
    private static final Color SKIN = new Color(255, 239, 205);
    private MascotStyle style;
    private String activity;
    private String thumbnailCategory;
    private brainclassroom.game.AnswerReaction reaction;

    void setReaction(brainclassroom.game.AnswerReaction value) {
        reaction = value;
        describe(); repaint();
    }

    public AvatarBadge(String avatar) {
        setOpaque(false);
        setPreferredSize(new Dimension(150, 185));
        setAvatar(avatar);
    }

    public void setAvatar(String avatar) {
        style = MascotStyle.fromAvatar(avatar);
        describe();
        repaint();
    }

    void setActivity(String areaId) {
        activity = areaId;
        describe();
        repaint();
    }

    void setThumbnailCategory(String category) {
        thumbnailCategory = category;
        repaint();
    }

    private void describe() {
        getAccessibleContext().setAccessibleName("마스코트 · " + style.description());
        getAccessibleContext().setAccessibleDescription(reaction != null ? reaction.description() : activity == null ? "원통 몸통, 타원 얼굴, 작은 원형 손"
                : LearningArea.catalog().stream().filter(area -> area.id().equals(activity)).findFirst()
                        .map(LearningArea::mascotAction).orElse("마스코트"));
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (thumbnailCategory != null) {
                paintThumbnail(g);
                return;
            }
            double scale = Math.min(getWidth() / 240.0, getHeight() / 300.0);
            g.translate((getWidth() - 240 * scale) / 2, (getHeight() - 300 * scale) / 2);
            g.scale(scale, scale);
            g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(75, 83, 58, 25));
            g.fillOval(65, 260, 112, 18);
            drawBackHair(g);
            drawBody(g);
            drawHead(g, SKIN);
            drawGlasses(g);
            drawHat(g);
            if (activity != null) drawProp(g);
            // 손은 몸통과 연결하지 않는 작은 원 두 개다.
            circle(g, 59, reaction != null ? (reaction.correct() ? 142 : 181) : "memory".equals(activity) ? 145 : 191, 19, SKIN);
            circle(g, 164, reaction != null ? (reaction.correct() ? 142 : 154) : activity == null ? 191 : 183, 19, SKIN);
        } finally { g.dispose(); }
    }

    private void paintThumbnail(Graphics2D g) {
        boolean clothes = thumbnailCategory.equals("clothes");
        boolean hat = thumbnailCategory.equals("hat");
        boolean longHair = thumbnailCategory.equals("hair") && isLongHair();
        double sourceX = longHair ? 18 : 38, sourceY = clothes ? 58 : hat ? 8 : 35;
        double sourceWidth = longHair ? 204 : 166, sourceHeight = clothes ? 214 : hat ? 174 : longHair ? 218 : 143;
        double scale = Math.min(getWidth() / sourceWidth, getHeight() / sourceHeight);
        g.translate((getWidth() - sourceWidth * scale) / 2, (getHeight() - sourceHeight * scale) / 2);
        g.scale(scale, scale);
        g.translate(-sourceX, -sourceY);
        g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (clothes) drawBody(g);
        if (thumbnailCategory.equals("hair")) {
            drawBackHair(g);
            drawHead(g, Color.WHITE);
        }
        else {
            var face = new Ellipse2D.Double(60, 69, 120, 100);
            g.setColor(Color.WHITE); g.fill(face); g.setColor(OUTLINE); g.draw(face);
        }
        if (hat) drawHat(g);
        if (thumbnailCategory.equals("glasses")) drawGlasses(g);
    }

    private void drawBody(Graphics2D g) {
        Color color = switch (style.clothes()) {
            case "black" -> new Color(63, 65, 61);
            case "overalls" -> new Color(108, 159, 194);
            case "green" -> new Color(114, 168, 111);
            case "cream" -> new Color(247, 236, 199);
            case "brown" -> new Color(133, 91, 65);
            case "blue" -> new Color(146, 163, 229);
            case "gray" -> new Color(182, 183, 178);
            default -> new Color(244, 199, 94);
        };
        var body = new RoundRectangle2D.Double(82, 148, 76, 113, 25, 25);
        g.setPaint(new GradientPaint(82, 0, color.brighter(), 158, 0, color));
        g.fill(body);
        g.setColor(OUTLINE); g.draw(body);
        g.setColor(new Color(255, 255, 255, 50));
        g.fillRoundRect(90, 175, 8, 67, 8, 8);
        g.setColor(new Color(OUTLINE.getRed(), OUTLINE.getGreen(), OUTLINE.getBlue(), 55));
        g.drawArc(85, 241, 70, 17, 180, 180);
        Graphics2D detail = (Graphics2D) g.create();
        try {
            detail.clip(body);
            detail.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            drawClothesDetails(detail);
        } finally { detail.dispose(); }
    }

    private void drawClothesDetails(Graphics2D g) {
        Color ivory = new Color(255, 249, 224);
        switch (style.clothes()) {
            case "cream", "yellow" -> {
                Color seam = style.clothes().equals("cream") ? new Color(167, 140, 102) : new Color(190, 140, 48);
                g.setColor(seam); g.drawLine(120, 175, 120, style.clothes().equals("cream") ? 253 : 204);
                drawCollar(g, ivory);
                for (int y : style.clothes().equals("cream") ? new int[] {186, 208, 230} : new int[] {185, 197}) {
                    g.setColor(seam); g.fillOval(117, y, 5, 5);
                }
                if (style.clothes().equals("cream")) {
                    g.setColor(seam); g.drawRoundRect(131, 191, 18, 21, 4, 4); g.drawLine(132, 196, 148, 196);
                } else {
                    g.setColor(new Color(244, 242, 203)); g.fillOval(133, 198, 15, 15);
                    g.setColor(seam); g.drawArc(136, 201, 9, 7, 180, 180);
                }
                g.setColor(seam); g.drawLine(89, 249, 152, 249);
            }
            case "brown", "black" -> {
                boolean coat = style.clothes().equals("brown");
                if (!coat) {
                    fillOutlined(g, polygon(120, 169, 125, 179, 123, 205, 118, 210, 115, 180), new Color(82, 112, 125));
                }
                Color lapel = coat ? new Color(192, 145, 101) : new Color(95, 100, 96);
                fillOutlined(g, polygon(100, 158, 118, 174, 106, 203, 95, 184, 102, 179, 93, 173), lapel);
                fillOutlined(g, polygon(140, 158, 122, 174, 134, 203, 145, 184, 138, 179, 147, 173), lapel);
                g.setColor(coat ? new Color(92, 60, 43) : new Color(33, 40, 38));
                g.drawLine(120, 204, 120, 255);
                g.drawLine(91, 223, 108, 218); g.drawLine(132, 218, 149, 223);
                for (int y : new int[] {214, 236}) {
                    circle(g, coat ? 109 : 118, y, 5, new Color(230, 200, 132));
                    if (coat) circle(g, 127, y, 5, new Color(230, 200, 132));
                }
                if (coat) { g.setColor(lapel); g.drawLine(86, 248, 154, 248); }
                else { g.setColor(ivory); g.drawLine(136, 202, 148, 202); }
            }
            case "overalls" -> {
                g.setColor(ivory); g.fillRoundRect(88, 154, 64, 43, 12, 12);
                g.setColor(new Color(175, 202, 208)); g.drawLine(89, 176, 152, 176); g.drawLine(89, 185, 152, 185);
                g.setColor(new Color(62, 115, 159));
                g.fillRect(94, 156, 10, 48); g.fillRect(136, 156, 10, 48);
                g.fillRoundRect(95, 185, 50, 52, 8, 8);
                g.setColor(new Color(247, 211, 108)); g.fillOval(96, 187, 7, 7); g.fillOval(137, 187, 7, 7);
                g.setColor(new Color(189, 221, 235)); g.drawRoundRect(107, 204, 27, 20, 5, 5);
                g.drawLine(99, 231, 141, 231); g.drawLine(120, 237, 120, 255);
            }
            case "green" -> {
                g.setColor(new Color(73, 128, 79)); g.fillOval(96, 153, 48, 34);
                g.setColor(new Color(183, 218, 152)); g.drawArc(96, 153, 48, 34, 180, 180);
                g.setColor(ivory); g.drawLine(110, 176, 108, 201); g.drawLine(131, 176, 133, 201);
                g.fillOval(105, 199, 6, 7); g.fillOval(130, 199, 6, 7);
                fillOutlined(g, polygon(103, 216, 137, 216, 147, 235, 94, 235), new Color(145, 190, 130));
                g.setColor(new Color(73, 128, 79)); g.drawLine(90, 250, 151, 250);
            }
            case "blue" -> {
                Color navy = new Color(65, 81, 137);
                fillOutlined(g, polygon(90, 157, 150, 157, 145, 178, 120, 197, 95, 178), ivory);
                g.setColor(navy); g.drawLine(99, 174, 120, 188); g.drawLine(120, 188, 141, 174);
                fillOutlined(g, polygon(119, 190, 109, 219, 119, 214, 124, 223, 125, 191), navy);
                g.setColor(ivory); g.fillRect(84, 242, 72, 5); g.fillRect(84, 251, 72, 4);
            }
            case "gray" -> {
                Color seam = new Color(104, 117, 116);
                fillOutlined(g, polygon(98, 155, 119, 166, 114, 184, 97, 173), new Color(211, 218, 206));
                fillOutlined(g, polygon(142, 155, 121, 166, 126, 184, 143, 173), new Color(211, 218, 206));
                g.setColor(seam); g.drawLine(119, 175, 119, 257); g.drawLine(123, 175, 123, 257);
                for (int y = 184; y < 251; y += 7) g.drawLine(119, y, 123, y);
                rounded(g, 116, 184, 10, 13, new Color(195, 139, 87));
                g.setColor(seam); g.drawLine(94, 213, 105, 231); g.drawLine(146, 213, 135, 231);
                g.drawLine(88, 249, 153, 249);
            }
            default -> { }
        }
    }

    private void drawCollar(Graphics2D g, Color color) {
        fillOutlined(g, polygon(98, 157, 120, 169, 109, 185, 96, 171), color);
        fillOutlined(g, polygon(142, 157, 120, 169, 131, 185, 144, 171), color);
    }

    private boolean isLongHair() {
        return switch (style.hair()) {
            case "long-straight", "long-wavy", "ponytail", "twin-tails" -> true;
            default -> false;
        };
    }

    private Color hairColor() {
        return switch (style.hair()) {
            case "parted" -> new Color(130, 91, 55);
            case "long-wavy" -> new Color(117, 75, 51);
            case "ponytail" -> new Color(74, 52, 43);
            case "twin-tails" -> new Color(96, 65, 47);
            default -> new Color(54, 53, 46);
        };
    }

    /** 긴 뒷머리는 몸통 뒤에 그려 얼굴·옷·떠 있는 손을 가리지 않는다. */
    private void drawBackHair(Graphics2D g) {
        if (!isLongHair()) return;
        Path2D back = new Path2D.Double();
        switch (style.hair()) {
            case "long-straight" -> {
                back.moveTo(57, 91); back.curveTo(47, 152, 52, 207, 47, 239);
                back.quadTo(71, 253, 91, 238); back.lineTo(151, 238);
                back.quadTo(173, 253, 193, 239); back.curveTo(187, 207, 195, 144, 182, 91);
                back.curveTo(162, 38, 78, 39, 57, 91); back.closePath();
            }
            case "long-wavy" -> {
                back.moveTo(56, 89); back.curveTo(32, 117, 57, 136, 44, 160);
                back.curveTo(26, 185, 51, 197, 39, 222); back.quadTo(29, 246, 66, 245);
                back.quadTo(88, 253, 99, 233); back.lineTo(144, 233);
                back.quadTo(163, 253, 191, 245); back.quadTo(215, 236, 199, 214);
                back.curveTo(185, 193, 213, 175, 195, 152); back.curveTo(181, 131, 202, 112, 183, 89);
                back.curveTo(162, 40, 77, 38, 56, 89); back.closePath();
            }
            case "ponytail" -> {
                back.moveTo(173, 77); back.curveTo(219, 53, 222, 101, 205, 130);
                back.curveTo(188, 160, 222, 196, 203, 232);
                back.quadTo(190, 220, 177, 227); back.curveTo(193, 195, 164, 176, 174, 143);
                back.curveTo(181, 114, 161, 104, 173, 77); back.closePath();
            }
            case "twin-tails" -> {
                back.moveTo(60, 91); back.curveTo(22, 78, 24, 132, 33, 158);
                back.curveTo(43, 183, 19, 201, 30, 236); back.quadTo(50, 248, 67, 228);
                back.curveTo(53, 206, 74, 185, 62, 153); back.quadTo(85, 118, 60, 91); back.closePath();
                back.moveTo(180, 91); back.curveTo(218, 78, 216, 132, 207, 158);
                back.curveTo(197, 183, 221, 201, 210, 236); back.quadTo(190, 248, 173, 228);
                back.curveTo(187, 206, 166, 185, 178, 153); back.quadTo(155, 118, 180, 91); back.closePath();
            }
            default -> { }
        }
        fillOutlined(g, back, hairColor());
        Graphics2D strand = (Graphics2D) g.create();
        try {
            strand.clip(back);
            strand.setColor(hairColor().brighter());
            strand.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int x : new int[] {43, 64, 179, 199}) {
                Path2D line = new Path2D.Double(); line.moveTo(x, 114);
                line.curveTo(x - 14, 157, x + 14, 194, x, 231); strand.draw(line);
            }
        } finally { strand.dispose(); }
        if (style.hair().equals("ponytail")) circle(g, 176, 86, 14, new Color(221, 152, 157));
        if (style.hair().equals("twin-tails")) {
            circle(g, 48, 113, 13, new Color(231, 175, 103)); circle(g, 179, 113, 13, new Color(231, 175, 103));
        }
    }

    private void drawHead(Graphics2D g, Color skin) {
        Color hair = hairColor();
        g.setColor(hair);
        g.fillOval(54, 52, 132, style.hair().equals("bob") ? 128 : 110);
        var face = new Ellipse2D.Double(60, 69, 120, 100);
        g.setColor(skin); g.fill(face); g.setColor(OUTLINE); g.draw(face);
        Path2D fringe = new Path2D.Double();
        fringe.moveTo(57, 113); fringe.curveTo(46, 79, 60, 57, 83, 52);
        fringe.curveTo(105, 44, 121, 51, 137, 39);
        fringe.lineTo(137, 51); fringe.curveTo(170, 44, 191, 70, 183, 106);
        if (isLongHair()) {
            if (style.hair().equals("long-straight")) {
                fringe.lineTo(172, 121); fringe.lineTo(164, 88);
                fringe.quadTo(120, 97, 77, 88); fringe.lineTo(68, 123);
            } else if (style.hair().equals("twin-tails")) {
                fringe.lineTo(171, 113); fringe.quadTo(145, 99, 121, 76);
                fringe.quadTo(101, 102, 68, 112);
            } else {
                fringe.lineTo(173, 120); fringe.quadTo(147, 102, 137, 72);
                fringe.quadTo(110, 109, 67, 113);
            }
        } else if (style.hair().equals("parted")) {
            fringe.lineTo(158, 89); fringe.lineTo(138, 70); fringe.curveTo(124, 89, 106, 98, 84, 100);
            fringe.lineTo(89, 85); fringe.lineTo(64, 112);
        } else if (style.hair().equals("bob")) {
            fringe.lineTo(164, 95); fringe.lineTo(164, 85); fringe.lineTo(79, 85); fringe.lineTo(77, 114);
        } else {
            fringe.lineTo(163, 86); fringe.lineTo(162, 101); fringe.lineTo(138, 82);
            fringe.lineTo(144, 104); fringe.lineTo(119, 88); fringe.lineTo(107, 98);
            fringe.lineTo(92, 83); fringe.lineTo(83, 99); fringe.lineTo(69, 96);
        }
        fringe.closePath(); g.setColor(hair); g.fill(fringe);
        if (style.hair().equals("curly")) for (int i = 0; i < 6; i++) {
            g.fillOval(54 + i * 20, 48 + (i % 2) * 9, 35, 42);
        }
        g.setColor(OUTLINE);
        if (reaction != null && reaction.correct()) {
            g.drawArc(87, 112, 17, 15, 15, 150); g.drawArc(137, 112, 17, 15, 15, 150);
            g.fillArc(107, 127, 28, 25, 180, 180);
            g.setColor(new Color(239, 133, 127)); g.fillOval(79, 127, 16, 8); g.fillOval(148, 127, 16, 8);
        } else if (reaction != null) {
            g.setColor(Color.WHITE); g.fillOval(86, 111, 20, 21); g.fillOval(136, 111, 20, 21);
            g.setColor(OUTLINE); g.drawOval(86, 111, 20, 21); g.drawOval(136, 111, 20, 21);
            g.fillOval(93, 116, 7, 9); g.fillOval(143, 116, 7, 9);
            g.drawOval(114, 137, 14, 10);
            g.setColor(new Color(104, 177, 213));
            Path2D sweat = new Path2D.Double(); sweat.moveTo(174, 105); sweat.curveTo(159, 125, 185, 125, 174, 105); g.fill(sweat);
        } else {
            g.fillOval(93, 115, 5, 8); g.fillOval(143, 115, 5, 8);
            g.drawArc(110, 127, 22, 12, 190, 155);
        }
    }

    private void drawGlasses(Graphics2D g) {
        String glasses = style.glasses();
        if (glasses.equals("none")) return;
        boolean square = glasses.equals("square") || glasses.equals("sun-square") || glasses.equals("rimless");
        boolean sunglasses = glasses.startsWith("sun-");
        int height = glasses.equals("oval") || glasses.equals("half") ? 18 : 28;
        int y = 119 - height / 2;
        Color frame = glasses.equals("rimless") ? new Color(146, 151, 151) : OUTLINE;
        g.setStroke(new BasicStroke(glasses.equals("rimless") ? 1.7f : 3.2f,
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int x : new int[] {78, 129}) {
            java.awt.Shape lens = square ? new RoundRectangle2D.Double(x, y, 34, height, 7, 7)
                    : new Ellipse2D.Double(x, y, 34, height);
            if (sunglasses) {
                g.setColor(new Color(80, 83, 85)); g.fill(lens);
                g.setColor(new Color(163, 174, 175)); g.drawLine(x + 8, y + 6, x + 15, y + 6);
            }
            g.setColor(frame);
            if (glasses.equals("half")) {
                g.drawArc(x, y, 34, height, 0, 180);
                g.setStroke(new BasicStroke(1.2f)); g.drawArc(x, y, 34, height, 180, 180);
                g.setStroke(new BasicStroke(3.2f));
            } else g.draw(lens);
        }
        g.setColor(frame); g.drawArc(112, 114, 17, 10, 0, 180);
        g.drawLine(68, 115, 78, 117); g.drawLine(163, 117, 173, 115);
        g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    private void drawHat(Graphics2D g) {
        if (style.hat().equals("none")) return;
        Path2D hat = new Path2D.Double();
        switch (style.hat()) {
            case "beret" -> {
                // 밴드가 얼굴 윗부분을 감싸도록 내려 모자가 머리에서 뜨지 않게 한다.
                g.setColor(OUTLINE); g.drawLine(119, 26, 122, 18);
                circle(g, 122, 18, 7, new Color(174, 126, 64));
                hat.moveTo(53, 78);
                hat.curveTo(36, 57, 49, 32, 88, 27);
                hat.curveTo(128, 16, 174, 29, 183, 53);
                hat.curveTo(190, 68, 179, 81, 168, 85);
                hat.curveTo(131, 74, 91, 76, 60, 91);
                hat.closePath();
                g.setColor(new Color(222, 179, 101)); g.fill(hat); g.setColor(OUTLINE); g.draw(hat);
                Path2D band = new Path2D.Double();
                band.moveTo(60, 80); band.curveTo(95, 66, 145, 66, 177, 80);
                band.lineTo(173, 91); band.curveTo(139, 78, 97, 78, 65, 96); band.closePath();
                g.setColor(new Color(183, 139, 75)); g.fill(band); g.setColor(OUTLINE); g.draw(band);
                g.setColor(new Color(255, 229, 169)); g.drawArc(65, 35, 76, 39, 70, 95);
            }
            case "cap" -> {
                // 둥근 크라운·머리 밴드·짧은 챙을 하나의 실루엣으로 연결한다.
                hat.moveTo(58, 84); hat.curveTo(58, 50, 79, 29, 115, 29);
                hat.curveTo(151, 27, 177, 49, 179, 82);
                hat.curveTo(146, 76, 97, 78, 58, 90); hat.closePath();
                g.setColor(new Color(98, 150, 176)); g.fill(hat); g.setColor(OUTLINE); g.draw(hat);
                Path2D seam = new Path2D.Double(); seam.moveTo(115, 31); seam.curveTo(134, 41, 142, 59, 143, 78);
                g.setColor(new Color(65, 113, 143)); g.draw(seam);
                Path2D band = new Path2D.Double(); band.moveTo(59, 81); band.curveTo(96, 71, 148, 72, 178, 81);
                band.lineTo(177, 92); band.curveTo(143, 83, 99, 84, 61, 96); band.closePath();
                g.setColor(new Color(72, 113, 142)); g.fill(band); g.setColor(OUTLINE); g.draw(band);
                Path2D brim = new Path2D.Double(); brim.moveTo(120, 82);
                brim.curveTo(149, 76, 181, 77, 199, 87); brim.curveTo(201, 95, 175, 101, 153, 98);
                brim.curveTo(139, 95, 128, 90, 120, 82); brim.closePath();
                g.setColor(new Color(83, 133, 162)); g.fill(brim); g.setColor(OUTLINE); g.draw(brim);
                circle(g, 115, 29, 7, new Color(72, 113, 142));
            }
            case "crown" -> {
                hat.moveTo(70, 68); hat.lineTo(61, 29); hat.lineTo(95, 45); hat.lineTo(120, 15);
                hat.lineTo(145, 45); hat.lineTo(177, 29); hat.lineTo(168, 68); hat.closePath();
                g.setColor(new Color(248, 207, 84)); g.fill(hat); g.setColor(OUTLINE); g.draw(hat);
                g.setColor(new Color(151, 116, 185)); g.fillOval(115, 44, 11, 14);
            }
            case "ribbon" -> {
                Color ribbon = new Color(222, 124, 148);
                fillOutlined(g, polygon(146, 69, 132, 100, 147, 93, 155, 104, 161, 71), ribbon);
                fillOutlined(g, polygon(159, 67, 178, 97, 180, 85, 193, 88, 174, 62), ribbon);
                hat.moveTo(153, 62); hat.curveTo(139, 35, 119, 32, 120, 51);
                hat.lineTo(121, 77); hat.curveTo(123, 87, 143, 78, 153, 68);
                hat.curveTo(174, 41, 193, 36, 192, 53); hat.lineTo(189, 77);
                hat.curveTo(186, 88, 166, 75, 153, 62); hat.closePath();
                fillOutlined(g, hat, new Color(242, 160, 178));
                g.setColor(ribbon); g.drawLine(131, 54, 149, 64); g.drawLine(165, 65, 182, 53);
                circle(g, 148, 58, 18, ribbon);
            }
            case "tiara" -> {
                hat.moveTo(72, 79); hat.lineTo(69, 43); hat.quadTo(87, 70, 98, 46);
                hat.lineTo(120, 18); hat.lineTo(142, 46); hat.quadTo(153, 70, 171, 43);
                hat.lineTo(168, 79); hat.quadTo(120, 67, 72, 79); hat.closePath();
                fillOutlined(g, hat, new Color(218, 232, 236));
                g.setColor(new Color(123, 156, 171)); g.drawArc(77, 62, 86, 23, 10, 160);
                fillOutlined(g, polygon(120, 32, 132, 46, 120, 61, 108, 46), new Color(164, 141, 209));
                g.setColor(new Color(250, 247, 255)); g.drawLine(116, 44, 120, 38);
                circle(g, 85, 58, 8, new Color(244, 190, 207));
                circle(g, 147, 58, 8, new Color(244, 190, 207));
                circle(g, 116, 14, 8, new Color(250, 248, 231));
            }
            case "flower" -> {
                g.setColor(new Color(84, 131, 80)); g.drawLine(157, 74, 182, 94);
                fillOutlined(g, polygon(174, 85, 193, 74, 188, 92, 175, 94), new Color(128, 177, 104));
                for (int petal = 0; petal < 5; petal++) {
                    Graphics2D blossom = (Graphics2D) g.create();
                    try {
                        blossom.rotate(petal * Math.PI * 2 / 5, 166, 67);
                        fillOutlined(blossom, new Ellipse2D.Double(156, 39, 20, 30), new Color(255, 221, 226));
                    } finally { blossom.dispose(); }
                }
                circle(g, 156, 57, 20, new Color(245, 197, 81));
                g.setColor(new Color(255, 244, 183)); g.fillOval(160, 61, 6, 6);
            }
            case "nest" -> drawNest(g);
            default -> { }
        }
    }

    private void drawNest(Graphics2D g) {
        Path2D bowl = new Path2D.Double();
        bowl.moveTo(62, 45); bowl.quadTo(120, 24, 178, 45);
        bowl.quadTo(171, 84, 120, 87); bowl.quadTo(71, 83, 62, 45); bowl.closePath();
        fillOutlined(g, bowl, new Color(151, 104, 59));
        fillOutlined(g, new Ellipse2D.Double(63, 32, 114, 33), new Color(91, 62, 39));
        g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int[][] twigs = {
            {57, 42, 105, 32}, {78, 31, 129, 36}, {123, 33, 172, 39}, {146, 39, 185, 49},
            {56, 53, 103, 69}, {77, 57, 131, 72}, {105, 72, 179, 52}, {67, 67, 123, 80},
            {106, 81, 177, 65}, {85, 78, 156, 84}, {74, 45, 91, 29}, {155, 36, 169, 25}
        };
        for (int i = 0; i < twigs.length; i++) {
            int[] twig = twigs[i];
            g.setColor(i % 2 == 0 ? new Color(198, 150, 91) : new Color(123, 81, 45));
            g.drawLine(twig[0], twig[1], twig[2], twig[3]);
        }
        g.setColor(OUTLINE); g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(82, 38, 76, 24); g.drawLine(166, 29, 180, 26);
        g.drawLine(63, 56, 52, 63); g.drawLine(172, 61, 190, 67);
        fillOutlined(g, polygon(155, 38, 158, 23, 172, 20, 167, 34), new Color(134, 161, 88));
        g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    private void drawProp(Graphics2D g) {
        g.setFont(GameFonts.at(20));
        switch (activity) {
            case "math" -> {
                rounded(g, 160, 183, 44, 43, new Color(244, 177, 106));
                g.setColor(OUTLINE); g.drawString("3", 176, 212);
                rounded(g, 185, 148, 31, 31, new Color(157, 193, 213));
                g.setColor(OUTLINE); g.drawString("+", 191, 172);
            }
            case "logic" -> {
                rounded(g, 159, 172, 48, 57, new Color(199, 181, 219));
                g.setColor(OUTLINE); g.drawString("?", 177, 209);
                g.drawLine(42, 137, 27, 128); g.drawLine(42, 148, 25, 150);
            }
            case "spatial" -> {
                g.setColor(new Color(116, 174, 201));
                g.fillPolygon(new int[] {174, 203, 221, 192}, new int[] {185, 176, 194, 204}, 4);
                g.setColor(new Color(84, 135, 164));
                g.fillPolygon(new int[] {192, 221, 221, 192}, new int[] {204, 194, 225, 235}, 4);
                g.setColor(new Color(167, 206, 222));
                g.fillPolygon(new int[] {174, 192, 192, 174}, new int[] {185, 204, 235, 216}, 4);
                g.setColor(OUTLINE); g.drawPolygon(new int[] {174, 203, 221, 221, 192, 174},
                        new int[] {185, 176, 194, 225, 235, 216}, 6);
            }
            case "memory" -> {
                rounded(g, 166, 170, 42, 57, new Color(244, 204, 214));
                g.setColor(OUTLINE); g.drawString("♪", 178, 207);
                g.drawArc(24, 91, 28, 28, 50, 260); g.drawLine(29, 94, 27, 82);
            }
            case "attention" -> {
                g.setColor(OUTLINE); g.setStroke(new BasicStroke(9, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(176, 194, 197, 170);
                g.setStroke(new BasicStroke(4)); g.setColor(new Color(211, 239, 237)); g.fillOval(183, 132, 39, 39);
                g.setColor(OUTLINE); g.drawOval(183, 132, 39, 39); g.setColor(new Color(91, 156, 132)); g.fillOval(199, 147, 9, 9);
            }
            case "flexibility" -> {
                rounded(g, 164, 168, 44, 58, new Color(244, 220, 144));
                g.setColor(new Color(111, 151, 192)); g.fillOval(172, 177, 15, 15);
                g.setColor(new Color(191, 132, 108)); g.fillRect(185, 200, 15, 15);
                g.setColor(OUTLINE); g.drawString("↔", 25, 159);
            }
            default -> { }
        }
        g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    private static void circle(Graphics2D g, int x, int y, int diameter, Color color) {
        g.setColor(color); g.fillOval(x, y, diameter, diameter); g.setColor(OUTLINE); g.drawOval(x, y, diameter, diameter);
    }

    private static void rounded(Graphics2D g, int x, int y, int width, int height, Color color) {
        g.setColor(color); g.fillRoundRect(x, y, width, height, 6, 6);
        g.setColor(OUTLINE); g.drawRoundRect(x, y, width, height, 6, 6);
    }

    private static Path2D polygon(double... coordinates) {
        Path2D path = new Path2D.Double();
        path.moveTo(coordinates[0], coordinates[1]);
        for (int i = 2; i < coordinates.length; i += 2) path.lineTo(coordinates[i], coordinates[i + 1]);
        path.closePath();
        return path;
    }

    private static void fillOutlined(Graphics2D g, java.awt.Shape shape, Color color) {
        g.setColor(color); g.fill(shape); g.setColor(OUTLINE); g.draw(shape);
    }
}
