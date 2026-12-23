import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import javax.imageio.ImageIO;

/** Draws the mod's textures. Usage: java MakeTextures.java (assets/odmgear/textures dir) */
public class MakeTextures {
    static final Map<Character, Integer> PALETTE = Map.of(
            '.', 0, 'k', 0xFF23262B, 'd', 0xFF4A5058, 'm', 0xFF7E8791, 'l', 0xFFB9C2CB,
            'w', 0xFFE9EEF2, 'b', 0xFF5B3A21, 'n', 0xFF8A5C36, 'c', 0xFF6FD3F2, 'r', 0xFFB23A32);

    static final String[] GEAR = {
            "................",
            "..bbbbbbbbbbbb..",
            ".bnnnnnllnnnnnb.",
            "..bbbbbllbbbbb..",
            ".kk..kddddk..kk.",
            "klmkkdmllmdkkmlk",
            "klmk.kdmmdk.kmlk",
            "klmk..kkkk..kmlk",
            "kddk........kddk",
            "kmdk........kdmk",
            "kmdk........kdmk",
            "kmdk........kdmk",
            "kmdk........kdmk",
            "kmdk........kdmk",
            "kddk........kddk",
            ".kk..........kk."};

    static final String[] CANISTER = {
            "................",
            "......kkkk......",
            ".....krrrrk.....",
            "......kmmk......",
            ".....kkkkkk.....",
            "....kmllwlmk....",
            "....kdmlwlmk....",
            "....kcccccck....",
            "....kcccccck....",
            "....kdmlwlmk....",
            "....kdmlwlmk....",
            "....kdmlwlmk....",
            "....kdmlwlmk....",
            "....kddmmmdk....",
            ".....kkkkkk.....",
            "................"};

    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]);
        sprite(GEAR, new File(dir, "item/odm_gear.png"));
        sprite(CANISTER, new File(dir, "item/gas_canister.png"));

        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        box(img, 0, 0, 8, 2, 4, 0xFF6B4527);    // belt
        box(img, 0, 8, 5, 4, 2, 0xFF6C747D);    // winch
        box(img, 40, 0, 2, 2, 2, 0xFF3A3F46);   // hook launchers
        box(img, 24, 8, 4, 1, 4, 0xFF5B3A21);   // thigh strap
        box(img, 0, 16, 3, 4, 9, 0xFF8A939D);   // blade case
        box(img, 0, 32, 2, 2, 10, 0xFFC4CCD4);  // gas cylinder
        for (int x = 0; x < 24; x++) {          // bands round the blade case, lengthwise on its sides
            if (x < 9 || (x >= 12 && x < 21)) {
                img.setRGB(x, 26, 0xFF3A3F46);
            }
        }
        write(img, new File(dir, "models/armor/odm_gear.png"));
    }

    /** Fills a cuboid's unwrapped faces, with darker edges and light noise. */
    static void box(BufferedImage img, int u, int v, int w, int h, int d, int color) {
        face(img, u + d, v, w, d, color, 1.12);
        face(img, u + d + w, v, w, d, color, 0.6);
        face(img, u, v + d, d, h, color, 0.9);
        face(img, u + d, v + d, w, h, color, 1.0);
        face(img, u + d + w, v + d, d, h, color, 0.9);
        face(img, u + d + w + d, v + d, w, h, color, 0.95);
    }

    static void face(BufferedImage img, int x0, int y0, int w, int h, int color, double light) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean edge = (w > 3 && (x == 0 || x == w - 1)) || (h > 3 && (y == 0 || y == h - 1));
                double k = light * (edge ? 0.75 : 1) * (1 + (((x * 7 + y * 13) % 5) - 2) * 0.025);
                int r = clamp((color >> 16 & 255) * k), g = clamp((color >> 8 & 255) * k), b = clamp((color & 255) * k);
                img.setRGB(x0 + x, y0 + y, 0xFF000000 | r << 16 | g << 8 | b);
            }
        }
    }

    static int clamp(double c) {
        return (int) Math.max(0, Math.min(255, c));
    }

    static void sprite(String[] rows, File out) throws Exception {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                img.setRGB(x, y, PALETTE.get(rows[y].charAt(x)));
            }
        }
        write(img, out);
    }

    static void write(BufferedImage img, File out) throws Exception {
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
    }
}
