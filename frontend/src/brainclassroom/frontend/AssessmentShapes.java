package brainclassroom.frontend;

import java.awt.Polygon;

/** 측정 화면들이 같은 비율로 사용하는 공용 도형. */
final class AssessmentShapes {
    private AssessmentShapes() {
    }

    /** 주어진 변 길이에 맞춰 무게중심이 원점에 가까운 정삼각형을 만든다. */
    static Polygon equilateralTriangle(int sideLength) {
        if (sideLength <= 0) {
            throw new IllegalArgumentException("정삼각형의 변 길이는 양수여야 합니다.");
        }
        int leftX = -sideLength / 2;
        int rightX = leftX + sideLength;
        int height = (int) Math.round(sideLength * Math.sqrt(3.0) / 2.0);
        int topY = -(int) Math.round(height * 2.0 / 3.0);
        int bottomY = topY + height;
        return new Polygon(new int[] {0, leftX, rightX},
                new int[] {topY, bottomY, bottomY}, 3);
    }
}
