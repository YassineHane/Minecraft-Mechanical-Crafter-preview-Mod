import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draws the mod's textures. Run from the project folder: java art/GenerateTextures.java */
public class GenerateTextures {
    static final String OUT = "src/main/resources/assets/mechanical_crafter_preview/textures/";
    // Rim and pale line
    static final int RIM_LIGHT = 0xFF8FB0FF, RIM_HIGHLIGHT = 0xFFB4CBFF, RIM_DARK = 0xFF6A8BEA, RIM_CORNER = 0xFF7C9DF6;
    static final int LINE = 0xFFE6F8FF, LINE_CORNER = 0xFFBFD5FF;
    // Paper, darker than the rim so that white lines and items stand out
    static final int PAPER_A = 0xFF3E62C6, PAPER_B = 0xFF3A5CBC, PAPER_FOLD = 0xFF5377D6;
    static final int GRID = 0xFFF2F8FF;

    public static void main(String[] args) throws Exception {
        board(true, "item/blueprint_board.png");
        board(false, "item/blueprint_board_back.png");
        icon();
        pin();
    }

    /** Chunky 32x32 pixel art at 8x size; the front adds a fine 5x5 grid on top. */
    static void board(boolean front, String name) throws Exception {
        int cells = 32, px = 8, size = cells * px;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++)
                img.setRGB(x, y, frame(x / px, y / px, cells));
        if (front) {
            // Keep in sync with the constants in BlueprintRenderer
            int left = 33, top = 46, cell = 38, line = 2;
            for (int i = 0; i <= 5; i++) {
                fill(img, left + i * cell - line / 2, top - line / 2, line, 5 * cell + line, GRID);
                fill(img, left - line / 2, top + i * cell - line / 2, 5 * cell + line, line, GRID);
            }
        }
        save(img, name);
    }

    static int frame(int x, int y, int n) {
        int last = n - 1;
        boolean left = x == 0, top = y == 0, right = x == last, bottom = y == last;
        if (left || top || right || bottom) {
            if ((left && bottom) || (right && top)) return RIM_CORNER;
            boolean fold = x == 5 || y == 5;
            if (right || bottom) return fold ? RIM_LIGHT : RIM_DARK;
            return fold ? RIM_HIGHLIGHT : RIM_LIGHT;
        }
        boolean lineX = x == 1 || x == last - 1, lineY = y == 1 || y == last - 1;
        if (lineX && lineY) return LINE_CORNER;
        if (lineX || lineY) return LINE;
        // Worn marks along the edges, like folded paper
        if (x == last - 2 && y % 2 == 1) return PAPER_FOLD;
        if (y == last - 2 && x % 2 == 0) return PAPER_FOLD;
        return ((x / 2 + y / 2) & 1) == 0 ? PAPER_A : PAPER_B;
    }

    static void icon() throws Exception {
        String[] rows = {
            "................",
            ".LLLLLLLLLLLLLc.",
            ".LwwwwwwwwwwwwD.",
            ".LwaaaaaaaaaawD.",
            ".LwaggaggaggawD.",
            ".LwaggaggaggawD.",
            ".LwaaaaaaaaaawD.",
            ".LwaggaggaggawD.",
            ".LwaggaggaggawD.",
            ".LwaaaaaaaaaawD.",
            ".LwaggaggaggawD.",
            ".LwaggaggaggawD.",
            ".LwaaaaaaaaaawD.",
            ".LwwwwwwwwwwwwD.",
            ".cDDDDDDDDDDDDD.",
            "................"};
        draw(rows, "item/mechanical_crafter_blueprint.png");
    }

    /** Push pin for the JEI button. */
    static void pin() throws Exception {
        String[] rows = {
            ".....o...",
            "....oro..",
            "...orrro.",
            "..orhrrro",
            ".orrrrro.",
            "..orrro..",
            "..soro...",
            ".s..o....",
            "s........"};
        draw(rows, "gui/pin.png");
    }

    static void draw(String[] rows, String name) throws Exception {
        BufferedImage img = new BufferedImage(rows[0].length(), rows.length, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++)
            for (int x = 0; x < rows[y].length(); x++)
                img.setRGB(x, y, switch (rows[y].charAt(x)) {
                    case 'L' -> RIM_LIGHT;
                    case 'D' -> RIM_DARK;
                    case 'c' -> RIM_CORNER;
                    case 'w' -> LINE;
                    case 'a' -> PAPER_A;
                    case 'g' -> 0xFFC9DCFF;
                    case 'o' -> 0xFF5A1414;
                    case 'r' -> 0xFFD8453B;
                    case 'h' -> 0xFFFFB0A0;
                    case 's' -> 0xFF3A3A3A;
                    default -> 0;
                });
        save(img, name);
    }

    static void fill(BufferedImage img, int x0, int y0, int w, int h, int color) {
        for (int y = y0; y < y0 + h; y++)
            for (int x = x0; x < x0 + w; x++) img.setRGB(x, y, color);
    }

    static void save(BufferedImage img, String name) throws Exception {
        File file = new File(OUT + name);
        file.getParentFile().mkdirs();
        ImageIO.write(img, "png", file);
    }
}
