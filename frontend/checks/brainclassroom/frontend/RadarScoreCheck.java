package brainclassroom.frontend;

import brainclassroom.onboarding.AssessmentResult;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Optional;
import javax.imageio.ImageIO;

final class RadarScoreCheck {
    private RadarScoreCheck() { }

    static void verify() {
        var result = result(new int[] {3000, 2000, 3012, 2250, 10000, 0}, true);
        check(result.areas().stream().map(AssessmentResult.AreaResult::finalScore).toList()
                .equals(java.util.List.of(1000, 500, 250, 750, 1000, 0)), "chart uses converted final scores");
        check(result.maximumScore() == 1000, "scores are not capped at 100");
        check(result.relativeScore(result.areas().get(1)) == .5, "half score uses half radius");
        check(result.relativeScore(result.areas().get(2)) == .25, "quarter score uses quarter radius");
        check(result.relativeScore(result.areas().get(4)) == 1, "tied highest score reaches outer corner");
        check(result.strengthTitles().equals("수학능력, 주의집중력"), "strength text uses the actual highest areas");
        RadarChart chart = new RadarChart(Optional.of(result));
        chart.setSize(650, 500);
        BufferedImage image = paint(chart);
        // Known chart geometry at 650×500: center (325,234), outer radius 196.
        check(greenNear(image, 325, 38), "highest-score vertex touches the outer corner");
        check(greenNear(image, 409, 185), "500-point vertex is halfway along its axis");
        check(greenNear(image, 155, 332), "tied highest score touches its own outer corner");
        check(chart.getAccessibleContext().getAccessibleDescription().contains("바깥 기준 1000점"), "accessible maximum matches plotted scale");
        save(image, "radar-relative-scores.png");
        var reordered = result(new int[] {300, 400, 1000, 600, 700, 1800}, true);
        check(reordered.maximumScore() == 200 && reordered.strengthTitles().equals("기억력")
                && reordered.relativeScore(reordered.areas().get(5)) == .5,
                "strength and outer maximum use converted scores, not the largest raw score");
        var empty = result(new int[6], false);
        var zero = result(new int[6], true);
        for (var values : java.util.List.of(empty, zero)) {
            check(values.maximumScore() == 0 && values.areas().stream().allMatch(area -> values.relativeScore(area) == 0),
                    "zero and unanswered records never divide by zero");
            var edge = new RadarChart(Optional.of(values)); edge.setSize(650, 500);
            BufferedImage drawn = paint(edge);
            check(!greenNear(drawn, 325, 38), "zero score never appears at full radius");
            check(greenNear(drawn, 325, 234) == values.areas().getFirst().hasResponses(), "unanswered is distinct from submitted zero");
        }
        System.out.println("Relative radar OK: uncapped scores, half/quarter radii, tied maxima, zero and unanswered records");
    }

    private static AssessmentResult result(int[] scores, boolean answered) {
        var areas = new ArrayList<AssessmentResult.AreaResult>();
        for (int i = 0; i < 6; i++) {
            var area = LearningArea.catalog().get(i);
            areas.add(new AssessmentResult.AreaResult(area.id(), area.title(), scores[i] > 0 ? 4 : 0,
                    answered ? 5 : 0, 2000, 3, scores[i]));
        }
        return new AssessmentResult(areas);
    }
    private static boolean greenNear(BufferedImage image, int x, int y) {
        for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 2; dy++)
            if ((image.getRGB(x + dx, y + dy) & 0xffffff) == (Ui.GREEN.getRGB() & 0xffffff)) return true;
        return false;
    }
    private static BufferedImage paint(RadarChart chart) {
        var image = new BufferedImage(chart.getWidth(), chart.getHeight(), BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics(); chart.paint(graphics); graphics.dispose(); return image;
    }
    private static void save(BufferedImage image, String name) {
        try { ImageIO.write(image, "png", Path.of("build", name).toFile()); }
        catch (java.io.IOException error) { throw new AssertionError(error); }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
