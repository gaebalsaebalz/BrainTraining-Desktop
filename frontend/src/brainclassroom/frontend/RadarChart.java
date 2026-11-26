package brainclassroom.frontend;

import brainclassroom.game.GameFonts;

import brainclassroom.onboarding.AssessmentResult;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.Optional;
import javax.swing.JPanel;

/** 같은 테스트의 환산된 최종 최고점이 바깥 꼭짓점에 닿도록 여섯 분야의 점수 비율을 표시한다. */
@SuppressWarnings("serial")
public final class RadarChart extends JPanel {
    private static final long serialVersionUID = 1L;
    private final Optional<AssessmentResult> result;
    private final boolean showScaleCaption;

    public RadarChart(Optional<AssessmentResult> result) {
        this(result, true);
    }

    RadarChart(Optional<AssessmentResult> result, boolean showScaleCaption) {
        this.result = java.util.Objects.requireNonNull(result);
        this.showScaleCaption = showScaleCaption;
        setOpaque(false);
        setPreferredSize(new Dimension(400, 330));
        setName("assessment-radar");
        String description = result.map(value -> value.areas().stream()
                .map(area -> area.title() + " " + scoreText(area))
                .collect(java.util.stream.Collectors.joining(", "))).orElse("아직 테스트 기록이 없습니다.");
        description += result.map(value -> "; 바깥 기준 " + value.maximumScore() + "점 · 최고점 대비 상대 크기"
                + (value.usesLegacyScores() ? " · 이전 점수 방식" : "")).orElse("");
        getAccessibleContext().setAccessibleName("6개 분야 테스트 상대 점수 그래프");
        getAccessibleContext().setAccessibleDescription(description);
        setToolTipText(description);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double cx = getWidth() / 2.0;
            double plotHeight = getHeight() - 32.0;
            double cy = plotHeight / 2.0;
            double radius = Math.max(10, Math.min(getWidth() / 2.0 - 83, plotHeight / 2.0 - 38));
            for (int ring = 1; ring <= 4; ring++) {
                g.setColor(new Color(199, 215, 202));
                g.draw(polygon(cx, cy, radius * ring / 4.0, null));
            }
            for (int axis = 0; axis < 6; axis++) {
                double angle = angle(axis);
                g.drawLine((int) cx, (int) cy, (int) (cx + Math.cos(angle) * radius), (int) (cy + Math.sin(angle) * radius));
            }
            if (result.isPresent()) {
                double[] values = result.get().areas().stream()
                        .mapToDouble(result.get()::relativeScore).toArray();
                g.setStroke(new BasicStroke(2.5f));
                if (result.get().areas().stream().allMatch(AssessmentResult.AreaResult::hasResponses)) {
                    Path2D shape = polygon(cx, cy, radius, values);
                    g.setColor(new Color(58, 145, 111, 65));
                    g.fill(shape);
                    g.setColor(Ui.GREEN);
                    g.draw(shape);
                }
                g.setColor(Ui.GREEN);
                for (int axis = 0; axis < 6; axis++) {
                    if (!result.get().areas().get(axis).hasResponses()) {
                        continue;
                    }
                    int x = (int) (cx + Math.cos(angle(axis)) * radius * values[axis]);
                    int y = (int) (cy + Math.sin(angle(axis)) * radius * values[axis]);
                    g.fillOval(x - 4, y - 4, 8, 8);
                }
            }
            g.setFont(GameFonts.at(12));
            for (int axis = 0; axis < 6; axis++) {
                String title = LearningArea.catalog().get(axis).title();
                String value = result.isPresent()
                        ? " " + scoreText(result.get().areas().get(axis)) : "";
                String text = title + value;
                int x = (int) (cx + Math.cos(angle(axis)) * (radius + 30));
                int y = (int) (cy + Math.sin(angle(axis)) * (radius + 30));
                int width = g.getFontMetrics().stringWidth(text);
                x = Math.max(2, Math.min(getWidth() - width - 2, x - width / 2));
                g.setColor(Ui.INK);
                g.drawString(text, x, y + 5);
            }
            if (showScaleCaption) {
                g.setFont(GameFonts.at(11));
                g.setColor(Ui.INK);
                String caption = result.isPresent()
                        ? result.get().areas().stream().allMatch(AssessmentResult.AreaResult::hasResponses)
                                ? "중심 0 · 바깥 " + result.get().maximumScore() + "점 · 최고점 대비 크기"
                                : "미응답 제외 · 바깥 기준 " + result.get().maximumScore() + "점"
                        : "테스트 후 그래프가 나타나요";
                if (result.isPresent() && result.get().usesLegacyScores()) caption = "이전 방식 기록 · 최고점 대비 크기";
                g.drawString(caption, Math.max(4, (getWidth() - g.getFontMetrics().stringWidth(caption)) / 2), getHeight() - 6);
            }
        } finally {
            g.dispose();
        }
    }

    private static double angle(int axis) {
        return -Math.PI / 2 + axis * Math.PI / 3;
    }

    static String scoreText(AssessmentResult.AreaResult area) {
        return area.hasResponses() ? area.finalScore() + "점" : "미응답";
    }

    private static Path2D polygon(double cx, double cy, double radius, double[] values) {
        Path2D path = new Path2D.Double();
        for (int axis = 0; axis < 6; axis++) {
            double value = values == null ? 1 : values[axis];
            double x = cx + Math.cos(angle(axis)) * radius * value;
            double y = cy + Math.sin(angle(axis)) * radius * value;
            if (axis == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.closePath();
        return path;
    }
}
