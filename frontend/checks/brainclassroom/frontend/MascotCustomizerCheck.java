package brainclassroom.frontend;

import brainclassroom.model.MascotStyle;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashSet;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JPanel;

/** 이전 꾸미기 호환, 품목 렌더링과 그림 카드의 실제 마우스 입력을 검증한다. */
final class MascotCustomizerCheck {
    private MascotCustomizerCheck() { }

    static void verify() {
        String migrated = "mascot-v2|black|parted|beret|none";
        for (String old : java.util.List.of("none", "mustache", "chin", "round")) {
            String legacy = "mascot-v1|black|parted|beret|" + old;
            check(MascotStyle.fromAvatar(legacy).encode().equals(migrated), "기존 옷·헤어·모자를 보존하며 수염 제거");
            check(Arrays.equals(pixels(badge(legacy)), pixels(badge(migrated))), "기존 수염은 화면에도 나타나지 않음");
        }
        check(MascotStyle.fromAvatar("곰").equals(MascotStyle.DEFAULT), "이전 동물 코드 호환");
        var images = new HashSet<Integer>();
        for (String glasses : MascotStyle.GLASSES) {
            var style = new MascotStyle("yellow", "curly", "crown", glasses);
            check(MascotStyle.fromAvatar(style.encode()).equals(style), "안경 저장 코드 왕복");
            images.add(Arrays.hashCode(pixels(badge(style.encode()))));
        }
        check(images.size() == MascotStyle.GLASSES.size(), "모든 안경 선택이 구별되는 그림으로 표시");
        expectInvalid("mascot-v2|yellow|short|none|mustache");
        expectInvalid("mascot-v1|yellow|short|none|unknown");

        var panel = new MascotCustomizerPanel("mascot-v1|black|parted|beret|round");
        panel.setSize(1044, 500); layout(panel);
        check(find(panel, "mascot-tab-beard") == null, "수염 탭 제거");
        click(panel, "mascot-tab-glasses"); layout(panel);
        JPanel grid = (JPanel) find(panel, "mascot-choice-grid");
        check(grid.getComponentCount() == 16, "2행 × 8열 카드");
        check(grid.getComponent(0).getY() < grid.getComponent(8).getY(), "카드 두 행 배치");
        check(grid.getComponent(0).getWidth() == grid.getComponent(0).getHeight(), "정사각형 그림 카드");
        AbstractButton card = button(panel, "mascot-glasses-round");
        Component image = find(card, "mascot-thumbnail-glasses-round");
        check(red(paint(card)) == 0, "마우스 없는 안경 카드에 빨간 테두리 없음");
        mouse(image, MouseEvent.MOUSE_ENTERED, 0, 12, 12);
        check(red(paint(card)) > 40, "안경 그림 위에도 빨간 호버 테두리");
        mouse(image, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1, 12, 12);
        mouse(image, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1, 12, 12);
        check(card.isSelected() && MascotStyle.fromAvatar(panel.avatar()).glasses().equals("round"), "그림 클릭으로 안경 선택");
        mouse(image, MouseEvent.MOUSE_EXITED, 0, -100, -100);
        check(red(paint(card)) == 0, "선택한 안경도 마우스가 나가면 빨간 테두리 제거");
        click(panel, "mascot-tab-clothes");
        click(panel, "mascot-clothes-blue");
        click(panel, "mascot-tab-glasses"); layout(panel);
        check(button(panel, "mascot-glasses-round").isSelected(), "탭 이동 뒤 안경 선택 유지");
        check(MascotStyle.fromAvatar(panel.avatar()).clothes().equals("blue"), "분야별 선택 독립 유지");
        check(!button(panel, "mascot-unavailable-4").isEnabled(), "물음표 카드 비활성");
        panel.setChoicesEnabled(false);
        String pending = panel.avatar();
        click(panel, "mascot-glasses-square"); click(panel, "mascot-tab-hat");
        check(panel.avatar().equals(pending) && button(panel, "mascot-tab-glasses").isSelected(), "저장 중 탭과 품목 변경 차단");
        panel.setChoicesEnabled(true);
        check(button(panel, "mascot-glasses-square").isEnabled() && !button(panel, "mascot-unavailable-4").isEnabled(),
                "저장 후 실제 품목만 다시 활성화");
        for (String key : java.util.List.of("hair", "hat")) {
            click(panel, "mascot-tab-" + key); layout(panel);
            var additions = key.equals("hair") ? MascotStyle.HAIR.subList(4, 8) : MascotStyle.HATS.subList(4, 8);
            for (String value : additions) {
                AbstractButton choice = button(panel, "mascot-" + key + "-" + value);
                Component thumbnail = find(choice, "mascot-thumbnail-" + key + "-" + value);
                mouse(thumbnail, MouseEvent.MOUSE_ENTERED, 0, 12, 12);
                check(red(paint(choice)) > 40, "새 품목 그림 위의 빨간 모서리 표시");
                mouse(thumbnail, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1, 12, 12);
                mouse(thumbnail, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1, 12, 12);
                var selected = MascotStyle.fromAvatar(panel.avatar());
                check((key.equals("hair") ? selected.hair() : selected.hat()).equals(value), "새 품목 그림 클릭 선택");
                mouse(thumbnail, MouseEvent.MOUSE_EXITED, 0, -100, -100);
                check(red(paint(choice)) == 0, "새 품목 선택 후 이탈 시 빨간 모서리 제거");
            }
        }
        for (String key : java.util.List.of("clothes", "hair", "hat", "glasses")) {
            click(panel, "mascot-tab-" + key); layout(panel);
            try {
                javax.imageio.ImageIO.write(paint(panel), "png", java.nio.file.Path.of("build", "mascot-cards-" + key + ".png").toFile());
            } catch (java.io.IOException error) { throw new IllegalStateException(error); }
        }
        renderWardrobe();
        System.out.println("Mascot cards OK: legacy migration, long hairstyles, headwear, outfits, thumbnail hover/click and save locking");
    }

    private static void renderWardrobe() {
        var sheet = new BufferedImage(1280, 900, BufferedImage.TYPE_INT_RGB);
        var g = sheet.createGraphics();
        try {
            g.setColor(new java.awt.Color(247, 248, 239)); g.fillRect(0, 0, 1280, 900);
            var categories = java.util.List.of("hair", "hat", "clothes");
            var titles = java.util.List.of("헤어", "모자와 머리 장식", "옷");
            for (int row = 0; row < categories.size(); row++) {
                String category = categories.get(row);
                var values = row == 0 ? MascotStyle.HAIR : row == 1 ? MascotStyle.HATS : MascotStyle.CLOTHES;
                g.setFont(brainclassroom.game.GameFonts.at(21)); g.setColor(Ui.GREEN);
                g.drawString(titles.get(row), 18, row * 300 + 27);
                var variants = new HashSet<Integer>();
                for (int column = 0; column < values.size(); column++) {
                    String value = values.get(column);
                    var style = new MascotStyle(row == 2 ? value : "cream", row == 0 ? value : "short",
                            row == 1 ? value : "none", "none");
                    check(MascotStyle.fromAvatar(style.encode()).equals(style), "꾸미기 코드 왕복: " + value);
                    AvatarBadge avatar = badge(style.encode());
                    variants.add(Arrays.hashCode(pixels(avatar)));
                    avatar.setSize(160, 225);
                    var cell = (java.awt.Graphics2D) g.create(column * 160, row * 300 + 35, 160, 225);
                    avatar.paint(cell); cell.dispose();
                    String label = MascotStyle.label(category, value);
                    g.setFont(brainclassroom.game.GameFonts.at(16)); g.setColor(Ui.INK);
                    g.drawString(label, column * 160 + (160 - g.getFontMetrics().stringWidth(label)) / 2, row * 300 + 281);
                }
                check(variants.size() == values.size(), "카테고리 안의 모든 품목을 서로 구별해 표시: " + category);
            }
            javax.imageio.ImageIO.write(sheet, "png", java.nio.file.Path.of("build", "mascot-wardrobe-sheet.png").toFile());
        } catch (java.io.IOException error) { throw new IllegalStateException(error); }
        finally { g.dispose(); }
    }

    private static AvatarBadge badge(String avatar) {
        AvatarBadge badge = new AvatarBadge(avatar); badge.setSize(240, 300); return badge;
    }
    private static void expectInvalid(String value) {
        try { MascotStyle.fromAvatar(value); throw new AssertionError("invalid code accepted"); }
        catch (IllegalArgumentException expected) { }
    }
    private static void click(Container parent, String name) { button(parent, name).doClick(0); }
    private static AbstractButton button(Container parent, String name) {
        Component component = find(parent, name);
        if (!(component instanceof AbstractButton button)) throw new AssertionError("missing button: " + name);
        return button;
    }
    private static Component find(Container parent, String name) {
        if (name.equals(parent.getName())) return parent;
        for (Component child : parent.getComponents()) {
            if (name.equals(child.getName())) return child;
            if (child instanceof Container container) {
                Component found = find(container, name); if (found != null) return found;
            }
        }
        return null;
    }
    private static void layout(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) if (child instanceof Container container) layout(container);
    }
    private static void mouse(Component child, int id, int button, int x, int y) {
        child.dispatchEvent(new MouseEvent(child, id, System.currentTimeMillis(), 0, x, y, 1, false, button));
    }
    private static BufferedImage paint(JComponent component) {
        var result = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_ARGB);
        var g = result.createGraphics(); component.paint(g); g.dispose(); return result;
    }
    private static int[] pixels(JComponent component) {
        BufferedImage image = paint(component); return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }
    private static int red(BufferedImage image) {
        int count = 0;
        for (int pixel : image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth())) {
            if ((pixel >>> 24) != 0 && ((pixel >> 16) & 255) > 210 && ((pixel >> 8) & 255) < 110 && (pixel & 255) < 85) count++;
        }
        return count;
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
