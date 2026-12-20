import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;

/**
 * 게임에서 쓰는 마도서 그림의 원본. 고치고 나서 프로젝트 루트에서 실행하면 그림을 다시 만든다.
 * <pre>java resources/MagicArt.java</pre>
 */
public class MagicArt {

    static final File TEXTURES = new File("src/main/resources/assets/pangch-magic-mod/textures");

    static final Color INK = new Color(0x2B1B3A);
    static final int LEATHER = 0x3D2163;
    static final int PAPER = 0xE9D8AE;
    static final Color GOLD = new Color(0xD9A441), GOLD_LIGHT = new Color(0xFBE08C), GOLD_DARK = new Color(0x7E5216);

    public static void main(String[] args) throws IOException {
        save(circle(), "effect/circle.png");
        save(particles(), "effect/spell.png");
        save(spellBook(), "gui/spell_book.png");
        save(desk(), "gui/desk.png");
        save(bookItem(), "item/spell_book.png");
        save(bookModel(), "item/spell_book_model.png");
        save(table(), "block/spell_table.png");
        save(tableBook(), "entity/spell_table_book.png");
        save(scroll(), "item/scroll.png");
        save(scrollSeal(), "item/scroll_seal.png");
        save(icon(g -> star(g, 64, Color.WHITE, 13), 0xFFE04A), "mob_effect/stunned.png");
        save(icon(g -> glyph(g, 12), 0xBFE4FF), "mob_effect/frozen.png");
        save(icon(g -> glyph(g, 15), 0x6FD45C), "mob_effect/rooted.png");
        save(icon(g -> glyph(g, 9), 0xB06CFF), "mob_effect/silenced.png");
        save(icon(MagicArt::rabbit, 0xE8D6B8), "mob_effect/morphed.png");
        save(icon(g -> glyph(g, 17), 0xB06CFF), "mob_effect/banished.png");
        save(icon(g -> glyph(g, 11), 0xFF8A2A), "mob_effect/blazing.png");
        save(icon(g -> glyph(g, 13), 0xFFE04A), "mob_effect/charged.png");
    }

    // ---- 마법진: 흰 선으로 그리고 게임에서 색을 입힌다. 칸의 위치는 Cell.java와 같다. ----

    static BufferedImage circle() {
        BufferedImage image = new BufferedImage(1024, 1280, BufferedImage.TYPE_INT_ARGB);
        ring(cell(image, 0, 0, 512));
        gear(cell(image, 512, 0, 512));
        star(cell(image, 0, 512, 256), 128, Color.WHITE, 5);
        Graphics2D medallion = cell(image, 256, 512, 128);
        ellipse(medallion, 64, 64, 59, 4.5f);
        ellipse(medallion, 64, 64, 52, 1.6f);
        Graphics2D disc = cell(image, 384, 512, 128);
        disc.fill(new Ellipse2D.Double(3, 3, 122, 122));
        for (int y = 0; y < 256; y++) {
            for (int x = 0; x < 256; x++) {
                double r = Math.hypot(x - 127.5, y - 127.5) / 128;
                // 고리에서 번지는 빛. 고리의 반지름은 전체의 0.72이다.
                double light = Math.exp(-Math.pow((r - 0.72) / 0.09, 2)) * 0.8 + (r < 0.72 ? 0.3 : 0.3 * Math.exp(-Math.pow((r - 0.72) / 0.12, 2)));
                image.setRGB(512 + x, 512 + y, white(light * clamp((1 - r) * 12)));
                // 퍼지는 고리
                image.setRGB(768 + x, 512 + y, white(r > 0.94 ? clamp((0.97 - r) * 33) : Math.pow(clamp((r - 0.6) / 0.34), 3)));
            }
        }
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                image.setRGB(256 + x, 640 + y, white(Math.pow((y + 0.5) / 64, 2.2)));
                image.setRGB(320 + x, 640 + y, white(Math.pow(clamp(1 - Math.hypot(x - 31.5, y - 31.5) / 32), 1.8)));
            }
        }
        // Rune의 순서와 같다.
        for (int i = 0; i < 24; i++) glyph(cell(image, i % 8 * 128, 768 + i / 8 * 128, 128), i);
        return bleed(image, 0xFFFFFF);
    }

    static void ring(Graphics2D g) {
        ellipse(g, 256, 256, 249, 6);
        ellipse(g, 256, 256, 239, 2.2f);
        ellipse(g, 256, 256, 198, 2.2f);
        ellipse(g, 256, 256, 191, 4);
        Random random = new Random(7);
        int letters = 44;
        for (int i = 0; i < letters; i++) {
            Graphics2D letter = (Graphics2D) g.create();
            letter.rotate(2 * Math.PI * i / letters, 256, 256);
            letter.translate(256, 256 - 218.5);
            letter(letter, random.nextInt(LETTERS.length));
        }
        for (int i = 0; i < 72; i++) {
            double angle = 2 * Math.PI * i / 72;
            double inner = i % 6 == 0 ? 178 : 184;
            g.setStroke(new BasicStroke(i % 6 == 0 ? 4 : 2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(256 + Math.sin(angle) * inner, 256 - Math.cos(angle) * inner, 256 + Math.sin(angle) * 190, 256 - Math.cos(angle) * 190));
        }
    }

    /** 2×4 격자 위의 획. 좌표 네 개가 선 하나이다. */
    static final int[][] LETTERS = {
            {0, 0, 0, 4, 0, 0, 2, 1, 0, 2, 2, 3}, {0, 0, 0, 4, 0, 1, 2, 0, 0, 2, 2, 1}, {1, 0, 1, 4, 0, 1, 1, 0, 1, 0, 2, 1},
            {0, 0, 0, 4, 0, 0, 2, 1, 2, 1, 0, 2, 0, 2, 2, 4}, {2, 0, 0, 2, 0, 2, 2, 4}, {0, 0, 2, 4, 2, 0, 0, 4}, {0, 0, 0, 4, 2, 0, 2, 4, 0, 1, 2, 3},
            {1, 0, 1, 4, 0, 1, 2, 3}, {0, 0, 0, 4, 0, 1, 2, 2, 2, 2, 0, 3}, {1, 0, 1, 4, 1, 2, 0, 0, 1, 2, 2, 0}, {0, 0, 0, 4, 2, 0, 2, 4, 0, 0, 2, 2, 2, 0, 0, 2},
            {1, 0, 2, 1, 2, 1, 1, 2, 1, 2, 0, 1, 0, 1, 1, 0, 1, 2, 0, 4, 1, 2, 2, 4}, {0, 0, 0, 4, 0, 0, 2, 1}, {0, 4, 0, 1, 0, 1, 2, 0, 2, 0, 2, 4}};

    static void letter(Graphics2D g, int index) {
        int[] strokes = LETTERS[index];
        for (int i = 0; i < strokes.length; i += 4) {
            nib(g, new Line2D.Double(strokes[i] * 7 - 7, strokes[i + 1] * 6.5 - 13, strokes[i + 2] * 7 - 7, strokes[i + 3] * 6.5 - 13), 2.4f, 1.6);
        }
    }

    static void gear(Graphics2D g) {
        ellipse(g, 256, 256, 226, 3);
        for (int i = 0; i < 8; i++) {
            Graphics2D arrow = (Graphics2D) g.create();
            arrow.rotate(2 * Math.PI * i / 8, 256, 256);
            Path2D head = path(246, 14, 272, 30, 246, 46, 254, 30);
            head.closePath();
            arrow.fill(head);
            arrow.rotate(Math.PI / 8, 256, 256);
            arrow.fill(path(256, 22, 264, 30, 256, 38, 248, 30));
        }
    }

    /** 공통 문양인 원 안의 육각별. 꼭짓점의 반지름은 전체의 0.8이다. */
    static void star(Graphics2D g, double half, Color color, float width) {
        g.setColor(color);
        ellipse(g, half, half, half * 0.95, width);
        ellipse(g, half, half, half * 0.87, width * 0.4f);
        ellipse(g, half, half, half * 0.22, width * 0.7f);
        g.fill(new Ellipse2D.Double(half * 0.93, half * 0.93, half * 0.14, half * 0.14));
        g.setStroke(new BasicStroke(width * 0.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int triangle = 0; triangle < 2; triangle++) {
            Path2D path = new Path2D.Double();
            for (int i = 0; i < 3; i++) {
                double angle = Math.PI * triangle + 2 * Math.PI * i / 3;
                double x = half + Math.sin(angle) * half * 0.8;
                double y = half - Math.cos(angle) * half * 0.8;
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            path.closePath();
            g.draw(path);
        }
    }

    static void glyph(Graphics2D g, int rune) {
        switch (rune) {
            case 0 -> { // 자신
                g.fill(new Ellipse2D.Double(50, 18, 28, 28));
                nib(g, path(28, 44, 48, 60, 80, 60, 100, 44), 7, 3);
                nib(g, path(64, 60, 64, 80, 46, 108), 8, 3);
                nib(g, path(64, 80, 82, 108), 8, 3);
            }
            case 1 -> { // 바라보는 대상
                Path2D eye = new Path2D.Double();
                eye.moveTo(14, 64);
                eye.quadTo(64, 14, 114, 64);
                eye.quadTo(64, 114, 14, 64);
                nib(g, eye, 5, 3);
                ellipse(g, 64, 64, 18, 6);
                g.fill(new Ellipse2D.Double(56, 56, 16, 16));
            }
            case 2 -> { // 발사
                g.fill(new Ellipse2D.Double(70, 42, 44, 44));
                nib(g, path(14, 64, 60, 64), 6, 2.5);
                nib(g, path(28, 42, 64, 42), 5, 2.5);
                nib(g, path(28, 86, 64, 86), 5, 2.5);
            }
            case 3 -> { // 피해
                Path2D blade = path(108, 18, 104, 40, 56, 88, 40, 72, 88, 24);
                blade.closePath();
                g.fill(blade);
                nib(g, path(30, 62, 66, 98), 6, 2);
                nib(g, path(44, 84, 22, 106), 8, 2);
            }
            case 4 -> { // 밀기
                nib(g, path(24, 26, 24, 102), 7, 3);
                nib(g, path(42, 64, 104, 64), 7, 3);
                nib(g, path(80, 38, 106, 64, 80, 90), 7, 3);
            }
            case 5 -> { // 당기기
                nib(g, path(24, 26, 24, 102), 7, 3);
                nib(g, path(46, 64, 108, 64), 7, 3);
                nib(g, path(70, 38, 44, 64, 70, 90), 7, 3);
            }
            case 6 -> { // 지연
                nib(g, path(34, 20, 94, 20), 7, 2);
                nib(g, path(34, 108, 94, 108), 7, 2);
                nib(g, path(42, 24, 42, 40, 64, 64, 42, 88, 42, 104), 5, 2);
                nib(g, path(86, 24, 86, 40, 64, 64, 86, 88, 86, 104), 5, 2);
                Path2D sand = path(64, 84, 80, 102, 48, 102);
                sand.closePath();
                g.fill(sand);
            }
            case 7 -> { // 맞으면
                nib(g, path(18, 64, 48, 64, 82, 30), 7, 3);
                nib(g, path(48, 64, 82, 98), 7, 3);
                g.fill(new Ellipse2D.Double(78, 14, 28, 28));
                ellipse(g, 92, 100, 12, 5);
            }
            case 8 -> { // 반복
                nib(g, new Arc2D.Double(26, 26, 76, 76, 60, 290, Arc2D.OPEN), 7, 3);
                Path2D head = path(74, 12, 108, 30, 78, 52);
                head.closePath();
                g.fill(head);
            }
            case 9 -> { // 제한
                nib(g, new Ellipse2D.Double(22, 22, 84, 84), 6, 3);
                nib(g, path(44, 64, 84, 64), 9, 2);
            }
            case 10 -> { // 범위
                g.fill(new Ellipse2D.Double(52, 52, 24, 24));
                nib(g, new Ellipse2D.Double(32, 32, 64, 64), 5, 3);
                for (int i = 0; i < 8; i++) {
                    double angle = Math.PI * i / 4;
                    nib(g, path(64 + Math.cos(angle) * 42, 64 + Math.sin(angle) * 42, 64 + Math.cos(angle) * 54, 64 + Math.sin(angle) * 54), 6, 2);
                }
            }
            case 11 -> { // 화염
                Path2D flame = new Path2D.Double();
                flame.moveTo(66, 12);
                flame.curveTo(72, 38, 102, 52, 98, 82);
                flame.curveTo(95, 104, 80, 114, 64, 114);
                flame.curveTo(44, 114, 30, 100, 30, 80);
                flame.curveTo(30, 62, 44, 54, 46, 36);
                flame.curveTo(58, 44, 66, 30, 66, 12);
                nib(g, flame, 6, 3);
                Path2D core = new Path2D.Double();
                core.moveTo(64, 62);
                core.curveTo(80, 76, 84, 102, 64, 104);
                core.curveTo(44, 102, 50, 82, 64, 62);
                g.fill(core);
            }
            case 12 -> { // 냉기
                for (int i = 0; i < 6; i++) {
                    Graphics2D arm = (Graphics2D) g.create();
                    arm.rotate(Math.PI * i / 3, 64, 64);
                    nib(arm, path(64, 64, 64, 14), 6, 2);
                    nib(arm, path(50, 24, 64, 38, 78, 24), 5, 2);
                }
            }
            case 13 -> { // 전격
                Path2D bolt = path(78, 10, 34, 70, 60, 70, 46, 118, 96, 52, 68, 52);
                bolt.closePath();
                g.fill(bolt);
            }
            case 14 -> { // 바람
                for (int i = 0; i < 3; i++) {
                    double y = 40 + i * 24, end = new double[]{78, 92, 66}[i];
                    Path2D gust = path(16, y, end, y);
                    gust.curveTo(end + 24, y, end + 22, y - 24, end + 4, y - 22);
                    nib(g, gust, 6, 3);
                }
            }
            case 15 -> { // 자연
                Path2D leaf = new Path2D.Double();
                leaf.moveTo(104, 20);
                leaf.curveTo(108, 78, 78, 104, 38, 90);
                leaf.curveTo(24, 50, 50, 22, 104, 20);
                nib(g, leaf, 6, 3);
                nib(g, path(84, 42, 20, 108), 6, 3);
                nib(g, path(62, 64, 60, 42), 4, 2);
                nib(g, path(50, 76, 76, 78), 4, 2);
            }
            case 16 -> { // 분열
                nib(g, path(14, 64, 46, 64), 8, 3);
                nib(g, path(46, 64, 96, 24), 6, 3);
                nib(g, path(46, 64, 100, 64), 6, 3);
                nib(g, path(46, 64, 96, 104), 6, 3);
                for (int y : new int[]{24, 64, 104}) g.fill(new Ellipse2D.Double((y == 64 ? 104 : 98) - 10, y - 10, 20, 20));
            }
            case 17 -> { // 순간이동
                ellipse(g, 30, 88, 16, 5);
                g.fill(new Ellipse2D.Double(78, 18, 40, 40));
                for (int i = 0; i < 3; i++) g.fill(new Ellipse2D.Double(48 + i * 12 - i, 70 - i * 9, 7 + i, 7 + i));
                nib(g, path(62, 112, 112, 112), 5, 2);
            }
            case 18 -> { // 보호막
                Path2D shield = new Path2D.Double();
                shield.moveTo(64, 14);
                shield.quadTo(84, 28, 106, 28);
                shield.quadTo(108, 88, 64, 116);
                shield.quadTo(20, 88, 22, 28);
                shield.quadTo(44, 28, 64, 14);
                nib(g, shield, 7, 3);
                nib(g, path(64, 36, 64, 92), 5, 2);
                nib(g, path(42, 56, 86, 56), 5, 2);
            }
            case 19 -> { // 반사
                nib(g, path(100, 16, 100, 112), 9, 3);
                nib(g, path(22, 26, 84, 64, 34, 96), 6, 3);
                Path2D head = path(18, 106, 46, 104, 32, 80);
                head.closePath();
                g.fill(head);
            }
            case 20 -> { // 창
                nib(g, path(18, 110, 84, 44), 6, 3);
                Path2D tip = path(114, 14, 100, 56, 86, 42, 72, 28);
                tip.closePath();
                g.fill(tip);
                nib(g, path(30, 82, 46, 98), 5, 2);
            }
            case 21 -> { // 칼날
                Path2D edge = new Path2D.Double();
                edge.moveTo(14, 84);
                edge.quadTo(64, -8, 114, 84);
                edge.quadTo(64, 34, 14, 84);
                g.fill(edge);
                nib(g, path(34, 104, 94, 104), 5, 2);
            }
            case 22 -> { // 구
                nib(g, new Ellipse2D.Double(20, 20, 88, 88), 6, 3);
                nib(g, new Arc2D.Double(20, 46, 88, 36, 180, 180, Arc2D.OPEN), 4, 2);
                g.fill(new Ellipse2D.Double(42, 32, 18, 14));
            }
            case 23 -> { // 쥐기
                nib(g, path(64, 12, 64, 116), 7, 3);
                for (int i = 0; i < 3; i++) nib(g, path(38, 48 + i * 16, 90, 42 + i * 16), 8, 2);
                nib(g, path(38, 48, 30, 64, 38, 80), 5, 2);
            }
        }
    }

    /** 펜촉을 비스듬히 대고 그은 선. 방향에 따라 굵기가 달라진다. */
    static void nib(Graphics2D g, Shape shape, float width, double slant) {
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Area area = new Area();
        for (double d = -slant; d <= slant; d += 0.5) {
            area.add(new Area(AffineTransform.getTranslateInstance(d, -d).createTransformedShape(g.getStroke().createStrokedShape(shape))));
        }
        g.fill(area);
    }

    // ---- 화면: 한 픽셀을 3×3으로 그린다. 조각의 위치는 Piece.java와 같다. ----

    static final int SCALE = 3;

    static BufferedImage spellBook() {
        BufferedImage image = new BufferedImage(1024, 1280, BufferedImage.TYPE_INT_ARGB);
        Noise noise = new Noise(11);

        Graphics2D book = cell(image, 0, 0, 876);
        leather(image, book, noise, 0, 0, 292, 196);
        for (int i = 3; i >= 0; i--) {
            // 겹친 속지의 가장자리
            book.setColor(new Color(i % 2 == 0 ? 0xB99F6C : 0xDCC796));
            book.fill(new RoundRectangle2D.Double((6 - i * 0.7) * SCALE, (6 + i * 0.3) * SCALE, (280 + i * 1.4) * SCALE, (184 + i * 0.5) * SCALE, 8, 8));
        }
        paper(image, noise, 6, 6, 140, 184, false);
        paper(image, noise, 146, 6, 140, 184, true);

        Graphics2D cover = cell(image, 0, 600, 600);
        leather(image, cover, noise, 0, 200, 146, 196);
        cover.setColor(GOLD);
        cover.setStroke(new BasicStroke(2.5f));
        cover.draw(new RoundRectangle2D.Double(12 * SCALE, 12 * SCALE, 122 * SCALE, 172 * SCALE, 18, 18));
        Graphics2D emblem = (Graphics2D) cover.create();
        emblem.translate(73 * SCALE - 130, 98 * SCALE - 130);
        emblem.translate(2, 3);
        star(emblem, 130, GOLD_DARK, 9);
        emblem.translate(-2, -3);
        star(emblem, 130, GOLD, 8);

        for (int i = 0; i < 3; i++) button(image, noise, 150, 200 + i * 20, i);
        for (int i = 0; i < 4; i++) bookmark(image, noise, 264, 200 + i * 20, i >= 2, i % 2 == 1);
        for (int i = 0; i < 6; i++) seal(image, noise, 150 + i % 3 * 28, 262 + i / 3 * 28, i >= 3, i % 3);

        // 룬을 놓는 칸
        Graphics2D slot = cell(image, 240 * SCALE, 262 * SCALE, 60);
        slot.setColor(new Color(0x3A, 0x22, 0x10, 26));
        slot.fill(new Rectangle(2, 2, 47, 47));
        slot.setColor(new Color(0x4A, 0x2E, 0x1A, 150));
        slot.setStroke(new BasicStroke(1.6f));
        slot.draw(new Rectangle2D.Double(1.5, 1.5, 48, 48));
        // 구절을 쓰는 밑줄
        for (int x = 0; x < 120 * SCALE; x++) {
            double fade = clamp(Math.min(x, 120 * SCALE - x) / 12.0);
            for (int y = 0; y < 3; y++) image.setRGB(150 * SCALE + x, 322 * SCALE + y, ((int) (fade * (y == 1 ? 190 : 80)) << 24) | 0x4A2E1A);
        }
        return bleed(image, 0x2A1545);
    }

    /** 노드와 코드 화면의 책상, 종이, 조각. 위치는 Desk.java와 같다. 책상만 한 픽셀이 2×2이다. */
    static BufferedImage desk() {
        BufferedImage image = new BufferedImage(1024, 1024, BufferedImage.TYPE_INT_ARGB);
        Noise noise = new Noise(29);
        for (int y = 0; y < 540; y++) {
            int plank = y / 108;
            double seam = Math.min(y % 108, 107 - y % 108);
            for (int x = 0; x < 960; x++) {
                double grain = noise.at(x / 120.0 + plank * 31, y / 4.0) * 0.28 + noise.at(x / 30.0 + plank * 17, y / 1.6) * 0.14 + noise.at(x / 200.0, plank * 9.7) * 0.3;
                double edge = Math.min(Math.min(x, 959 - x), Math.min(y, 539 - y)) / 130.0;
                image.setRGB(x, y, 0xFF000000 | shade(0x4B3226, (0.62 + 0.38 * clamp(edge) + grain) * (0.45 + 0.55 * clamp(seam / 3))));
            }
        }
        sheet(image, noise, 0, 180, 300, 145, 0);
        for (int i = 0; i < 2; i++) {
            plaque(image, noise, cell(image, i * 80 * SCALE, 326 * SCALE, 240), i * 80, 326, new RoundRectangle2D.Double(1, 1, 78 * SCALE - 2, 15 * SCALE - 2, 8, 8),
                    78, 15, i == 0 ? 0xDCC796 : 0xF6E7BE, i == 0 ? new Color(0x7A5A34) : GOLD);
        }
        return bleed(image, 0x4B3226);
    }

    static void leather(BufferedImage image, Graphics2D g, Noise noise, int px, int py, int width, int height) {
        int w = width * SCALE, h = height * SCALE;
        Shape shape = new RoundRectangle2D.Double(0, 0, w, h, 20, 20);
        g.setColor(Color.BLACK);
        g.fill(shape);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int alpha = image.getRGB(px * SCALE + x, py * SCALE + y) >>> 24;
                double edge = clamp(Math.min(Math.min(x, w - x), Math.min(y, h - y)) / 14.0);
                double grain = noise.at(x / 5.0, y / 5.0) * 0.22 + noise.at(x / 40.0, y / 40.0) * 0.25;
                image.setRGB(px * SCALE + x, py * SCALE + y, alpha << 24 | shade(LEATHER, 0.55 + 0.3 * edge + grain));
            }
        }
        g.setStroke(new BasicStroke(4));
        g.setPaint(new GradientPaint(0, 0, GOLD_LIGHT, w, h, GOLD_DARK));
        g.draw(new RoundRectangle2D.Double(5, 5, w - 10, h - 10, 16, 16));
        for (int corner = 0; corner < 4; corner++) {
            Graphics2D c = (Graphics2D) g.create();
            c.translate(corner % 2 == 0 ? 0 : w, corner < 2 ? 0 : h);
            c.scale(corner % 2 == 0 ? 1 : -1, corner < 2 ? 1 : -1);
            Path2D plate = new Path2D.Double();
            plate.moveTo(2, 12);
            plate.quadTo(2, 2, 12, 2);
            plate.lineTo(64, 2);
            plate.quadTo(50, 22, 34, 34);
            plate.quadTo(22, 50, 2, 64);
            plate.closePath();
            c.setPaint(new GradientPaint(0, 0, GOLD_LIGHT, 50, 50, GOLD));
            c.fill(plate);
            c.setColor(GOLD_DARK);
            c.setStroke(new BasicStroke(1.8f));
            c.draw(plate);
            c.fill(new Ellipse2D.Double(12, 12, 8, 8));
        }
    }

    /** 묶인 쪽은 어둡게, 바깥쪽은 햇볕에 바랜 갈색으로 물들인다. bound는 묶인 쪽이 왼쪽이면 -1, 오른쪽이면 1, 낱장이면 0이다. */
    static void sheet(BufferedImage image, Noise noise, int px, int py, int width, int height, int bound) {
        int w = width * SCALE, h = height * SCALE;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int gx = px * SCALE + x, gy = py * SCALE + y;
                double spine = bound == 0 ? 1 : (bound < 0 ? x : w - 1 - x) / (double) w;
                double side = bound == 0 ? Math.min(x, w - 1 - x) : bound < 0 ? w - 1 - x : x;
                double outer = Math.min(Math.min(y, h - 1 - y), side);
                double ragged = outer + noise.at(gx / 9.0, gy / 9.0) * 5;
                if (ragged < 1.5 && outer < 3) continue;
                double light = 1.0 - 0.42 * Math.exp(-spine * 16) - 0.05 * Math.exp(-Math.pow((spine - 0.2) / 0.1, 2))
                        + noise.at(gx / 70.0, gy / 70.0) * 0.09 + noise.at(gx / 14.0, gy / 14.0) * 0.045 + noise.at(gx / 2.0, gy / 5.0) * 0.03;
                double burn = Math.exp(-ragged / 20.0) * 0.62 + clamp(noise.at(gx / 60.0 + 40, gy / 60.0) * 2 - 0.35) * 0.3;
                int rgb = mix(shade(PAPER, light), 0x8A5A2B, burn);
                image.setRGB(gx, gy, 0xFF000000 | rgb);
            }
        }
    }

    static void paper(BufferedImage image, Noise noise, int px, int py, int width, int height, boolean right) {
        sheet(image, noise, px, py, width, height, right ? -1 : 1);
        // 테두리 줄과 모서리 장식
        Graphics2D g = cell(image, px * SCALE, py * SCALE, 600);
        double left = (right ? 7 : 5) * SCALE, top = 5 * SCALE, lineWidth = (width - 12) * SCALE, lineHeight = (height - 10) * SCALE;
        g.setColor(new Color(0x5A, 0x38, 0x1E, 110));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new Rectangle2D.Double(left, top, lineWidth, lineHeight));
        g.setColor(new Color(0x5A, 0x38, 0x1E, 170));
        for (int corner = 0; corner < 4; corner++) {
            double x = corner % 2 == 0 ? left : left + lineWidth, y = corner < 2 ? top : top + lineHeight;
            g.fill(path(x, y - 7, x + 7, y, x, y + 7, x - 7, y));
        }
    }

    /** state: 0 보통, 1 가리킴, 2 쓸 수 없음 */
    static void button(BufferedImage image, Noise noise, int px, int py, int state) {
        plaque(image, noise, cell(image, px * SCALE, py * SCALE, 330), px, py, new RoundRectangle2D.Double(1, 1, 110 * SCALE - 2, 18 * SCALE - 2, 12, 12),
                110, 18, state == 2 ? 0x4A4152 : state == 1 ? 0x6A3BA6 : 0x4A2878, state == 2 ? new Color(0x7D7468) : state == 1 ? GOLD_LIGHT : GOLD);
    }

    static void bookmark(BufferedImage image, Noise noise, int px, int py, boolean selected, boolean highlighted) {
        Path2D ribbon = path(0, 1, 22 * SCALE - 1, 1, 22 * SCALE - 8, 8 * SCALE, 22 * SCALE - 1, 16 * SCALE - 1, 0, 16 * SCALE - 1);
        ribbon.closePath();
        plaque(image, noise, cell(image, px * SCALE, py * SCALE, 66), px, py, ribbon, 22, 16,
                selected ? 0xB98227 : highlighted ? 0x7A48B8 : 0x4A2878, selected ? GOLD_LIGHT : highlighted ? GOLD_LIGHT : GOLD_DARK);
    }

    static void plaque(BufferedImage image, Noise noise, Graphics2D g, int px, int py, Shape shape, int width, int height, int base, Color border) {
        g.setColor(Color.BLACK);
        g.fill(shape);
        for (int y = 0; y < height * SCALE; y++) {
            for (int x = 0; x < width * SCALE; x++) {
                int gx = px * SCALE + x, gy = py * SCALE + y;
                int alpha = image.getRGB(gx, gy) >>> 24;
                if (alpha == 0) continue;
                double light = 1.12 - 0.35 * y / (height * SCALE) + noise.at(gx / 5.0, gy / 5.0) * 0.16;
                image.setRGB(gx, gy, alpha << 24 | shade(base, light));
            }
        }
        g.setColor(border);
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape);
    }

    /** 금박 테두리를 두른 봉인. state는 button과 같다. */
    static void seal(BufferedImage image, Noise noise, int px, int py, boolean selected, int state) {
        Graphics2D g = cell(image, px * SCALE, py * SCALE, 26 * SCALE);
        double c = 13 * SCALE;
        Path2D rim = new Path2D.Double();
        for (int i = 0; i <= 180; i++) {
            double angle = 2 * Math.PI * i / 180;
            double r = 36 + 2 * Math.cos(angle * 16);
            if (i == 0) rim.moveTo(c + Math.sin(angle) * r, c - Math.cos(angle) * r);
            else rim.lineTo(c + Math.sin(angle) * r, c - Math.cos(angle) * r);
        }
        rim.closePath();
        Color light = state == 2 ? new Color(0x8C8375) : selected ? new Color(0xFFF3B8) : GOLD_LIGHT;
        Color dark = state == 2 ? new Color(0x4C463E) : selected ? GOLD : GOLD_DARK;
        g.setPaint(new GradientPaint(10, 6, state == 1 ? Color.WHITE : light, 66, 72, dark));
        g.fill(rim);
        g.setColor(state == 2 ? new Color(0x2E2A26) : new Color(0x4A2E08));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(rim);
        int wax = state == 2 ? 0x37313F : selected ? 0x7A3FC4 : state == 1 ? 0x6A3BA6 : 0x45246F;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(c - 8, c - 10), 38, new float[]{0, 1}, new Color[]{new Color(shade(wax, 1.35)), new Color(shade(wax, 0.65))}));
        g.fill(new Ellipse2D.Double(c - 28, c - 28, 56, 56));
        g.setColor(state == 2 ? new Color(0x2E2A26) : GOLD_DARK);
        ellipse(g, c, c, 28, 2);
        Graphics2D emblem = (Graphics2D) g.create();
        emblem.translate(c - 26, c - 26);
        Color line = state == 2 ? new Color(0x6E675C) : GOLD;
        star(emblem, 26, new Color(line.getRed(), line.getGreen(), line.getBlue(), selected ? 150 : 90), 2);
    }

    // ---- 도트: 입자와 아이콘 ----

    /** 왼쪽 위 128×128은 손으로 찍은 그림이라 그대로 두고, 나머지 칸만 다시 그린다. 칸의 위치는 Cell.java와 같다. */
    static BufferedImage particles() throws IOException {
        BufferedImage old = ImageIO.read(new File(TEXTURES, "effect/spell.png"));
        BufferedImage image = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) image.setRGB(x, y, old.getRGB(x, y));
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                // 육각형이 이어지는 판. 2픽셀씩 묶어 입자와 그림체를 맞추고, 64픽셀마다 무늬가 이어진다.
                double hx = (x / 2 + 0.5) / 16, hy = (y / 2 + 0.5) / 32 * 2;
                image.setRGB(192 + x, y, white(0.1 + (hexEdge(hx, hy) < 0.1 ? 0.5 : 0)));
            }
        }
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean edge = x == 0 || y == 0 || x == 15 || y == 15;
                boolean streak = (x + y) % 11 < 2 && x > 1 && x < 14;
                image.setRGB(128 + x, 64 + y, white(edge ? 0.75 : streak ? 0.6 : 0.3));
            }
        }
        stamp(image, 144, 64, 1, ROOT);
        stamp(image, 160, 64, 1, CHAIN);
        stamp(image, 176, 64, 1, FOOT);
        stamp(image, 192, 64, 2, FLAME);
        stamp(image, 208, 64, 2, SHARD);
        stamp(image, 224, 64, 2, LEAF);
        stamp(image, 240, 64, 2, GUST);
        // 입체 도형의 껍질: 네모난 면, 세모난 면, 빛줄기의 옆면과 후광. 게임은 알파가 0.1보다 낮은 픽셀을 그리지 않는다.
        double[] sheen = {0.12, 0.22, 0.36, 0.5};
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int px = x / 2, py = y / 2, rim = Math.min(Math.min(px, py), Math.min(7 - px, 7 - py)), row = Math.min(py, 7 - py);
                image.setRGB(128 + x, 80 + y, white(rim == 0 ? 0.9 : rim == 1 ? 0.5 : px + py == 5 ? 0.6 : 0.3));
                double slope = (py + 0.5) / 8 - Math.abs((px + 0.5) / 4 - 1);
                image.setRGB(144 + x, 80 + y, white(py == 7 || slope < 0.25 ? 0.9 : slope < 0.45 ? 0.5 : 0.3));
                image.setRGB(160 + x, 80 + y, white(row == 0 ? 0.9 : row == 1 ? 0.5 : 0.3));
                image.setRGB(176 + x, 80 + y, white(sheen[row]));
            }
        }
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                double r = Math.hypot(x / 2 - 7.5, y / 2 - 7.5) / 8;
                image.setRGB(128 + x, 96 + y, white(r > 1 ? 0 : Math.ceil(12 * Math.pow(1 - r, 2)) / 20));
            }
        }
        return image;
    }

    /** 육각형 격자의 선까지 거리. 가로 1, 세로 2를 한 주기로 이어진다. */
    static double hexEdge(double x, double y) {
        double best = 9, second = 9;
        for (int j = -1; j <= 3; j++) {
            for (int i = -1; i <= 3; i++) {
                double d = Math.hypot(x - i - (Math.floorMod(j, 2) == 0 ? 0 : 0.5), (y - j) * 0.87);
                if (d < best) {
                    second = best;
                    best = d;
                } else if (d < second) {
                    second = d;
                }
            }
        }
        return second - best;
    }

    static final String[] ROOT = {
            "................",
            ".......#........",
            "......##....#...",
            "..#...#+...##...",
            "..##..#+...#+...",
            "...#+.##..##+...",
            "...##+.#+.#+....",
            "....#+.#+##+....",
            "....##+##+#.....",
            ".....#++#+#+....",
            "..##.##+#+##.##.",
            "...##+#++##+##..",
            "....##+#+#+##...",
            ".....#++#++#....",
            "....##+##+##+...",
            "...##++#++##++.."};
    static final String[] CHAIN = {
            "......####......",
            ".....##..##.....",
            ".....#+..#+.....",
            ".....##..##.....",
            "......####......",
            ".......##.......",
            "......####......",
            ".....##..##.....",
            ".....#+..#+.....",
            ".....##..##.....",
            "......####......",
            ".......##.......",
            "......####......",
            ".....##..##.....",
            ".....#+..#+.....",
            "......####......"};
    static final String[] FOOT = {
            "................",
            ".....####.......",
            "....######......",
            "....######......",
            "....######......",
            "....######......",
            "....######......",
            ".....#####......",
            ".....####.......",
            ".....####.......",
            "................",
            ".....####.......",
            "....######......",
            "....######......",
            ".....####.......",
            "................"};
    static final String[] FLAME = {
            "...#....",
            "...##...",
            "..###...",
            "..####..",
            ".##++##.",
            ".#+--+#.",
            ".##--##.",
            "..####.."};
    static final String[] SHARD = {
            "....#...",
            "...#+...",
            "...#+-..",
            "..##+-..",
            "..#++-..",
            "..#+-...",
            "...+-...",
            "...-...."};
    static final String[] LEAF = {
            "......##",
            "...###+#",
            "..##+##.",
            ".##+##+.",
            ".#+###..",
            ".+##+...",
            ".-+.....",
            "-......."};
    static final String[] GUST = {
            "........",
            "..###...",
            ".#...#..",
            ".....#.#",
            "#####..#",
            "......#.",
            "..####..",
            "........"};

    /** 게임에서 색을 입히는 흰 도트. +와 -는 그늘이다. */
    static void stamp(BufferedImage image, int x, int y, int scale, String[] rows) {
        for (int j = 0; j < rows.length * scale; j++) {
            for (int i = 0; i < rows[0].length() * scale; i++) {
                switch (rows[j / scale].charAt(i / scale)) {
                    case '#' -> set(image, x + i, y + j, 0xFFFFFF);
                    case '+' -> set(image, x + i, y + j, 0xC4C4C4);
                    case '-' -> set(image, x + i, y + j, 0x8C8C8C);
                }
            }
        }
    }

    /** 128×128로 그린 문양을 18×18 도트 아이콘으로 줄이고 짙은 테두리를 두른다. */
    static BufferedImage icon(java.util.function.Consumer<Graphics2D> painter, int color) {
        BufferedImage large = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        painter.accept(cell(large, 0, 0, 128));
        boolean[][] filled = new boolean[18][18];
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int alpha = 0;
                for (int j = 0; j < 8; j++) for (int i = 0; i < 8; i++) alpha += large.getRGB(x * 8 + i, y * 8 + j) >>> 24;
                filled[y + 1][x + 1] = alpha > 64 * 255 * 0.38;
            }
        }
        BufferedImage image = new BufferedImage(18, 18, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 18; y++) {
            for (int x = 0; x < 18; x++) {
                if (filled[y][x]) set(image, x, y, shade(color, 1.1 - 0.025 * y));
                else if (x > 0 && filled[y][x - 1] || x < 17 && filled[y][x + 1] || y > 0 && filled[y - 1][x] || y < 17 && filled[y + 1][x]) set(image, x, y, shade(color, 0.3));
            }
        }
        return image;
    }

    static void rabbit(Graphics2D g) {
        g.fill(new Ellipse2D.Double(28, 60, 72, 60));
        g.fill(new Ellipse2D.Double(32, 6, 24, 70));
        g.fill(new Ellipse2D.Double(72, 6, 24, 70));
    }

    // ---- 도트: 아이템과 블록 ----

    static BufferedImage scroll() {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        draw(image, 0, 1, new String[]{
                ".GdddddddddddddG",
                "gGPPPPPPPPPPPPGG",
                "GGppppppppppppGG",
                ".GdddddddddddddG",
                "..dPPPPPPPPPPd..",
                "..dPPPPPPPPPPd..",
                "..dPPPPPPPPPPd..",
                "..dPPPPPPPPPPd..",
                "..dPPPPPPPPPPd..",
                "..dPPPPPPPPPPd..",
                ".GdddddddddddddG",
                "gGPPPPPPPPPPPPGG",
                "GGppppppppppppGG",
                ".GdddddddddddddG"});
        return image;
    }

    /** 두루마리 가운데의 인장. 게임에서 계열색을 입힌다. */
    static BufferedImage scrollSeal() {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        stamp(image, 5, 5, 1, new String[]{
                "..##..",
                "######",
                ".#-+#.",
                ".#+-#.",
                "######",
                "..##.."});
        return image;
    }

    static final String[] STAR = {
            "...g...",
            "...g...",
            "ggggggg",
            ".ggGgg.",
            ".ggGgg.",
            "ggggggg",
            "...g...",
            "...g..."};

    /** 좁은 표지에 넣는 작은 육각별 */
    static final String[] SMALL_STAR = {
            "..g..",
            "..g..",
            "ggggg",
            ".gGg.",
            "ggggg",
            "..g..",
            "..g.."};

    static BufferedImage bookItem() {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        draw(image, 2, 1, new String[]{
                "DDDDDDDDDDD.",
                "DgGGGGGGGgDk",
                "DGLLLLLLLGDk",
                "DGLLLLLLLGDk",
                "DGLLLLLLLGDk",
                "DGLLLLLLLGDk",
                "DGLLLLLLLGDk",
                "DGLLLLLLLGDk",
                "DGLLLLLLLGDk",
                "DGLLLLLLLGDk",
                "DgGGGGGGGgDk",
                "DDDDDDDDDDDk",
                "DpPPPPPPPPPk",
                ".kkkkkkkkkkk"});
        draw(image, 5, 3, SMALL_STAR);
        return image;
    }

    /** 손에 든 입체 책. 칸의 위치는 models/item/spell_book_*.json의 uv와 같다. */
    static BufferedImage bookModel() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        coverFace(image, 0, 0, 11, 14);
        draw(image, 3, 3, SMALL_STAR);
        coverFace(image, 12, 0, 11, 14);
        // 책등
        fill(image, 24, 0, 4, 14, LEATHER);
        for (int y : new int[]{1, 4, 9, 12}) fill(image, 24, y, 4, 1, 0xD9A441);
        // 표지의 안쪽과 옆면
        fill(image, 30, 0, 11, 14, 0x2A1545);
        pageFace(image, 0, 16, 10, 12, 0x6B5236);
        pageFace(image, 12, 16, 10, 12, 0x3FB7E0);
        // 종이의 옆면
        for (int y = 0; y < 12; y++) for (int x = 0; x < 4; x++) set(image, 24 + x, 16 + y, x % 2 == 0 ? 0xDCC796 : 0xB99F6C);
        for (int y = 0; y < 4; y++) for (int x = 0; x < 10; x++) set(image, 30 + x, 16 + y, y % 2 == 0 ? 0xDCC796 : 0xB99F6C);
        return image;
    }

    static void coverFace(BufferedImage image, int x, int y, int w, int h) {
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                boolean edge = i == 0 || j == 0 || i == w - 1 || j == h - 1;
                boolean frame = i == 1 || j == 1 || i == w - 2 || j == h - 2;
                boolean corner = (i <= 2 || i >= w - 3) && (j <= 2 || j >= h - 3);
                set(image, x + i, y + j, edge ? corner ? 0xD9A441 : 0x2A1545 : frame ? corner ? 0xFBE08C : 0xD9A441 : grain(LEATHER, i, j));
            }
        }
    }

    static void pageFace(BufferedImage image, int x, int y, int w, int h, int ink) {
        Random random = new Random(3);
        for (int j = 0; j < h; j++) {
            int end = w - 1 - random.nextInt(4);
            for (int i = 0; i < w; i++) {
                boolean line = j % 2 == 1 && j < h - 1 && i >= 1 && i < end && random.nextInt(6) > 0;
                set(image, x + i, y + j, line ? ink : grain(PAPER, i + 5, j));
            }
        }
    }

    /** 두 칸짜리 책상. 칸의 위치는 models/block/spell_table_*.json의 uv와 같다. */
    static BufferedImage table() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        // 윗면 32×16: 보라 천, 금 테두리, 책 양옆의 육각별
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 32; x++) {
                int edge = Math.min(Math.min(x, 31 - x), Math.min(y, 15 - y));
                set(image, x, y, edge == 0 ? 0x2A1545 : edge == 1 ? (x + y) % 5 == 0 ? 0xFBE08C : 0xD9A441 : grain(0x4A2878, x, y));
            }
        }
        draw(image, 2, 4, STAR);
        draw(image, 23, 4, STAR);
        // 앞뒤로 늘어진 천 32×8과 옆으로 늘어진 천 16×8. 아래는 톱니 모양의 술이다.
        drape(image, 0, 16, 32);
        drape(image, 32, 16, 16);
        // 아이템으로 볼 때 얹는 펼친 책 14×10
        fill(image, 0, 32, 14, 10, 0xD9A441);
        pageFace(image, 1, 33, 6, 8, 0x6B5236);
        pageFace(image, 7, 33, 6, 8, 0x6B5236);
        fill(image, 7, 33, 1, 8, 0xB99F6C);
        return image;
    }

    static void drape(BufferedImage image, int x, int y, int w) {
        for (int i = 0; i < w; i++) {
            int tooth = Math.abs(i % 8 - 4 + (i % 8 < 4 ? 1 : 0));
            int bottom = 7 - tooth;
            for (int j = 0; j <= bottom; j++) {
                set(image, x + i, y + j, j == bottom ? 0xD9A441 : j == bottom - 1 && tooth == 0 ? 0xFBE08C : j == 0 ? 0xD9A441 : grain(j < 2 ? 0x3D2163 : 0x4A2878, i, j));
            }
        }
    }

    /** 제작대 위의 책. 칸의 위치는 바닐라 BookModel과 같다. */
    static BufferedImage tableBook() {
        BufferedImage image = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        for (int x : new int[]{0, 6, 16, 22}) {
            for (int j = 0; j < 10; j++) {
                for (int i = 0; i < 6; i++) {
                    boolean edge = i == 0 || i == 5 || j == 0 || j == 9;
                    set(image, x + i, j, edge ? 0xD9A441 : grain(LEATHER, i, j));
                }
            }
        }
        fill(image, 12, 0, 4, 10, LEATHER);
        for (int x : new int[]{0, 12}) {
            fill(image, x, 10, 12, 9, 0xC9B07C);
            pageFace(image, x + 1, 11, 5, 8, 0x6B5236);
            pageFace(image, x + 7, 11, 5, 8, 0x6B5236);
        }
        pageFace(image, 24, 10, 5, 8, 0x6B5236);
        pageFace(image, 29, 10, 5, 8, 0x6B5236);
        return image;
    }

    static void draw(BufferedImage image, int x, int y, String[] rows) {
        for (int j = 0; j < rows.length; j++) {
            for (int i = 0; i < rows[j].length(); i++) {
                switch (rows[j].charAt(i)) {
                    case 'D' -> set(image, x + i, y + j, 0x2A1545);
                    case 'L' -> set(image, x + i, y + j, grain(LEATHER, i, j));
                    case 'G' -> set(image, x + i, y + j, 0xD9A441);
                    case 'g' -> set(image, x + i, y + j, 0xFBE08C);
                    case 'P' -> set(image, x + i, y + j, 0xE9D8AE);
                    case 'p' -> set(image, x + i, y + j, 0xB99F6C);
                    case 'k' -> set(image, x + i, y + j, 0x1A0C2C);
                    case 'd' -> set(image, x + i, y + j, 0x7A6038);
                }
            }
        }
    }

    static int grain(int rgb, int x, int y) {
        return shade(rgb, 0.9 + 0.2 * ((x * 7 + y * 13 + x * y * 3) % 5) / 4.0);
    }

    static void fill(BufferedImage image, int x, int y, int w, int h, int rgb) {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) set(image, x + i, y + j, rgb);
    }

    static void set(BufferedImage image, int x, int y, int rgb) {
        image.setRGB(x, y, 0xFF000000 | rgb);
    }

    // ---- 도구 ----

    static Graphics2D cell(BufferedImage image, int x, int y, int size) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.clipRect(x, y, size, size);
        g.translate(x, y);
        g.setColor(Color.WHITE);
        return g;
    }

    static void ellipse(Graphics2D g, double x, double y, double radius, float width) {
        g.setStroke(new BasicStroke(width));
        g.draw(new Ellipse2D.Double(x - radius, y - radius, radius * 2, radius * 2));
    }

    static Path2D path(double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        return path;
    }

    static int white(double alpha) {
        return (int) Math.round(255 * clamp(alpha)) << 24 | 0xFFFFFF;
    }

    static double clamp(double value) {
        return Math.clamp(value, 0, 1);
    }

    static int shade(int rgb, double light) {
        int r = (int) Math.clamp((rgb >> 16 & 255) * light, 0, 255);
        int g = (int) Math.clamp((rgb >> 8 & 255) * light, 0, 255);
        int b = (int) Math.clamp((rgb & 255) * light, 0, 255);
        return r << 16 | g << 8 | b;
    }

    static int mix(int from, int to, double amount) {
        double t = clamp(amount);
        int r = (int) ((from >> 16 & 255) * (1 - t) + (to >> 16 & 255) * t);
        int g = (int) ((from >> 8 & 255) * (1 - t) + (to >> 8 & 255) * t);
        int b = (int) ((from & 255) * (1 - t) + (to & 255) * t);
        return r << 16 | g << 8 | b;
    }

    /**
     * 투명한 픽셀의 색을 채운다. 비워 두면 줄여 그릴 때 검은 테두리가 생긴다.
     * 완전히 투명한 픽셀이 있으면 게임이 밉맵의 알파를 전체적으로 높여 네모난 자국이 보이므로 알파는 1로 둔다.
     */
    static BufferedImage bleed(BufferedImage image, int rgb) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) if (image.getRGB(x, y) >>> 24 == 0) image.setRGB(x, y, 1 << 24 | rgb);
        }
        return image;
    }

    static void save(BufferedImage image, String name) throws IOException {
        File file = new File(TEXTURES, name);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
    }

    /** 부드럽게 이어지는 -0.5~0.5의 무작위 값 */
    record Noise(long seed) {
        double at(double x, double y) {
            int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
            double fx = x - ix, fy = y - iy;
            fx = fx * fx * (3 - 2 * fx);
            fy = fy * fy * (3 - 2 * fy);
            double top = hash(ix, iy) * (1 - fx) + hash(ix + 1, iy) * fx;
            double bottom = hash(ix, iy + 1) * (1 - fx) + hash(ix + 1, iy + 1) * fx;
            return top * (1 - fy) + bottom * fy - 0.5;
        }

        double hash(int x, int y) {
            long h = seed + x * 374761393L + y * 668265263L;
            h = (h ^ h >>> 13) * 1274126177L;
            return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
        }
    }
}
