package brainclassroom.frontend;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

/** 보이지 않는 12×12 격자에 물체의 전체 외곽을 예약해 서로 겹치지 않게 배치한다. */
final class MathObjectLayout {
    private static final int GRID_SIZE = 12;
    static final int DRAW_SIZE = 100;

    private MathObjectLayout() { }

    /** 몸통 외에 공룡의 꼬리·머리, 양의 얼굴, 외곽선 두께까지 포함한다. */
    static Rectangle2D.Double objectBounds(String object) {
        return switch (object) {
            case "공룡" -> new Rectangle2D.Double(-102, -55, 179, 112);
            case "양" -> new Rectangle2D.Double(-52, -55, 129, 112);
            default -> new Rectangle2D.Double(-55, -55, 110, 112);
        };
    }

    static List<Rectangle2D.Double> arrange(int count, int width, int height, int maximumSize, String object) {
        return arrange(count, width, height, maximumSize, object, false);
    }

    static List<Rectangle2D.Double> arrange(int count, int width, int height, int maximumSize,
            String object, boolean clusterChoices) {
        if (count < 1 || count > GRID_SIZE * GRID_SIZE) throw new IllegalArgumentException("물체 개수를 확인해 주세요.");
        if (width <= 0 || height <= 0) return List.of();
        Rectangle2D.Double glyph = objectBounds(object);
        double maximumScale = maximumSize / (double) DRAW_SIZE;
        double gap = Math.max(4, maximumSize * 0.22);
        int columns = count <= 3 ? count : count == 4 ? 2 : 3;
        int rows = (count + columns - 1) / columns;
        double gridWidth = width, gridHeight = height;
        if (count <= 6) {
            // 적은 물체는 같은 격자를 작게 모아 카드 중앙에서 한 묶음으로 읽히게 한다.
            gridWidth = Math.min(width, columns * (glyph.width * maximumScale + gap));
            gridHeight = Math.min(height, rows * (glyph.height * maximumScale + gap));
        } else {
            double bestScale = -1, bestBalance = Double.POSITIVE_INFINITY;
            int bestWaste = Integer.MAX_VALUE;
            for (int candidate = 1; candidate <= GRID_SIZE; candidate++) {
                int candidateRows = (count + candidate - 1) / candidate;
                if (candidateRows > GRID_SIZE) continue;
                double scale = scaleFor(candidate, candidateRows, width, height, glyph, gap, maximumScale);
                int waste = candidate * candidateRows - count;
                double balance = Math.abs(Math.log(candidate * glyph.width / (candidateRows * glyph.height)
                        / (width / (double) height)));
                if (scale > bestScale + 0.000001
                        || (Math.abs(scale - bestScale) < 0.000001
                        && (waste < bestWaste || (waste == bestWaste && balance < bestBalance)))) {
                    columns = candidate; rows = candidateRows;
                    bestScale = scale; bestWaste = waste; bestBalance = balance;
                }
            }
        }
        double scale = scaleFor(columns, rows, gridWidth, gridHeight, glyph, gap, maximumScale);
        if (scale <= 0) return List.of();
        int columnSpan = GRID_SIZE / columns, rowSpan = GRID_SIZE / rows;
        double itemWidth = glyph.width * scale, itemHeight = glyph.height * scale;
        if (clusterChoices || count <= 6) {
            // 선택지는 개수에 관계없이 물체 사이의 안전 간격만 남기고 전체 묶음을 중앙에 모은다.
            gridWidth = (itemWidth + gap) * GRID_SIZE / columnSpan;
            gridHeight = (itemHeight + gap) * GRID_SIZE / rowSpan;
        }
        double top = (height - gridHeight) / 2;
        double left = (width - gridWidth) / 2;
        List<Rectangle2D.Double> result = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            int row = index / columns, column = index % columns;
            int inRow = Math.min(columns, count - row * columns);
            double gridX = (GRID_SIZE - inRow * columnSpan) / 2.0 + (column + 0.5) * columnSpan;
            double gridY = (GRID_SIZE - rows * rowSpan) / 2.0 + (row + 0.5) * rowSpan;
            result.add(new Rectangle2D.Double(left + gridX * gridWidth / GRID_SIZE - itemWidth / 2,
                    top + gridY * gridHeight / GRID_SIZE - itemHeight / 2, itemWidth, itemHeight));
        }
        return List.copyOf(result);
    }

    private static double scaleFor(int columns, int rows, double width, double height,
            Rectangle2D.Double glyph, double gap, double maximumScale) {
        double cellWidth = width / GRID_SIZE * (GRID_SIZE / columns);
        double cellHeight = height / GRID_SIZE * (GRID_SIZE / rows);
        return Math.min(maximumScale, Math.min((cellWidth - gap) / glyph.width, (cellHeight - gap) / glyph.height));
    }
}
