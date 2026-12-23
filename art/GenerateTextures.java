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
    // Title block and grid on the front
    static final int TITLE_FILL = 0xFF2E50AC, GRID_FILL = 0xFF3557B4, GRID_LINE = 0xFF5E82E0, GRID_BORDER = 0xFFA9C4FF;
    static final int ICON_CELL = 0xFFC9DCFF;
    // Corners of the rim, from light to dark. The first size has none.
    static final int[] IRON = {0xFFDEDEDE, 0xFFB4B4B4, 0xFF7A7A7A}, GOLD = {0xFFFFF08A, 0xFFF2C233, 0xFFB5761A},
            DIAMOND = {0xFFB4FFF0, 0xFF3FE0D0, 0xFF1A9A92};

    public static void main(String[] args) throws Exception {
        // Keep in sync with the layouts in BlueprintRenderer
        board("3x3", null, 22, 3, 45, 60, 55);
        board("5x5", IRON, 22, 5, 45, 60, 33);
        board("7x7", GOLD, 21, 7, 40, 58, 25);
        board("9x9", DIAMOND, 18, 9, 38, 53, 20);
        icon("_3x3", null, false);
        icon("", IRON, true);
        icon("_7x7", GOLD, true);
        icon("_9x9", DIAMOND, true);
        pin();
    }

    /** Chunky 32x32 pixel art at 8x size; the front adds a title block and a fine grid on top. */
    static void board(String size, int[] corners, int titleTop, int cells, int left, int top, int cell) throws Exception {
        BufferedImage img = paper(corners);
        save(img, "item/blueprint_board_back_" + size + ".png");
        titleBlock(img, 24, titleTop, 208, 28);
        grid(img, cells, left, top, cell);
        save(img, "item/blueprint_board_" + size + ".png");
    }

    static BufferedImage paper(int[] corners) {
        int cells = 32, px = 8, size = cells * px;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++)
                img.setRGB(x, y, frame(x / px, y / px, cells, corners));
        return img;
    }

/** A square for the result's icon, then room for its name. */
static void titleBlock(BufferedImage img, int x, int y, int w, int h) {
    fill(img, x, y, w, h, LINE);
    fill(img, x + 2, y + 2, h - 2, h - 4, TITLE_FILL);
    fill(img, x + h + 2, y + 2, w - h - 4, h - 4, TITLE_FILL);
}

/** Quiet inner lines, a clearer border and bright corners. */
static void grid(BufferedImage img, int cells, int left, int top, int cell) {
    int size = cells * cell, corner = 14;
    fill(img, left - 4, top - 4, corner, corner, LINE);
    fill(img, left + size + 4 - corner, top - 4, corner, corner, LINE);
    fill(img, left - 4, top + size + 4 - corner, corner, corner, LINE);
    fill(img, left + size + 4 - corner, top + size + 4 - corner, corner, corner, LINE);
    // The border, between the corners
    int start = corner - 4, length = size - 2 * start;
    fill(img, left + start, top - 2, length, 2, GRID_BORDER);
    fill(img, left + start, top + size, length, 2, GRID_BORDER);
    fill(img, left - 2, top + start, 2, length, GRID_BORDER);
    fill(img, left + size, top + start, 2, length, GRID_BORDER);
    fill(img, left, top, size, size, GRID_FILL);
    int line = cells > 7 ? 1 : 2;
    for (int i = 1; i < cells; i++) {
        fill(img, left + i * cell - line / 2, top, line, size, GRID_LINE);
        fill(img, left, top + i * cell - line / 2, size, line, GRID_LINE);
    }
}

static int frame(int x, int y, int n, int[] corners) {
        int last = n - 1;
        int edgeX = Math.min(x, last - x), edgeY = Math.min(y, last - y);
        if (corners != null && (edgeX == 0 && edgeY < 4 || edgeY == 0 && edgeX < 4 || edgeX == 1 && edgeY == 1)) {
            boolean light = x == 0 || y == 0, dark = x == last || y == last;
            return corners[light == dark ? 1 : dark ? 2 : 0];
        }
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

    /** The smallest has a 3x3 grid, the others a finer one. */
    static void icon(String suffix, int[] corners, boolean fine) throws Exception {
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
        BufferedImage img = draw(rows);
        if (fine)
            for (int y = 3; y < 13; y++)
                for (int x = 3; x < 13; x++) img.setRGB(x, y, x % 2 == 1 || y % 2 == 1 ? PAPER_A : ICON_CELL);
        if (corners != null)
            for (int y = 1; y < 15; y++)
                for (int x = 1; x < 15; x++) {
                    int edgeX = Math.min(x - 1, 14 - x), edgeY = Math.min(y - 1, 14 - y);
                    if (Math.min(edgeX, edgeY) == 0 && edgeX + edgeY < 4 || edgeX == 1 && edgeY == 1)
                        img.setRGB(x, y, corners[x > 7 && y > 7 ? 2 : x > 7 || y > 7 ? 1 : 0]);
                }
        save(img, "item/mechanical_crafter_blueprint" + suffix + ".png");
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
        save(draw(rows), "gui/pin.png");
    }

    static BufferedImage draw(String[] rows) {
        BufferedImage img = new BufferedImage(rows[0].length(), rows.length, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++)
            for (int x = 0; x < rows[y].length(); x++)
                img.setRGB(x, y, switch (rows[y].charAt(x)) {
                    case 'L' -> RIM_LIGHT;
                    case 'D' -> RIM_DARK;
                    case 'c' -> RIM_CORNER;
                    case 'w' -> LINE;
                    case 'a' -> PAPER_A;
                    case 'g' -> ICON_CELL;
                    case 'o' -> 0xFF5A1414;
                    case 'r' -> 0xFFD8453B;
                    case 'h' -> 0xFFFFB0A0;
                    case 's' -> 0xFF3A3A3A;
                    default -> 0;
                });
        return img;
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
