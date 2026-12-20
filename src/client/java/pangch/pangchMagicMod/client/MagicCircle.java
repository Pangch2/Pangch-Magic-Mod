package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import pangch.pangchMagicMod.spell.CastCircle;
import pangch.pangchMagicMod.spell.Element;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;
import java.util.function.ToIntFunction;

/** 마법의 구조를 보여 주는 마법진. 시전자의 발밑과 화면에 같은 모양으로 그린다. 길이는 블록 단위다. */
final class MagicCircle {

    // 임시 값
    static final float RADIUS = 2;
    private static final float GEAR_RADIUS = 2.46f;
    private static final float STAR_RADIUS = 0.72f;
    private static final float GLYPH_DISTANCE = 1.08f;
    private static final float GLYPH_RADIUS = 0.33f;
    /** 이보다 많으면 문양이 겹치므로 줄인다. */
    private static final int FULL_SIZE_GLYPHS = 10;
    static final float FADE_TICKS = 10;
    /** 반복의 고리가 한 바퀴 도는 틱 */
    private static final int SPIN_TICKS = 120;
    /** 원을 나누어 그리는 조각의 수 */
    private static final int SIDES = 48;
    /** 육각별의 꼭짓점과 그 선의 굵기의 반. STAR 칸의 그림과 같은 값이다. */
    private static final float STAR_TIP = 0.8f;
    private static final float STAR_LINE = 0.04f;
    /** 빛나는 문양의 어두운 바탕 */
    private static final int BACKDROP = 0xE0141E36;

    /**
     * 칸 하나를 그린다. (0, 0)은 마법진의 중심이고 y는 아래쪽이다. layer가 클수록 위에 놓인다.
     * drawn은 펜으로 그린 정도이고, 1이면 다 그렸다.
     */
    private interface Painter {
        void paint(int layer, Cell cell, float x, float y, float half, float angle, float drawn, int argb);
    }

    /**
     * @param written 새긴 문양의 수. 소수 부분은 지금 새기는 문양을 그린 정도다.
     * @param glyphs  룬마다 문양을 그리는 색
     */
    private static void arrange(List<Rune> runes, float written, int line, ToIntFunction<Rune> glyphs, float time, Painter painter) {
        float drawn = runes.isEmpty() ? 1 : written / runes.size();
        painter.paint(0, Cell.RING, 0, 0, RADIUS, 0, drawn, line);
        painter.paint(1, Cell.STAR, 0, 0, STAR_RADIUS, 0, drawn, line);
        if (runes.contains(Rune.REPEAT)) {
            painter.paint(0, Cell.GEAR, 0, 0, GEAR_RADIUS, time % SPIN_TICKS / SPIN_TICKS * Mth.TWO_PI, drawn, line);
        }
        float half = GLYPH_RADIUS * Math.min(1, (float) FULL_SIZE_GLYPHS / runes.size());
        for (int i = 0; i < written; i++) {
            float angle = Mth.TWO_PI * i / runes.size();
            float x = Mth.sin(angle) * GLYPH_DISTANCE;
            float y = -Mth.cos(angle) * GLYPH_DISTANCE;
            float carved = Math.min(1, written - i);
            painter.paint(2, Cell.DISC, x, y, half, angle, carved, BACKDROP);
            int color = glyphs.applyAsInt(runes.get(i));
            painter.paint(3, Cell.MEDALLION, x, y, half, angle, carved, color);
            painter.paint(4, Cell.of(runes.get(i)), x, y, half * 0.86f, angle, carved, color);
        }
    }

    /** 고리와 별의 색. 문양은 저마다 자기 계열색을 쓰고, 고리는 처음 입힌 속성의 색을 따른다. */
    static int color(List<Rune> runes) {
        for (Rune rune : runes) if (rune.element() != Element.MANA) return ARGB.opaque(rune.color());
        return ARGB.opaque(Element.MANA.color);
    }

    /**
     * 화면에 그린다. half는 마법진이 들어갈 자리의 반이다.
     *
     * @param written 새긴 문양의 수. 소수 부분만큼 마지막 문양의 잉크가 번진다.
     * @param glow    0이면 종이 위의 잉크이고 1이면 계열색으로 빛난다.
     */
    static void draw(GuiGraphicsExtractor graphics, List<Rune> runes, float centerX, float centerY, float half, float time, float written, float glow) {
        float scale = half / (runes.contains(Rune.REPEAT) ? GEAR_RADIUS : RADIUS);
        int color = color(runes);
        arrange(runes, written, inked(color, glow), rune -> inked(rune.color(), glow), time, (layer, cell, x, y, cellHalf, angle, drawn, argb) -> {
            boolean glyph = layer >= 2;
            if (cell == Cell.DISC) argb = ARGB.multiplyAlpha(argb, glow);
            // 새기는 문양은 크게 번졌다가 제자리에 스민다. 화면에서는 읽기 쉽게 똑바로 세운다.
            cell.draw(graphics, centerX + x * scale, centerY + y * scale, cellHalf * scale * (glyph ? 1 + Mth.square(1 - drawn) : 1),
                    glyph ? 0 : angle, glyph ? ARGB.multiplyAlpha(argb, drawn) : argb);
        });
    }

    /** 룬 문양 하나. 종이 위의 잉크이거나, 어두운 바탕 위에서 계열색으로 빛난다. */
    static void drawRune(GuiGraphicsExtractor graphics, Rune rune, float centerX, float centerY, float half, float glow, float alpha) {
        if (glow > 0) Cell.DISC.draw(graphics, centerX, centerY, half * 1.15f, 0, ARGB.multiplyAlpha(BACKDROP, glow * alpha));
        Cell.of(rune).draw(graphics, centerX, centerY, half, 0, ARGB.multiplyAlpha(inked(rune.color(), glow), alpha));
    }

    /** 종이에 쓴 잉크가 계열색으로 빛나는 정도에 따른 색 */
    private static int inked(int rgb, float glow) {
        return ARGB.srgbLerp(glow, OpenBook.ink(rgb), ARGB.opaque(rgb));
    }

    static boolean finished(CastCircle circle) {
        return circle.phrase() == circle.runes().size();
    }

    /** 지금 구절을 읊은 정도 */
    static float progress(CastCircle circle, float time) {
        return circle.ticks() == 0 ? 1 : Math.min(1, time / circle.ticks());
    }

    private static float written(CastCircle circle, float time) {
        return finished(circle) ? circle.phrase() : circle.phrase() + progress(circle, time);
    }

    /** 바닥에 그린다. 영창하는 동안 펜이 한 바퀴 돌며 그리고, 완성되면 퍼지면서 사라진다. */
    static void render(PoseStack.Pose pose, VertexConsumer out, CastCircle circle, float time, float gameTime, float x, float y, float z) {
        boolean finished = finished(circle);
        float fade = finished ? Math.min(1, time / FADE_TICKS) : 0;
        float scale = 1 + 0.25f * fade;
        int color = color(circle.runes());
        arrange(circle.runes(), written(circle, time), color, rune -> ARGB.opaque(rune.color()), gameTime, (layer, cell, dx, dz, half, angle, drawn, argb) -> {
            Brush brush = new Brush(pose, out, cell, x + dx * scale, y + 0.02f + 0.01f * layer, z + dz * scale, half * scale, angle, ARGB.multiplyAlpha(argb, 1 - fade));
            if (drawn >= 1) brush.stamp();
            else if (cell == Cell.STAR) brush.star(drawn);
            else brush.sweep(0, 1, drawn);
        });
        if (finished) {
            new Brush(pose, out, Cell.WAVE, x, y + 0.02f, z, RADIUS * (1 + 1.2f * Mth.sqrt(fade)), 0, ARGB.multiplyAlpha(color, 1 - fade)).stamp();
        }
    }

    /** 고리에서 새어 나오는 빛. 펜이 지나간 곳을 따라 밝아지고, 완성되면 솟아오른다. */
    static void renderLight(PoseStack.Pose pose, VertexConsumer out, CastCircle circle, float time, float x, float y, float z) {
        boolean finished = finished(circle);
        float fade = finished ? Math.min(1, time / FADE_TICKS) : 0;
        float drawn = written(circle, time) / circle.runes().size();
        // 구절을 새로 읊을 때마다 번쩍인다.
        float pulse = circle.phrase() == 0 ? 0 : (float) Math.exp(-time / 5);
        float light = finished ? 1 - fade : 0.5f + 0.06f * Mth.sin(time * 0.2f) + 0.5f * pulse;
        float radius = RADIUS * (1 + 0.25f * fade);
        int color = color(circle.runes());
        // 바닥의 빛은 고리와 구별되게 짙은 색을 쓴다. 빛의 그림에서 바깥 고리의 반지름은 전체의 0.72이다.
        new Brush(pose, out, Cell.GLOW, x, y + 0.01f, z, radius / 0.72f, 0, ARGB.color(Math.min(1, light), ARGB.scaleRGB(color, 0.55f))).sweep(0, 1, drawn);

        float height = (finished ? 0.4f + 0.8f * Mth.sqrt(fade) : 0.3f + 0.25f * pulse) / 2;
        int wall = SpellEffects.drawnTwice(ARGB.color(Math.min(1, light * 0.7f), color));
        float side = radius * Mth.sin(Mth.PI / SIDES);
        for (int i = 0; i < drawn * SIDES; i++) {
            float sin = Mth.sin(Mth.TWO_PI * (i + 0.5f) / SIDES);
            float cos = Mth.cos(Mth.TWO_PI * (i + 0.5f) / SIDES);
            SpellEffects.quad(pose, out, x + sin * radius, y + height, z - cos * radius,
                    cos * side, 0, sin * side, 0, height, 0, Cell.WALL, wall, LightCoordsUtil.FULL_BRIGHT);
        }
        if (finished) return;
        // 펜촉
        float angle = Mth.TWO_PI * drawn;
        new Brush(pose, out, Cell.LIGHT, x + Mth.sin(angle) * RADIUS * 0.95f, y + 0.06f, z - Mth.cos(angle) * RADIUS * 0.95f, 0.2f, 0, 0xFFFFFFFF).stamp();
    }

    /** 바닥에 눕힌 칸 하나에 그리는 붓. 위치는 칸의 중심이 (0, 0)이고 양 끝이 -1과 1인 좌표로 정한다. */
    private record Brush(PoseStack.Pose pose, VertexConsumer out, Cell cell, float x, float y, float z, float half, float angle, int argb) {

        /** 칸 전체를 한 번에 찍는다. */
        void stamp() {
            point(-1, -1);
            point(-1, 1);
            point(1, 1);
            point(1, -1);
        }

        /** 위에서 시계 방향으로 돌며 안쪽과 바깥쪽 반지름 사이를 drawn만큼 그린다. */
        void sweep(float inner, float outer, float drawn) {
            for (int i = 0; i < drawn * SIDES; i++) {
                float from = Mth.TWO_PI * i / SIDES;
                float to = Mth.TWO_PI * Math.min(drawn, (i + 1f) / SIDES);
                point(Mth.sin(from) * outer, -Mth.cos(from) * outer);
                point(Mth.sin(from) * inner, -Mth.cos(from) * inner);
                point(Mth.sin(to) * inner, -Mth.cos(to) * inner);
                point(Mth.sin(to) * outer, -Mth.cos(to) * outer);
            }
        }

        /** 육각별의 여섯 획을 차례로 긋고, 두르는 원은 함께 돌며 그린다. */
        void star(float drawn) {
            sweep(0.84f, 1, drawn);
            sweep(0, 0.3f, drawn);
            for (int i = 0; i < drawn * 6; i++) {
                float from = Mth.PI * (i / 3) + Mth.TWO_PI * (i % 3) / 3;
                float to = from + Mth.TWO_PI / 3;
                float length = Math.min(1, drawn * 6 - i);
                float x0 = Mth.sin(from) * STAR_TIP;
                float y0 = -Mth.cos(from) * STAR_TIP;
                float x1 = Mth.lerp(length, x0, Mth.sin(to) * STAR_TIP);
                float y1 = Mth.lerp(length, y0, -Mth.cos(to) * STAR_TIP);
                float dx = x1 - x0;
                float dy = y1 - y0;
                // 획에 직각인 벡터
                float scale = STAR_LINE / Math.max(1e-4f, Mth.sqrt(dx * dx + dy * dy));
                float nx = dy * scale;
                float ny = -dx * scale;
                point(x0 + nx, y0 + ny);
                point(x0 - nx, y0 - ny);
                point(x1 - nx, y1 - ny);
                point(x1 + nx, y1 + ny);
            }
        }

        private void point(float px, float py) {
            float cos = Mth.cos(angle) * half;
            float sin = Mth.sin(angle) * half;
            SpellEffects.vertex(pose, out, x + cos * px - sin * py, y, z + sin * px + cos * py, cell.u(px), cell.v(py), SpellEffects.drawnTwice(argb), LightCoordsUtil.FULL_BRIGHT);
        }
    }
}
