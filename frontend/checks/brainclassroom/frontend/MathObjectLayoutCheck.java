package brainclassroom.frontend;

import brainclassroom.onboarding.StarterAssessmentService;
import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

final class MathObjectLayoutCheck {
    private MathObjectLayoutCheck() { }

    public static void main(String[] args) throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(MathObjectLayoutCheck::verify);
    }

    static void verify() {
        for (String object : List.of("기차", "양", "공룡", "로봇", "블록", "별", "공", "사과")) {
            for (int[] size : new int[][] {{180, 90}, {286, 118}, {470, 240}}) {
                for (int count = 1; count <= 27; count++) {
                    var items = MathObjectLayout.arrange(count, size[0], size[1], 29, object, true);
                    check(items.size() == count, "모든 물체 표시");
                    for (int index = 0; index < items.size(); index++) {
                        var item = items.get(index);
                        check(item.x >= 0 && item.y >= 0 && item.getMaxX() <= size[0] + 0.001
                                && item.getMaxY() <= size[1] + 0.001, "꼬리·얼굴도 표시 영역 안에 배치");
                        var padded = new Rectangle2D.Double(item.x - 1, item.y - 1, item.width + 2, item.height + 2);
                        for (int other = index + 1; other < items.size(); other++)
                            check(!padded.intersects(items.get(other)), "물체 외곽 사이에도 빈 간격 유지");
                        if (index + 1 < items.size()) {
                            var next = items.get(index + 1);
                            if (Math.abs(item.y - next.y) < 0.001)
                                check(next.x - item.getMaxX() <= 8, "많은 물체도 선택지 폭에 맞춰 흩뜨리지 않음");
                        }
                    }
                }
            }
            for (int count = 1; count <= 6; count++) {
                var items = MathObjectLayout.arrange(count, 640, 480, 42, object);
                var cluster = (Rectangle2D) items.getFirst().clone();
                items.forEach(item -> Rectangle2D.union(cluster, item, cluster));
                check(Math.abs(cluster.getCenterX() - 320) < 0.001
                        && Math.abs(cluster.getCenterY() - 240) < 0.001, "적은 물체 묶음은 중앙 정렬");
                check(cluster.getWidth() < 320 && cluster.getHeight() < 160, "6개 이하는 넓게 흩어지지 않고 모임");
            }
        }
        renderExamples();
        System.out.println("Math layout OK: 1–27 compact choice groups, eight shapes, three sizes, no overlaps and centered small targets");
    }

    private static void renderExamples() {
        var image = new BufferedImage(1280, 352, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        graphics.setColor(new Color(255, 188, 169)); graphics.fillRect(0, 0, 1280, 352);
        List<String> objects = List.of("양", "기차", "로봇", "공룡");
        List<String> colors = List.of("분홍", "주황", "파랑", "초록");
        for (int row = 0; row < 2; row++) {
            int count = row == 0 ? 6 : 27;
            var choices = java.util.stream.IntStream.range(0, 4)
                    .mapToObj(index -> colors.get(index) + "|" + objects.get(index) + "|" + count).toList();
            var view = new StarterAssessmentService.QuestionView("layout", "math", "수학능력", 1, 1, 3,
                    "배치 확인", choices, List.of(), StarterAssessmentService.Phase.ANSWER,
                    "", "초록|사과|20", 2, 0, 30_000, 0, 0, 0);
            for (int column = 0; column < 4; column++) {
                var button = QuestionVisualPanel.choiceButton(view, column);
                button.setSize(304, 140);
                var cell = graphics.create(column * 320 + 8, row * 176 + 28, 304, 140);
                button.paint(cell); cell.dispose();
                graphics.setFont(brainclassroom.game.GameFonts.at(18)); graphics.setColor(Ui.INK);
                graphics.drawString(objects.get(column) + " " + count + "개", column * 320 + 14, row * 176 + 22);
            }
        }
        graphics.dispose();
        try { ImageIO.write(image, "png", Path.of("build", "math-object-grid.png").toFile()); }
        catch (java.io.IOException error) { throw new AssertionError(error); }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
