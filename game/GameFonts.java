package brainclassroom.game;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;

/** 앱과 독립 게임이 함께 사용하는, 배포 파일에 포함된 한컴 말랑말랑 Bold. */
public final class GameFonts {
    private static final String RESOURCE = "/fonts/HancomMalangMalang-Bold.ttf";
    private static final Font BASE = load();
    private static boolean installed;

    private GameFonts() { }

    private static Font load() {
        try (InputStream input = GameFonts.class.getResourceAsStream(RESOURCE)) {
            if (input == null) throw new IOException("폰트 리소스가 없습니다: " + RESOURCE);
            Font font = Font.createFont(Font.TRUETYPE_FONT, input);
            // Swing HTML도 같은 글꼴 이름을 찾도록 JVM 안에서만 등록한다.
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
            return font;
        } catch (IOException | FontFormatException error) {
            throw new IllegalStateException("게임 글꼴을 불러오지 못했습니다. 리소스를 포함해 다시 빌드해 주세요.", error);
        }
    }

    /** 원본 Bold 윤곽을 사용하며 가짜 굵게 효과를 추가하지 않는다. */
    public static Font at(float size) {
        install();
        return BASE.deriveFont(Font.PLAIN, size);
    }

    /** Swing HTML의 이름 조회에는 등록된 영문 패밀리 이름을 사용한다. */
    public static String family() { return BASE.getFamily(java.util.Locale.ROOT); }

    /** 입력창·목록·드롭다운·툴팁 등 Swing 기본 컨트롤에도 동일한 폰트를 지정한다. */
    public static synchronized void install() {
        if (installed) return;
        var defaults = UIManager.getDefaults();
        for (Object key : new ArrayList<>(defaults.keySet())) {
            Object value = defaults.get(key);
            if (value instanceof Font font) {
                UIManager.put(key, new FontUIResource(BASE.deriveFont(Font.PLAIN, font.getSize2D())));
            }
        }
        installed = true;
    }
}
