package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;
import pangch.pangchMagicMod.spell.CastCircle;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;

/** 마법의 구조를 보여 주는 마법진. 시전자의 발밑과 화면에 같은 모양으로 그린다. 길이는 블록 단위다. */
final class MagicCircle {

    // 임시 값
    static final float RADIUS = 2;
    private static final float GEAR_RADIUS = 2.46f;
    private static final float STAR_RADIUS = 0.74f;
    private static final float GLYPH_DISTANCE = 1.08f;
    private static final float GLYPH_RADIUS = 0.33f;
    /** 이보다 많으면 문양이 겹치므로 줄인다. */
    private static final int FULL_SIZE_GLYPHS = 10;
    static final float FADE_TICKS = 10;
    /** 반복의 고리가 한 바퀴 도는 틱 */
    private static final int SPIN_TICKS = 120;
    /** 빛의 벽을 이루는 면의 수 */
    private static final int WALL_SIDES = 32;

    /** 칸 하나를 그린다. (0, 0)은 마법진의 중심이고 y는 아래쪽이다. layer가 클수록 위에 놓인다. */
    private interface Painter {
        void paint(int layer, Cell cell, float x, float y, float half, float angle, int argb);
    }

    /**
     * @param shown   새겨진 문양의 수
     * @param carving 마지막 문양을 새긴 정도. 첫 문양은 마법진 전체와 함께 나타난다.
     */
    private static void arrange(List<Rune> runes, int shown, float carving, float alpha, float time, Painter painter) {
        float enter = shown == 1 ? carving : 1;
        int color = ARGB.color(alpha * enter, runes.isEmpty() ? Rune.MANA_COLOR : runes.getFirst().color());
        float size = 0.6f + 0.4f * enter;
        float turn = -2 * Mth.square(1 - enter);
        painter.paint(0, Cell.RING, 0, 0, RADIUS * size, turn, color);
        painter.paint(1, Cell.STAR, 0, 0, STAR_RADIUS * size, -turn, color);
        if (runes.contains(Rune.REPEAT)) {
            painter.paint(0, Cell.GEAR, 0, 0, GEAR_RADIUS * size, time % SPIN_TICKS / SPIN_TICKS * Mth.TWO_PI, color);
        }

        float half = GLYPH_RADIUS * Math.min(1, (float) FULL_SIZE_GLYPHS / runes.size());
        for (int i = 0; i < shown; i++) {
            boolean last = i == shown - 1;
            float angle = Mth.TWO_PI * i / runes.size();
            float x = Mth.sin(angle) * GLYPH_DISTANCE;
            float y = -Mth.cos(angle) * GLYPH_DISTANCE;
            // 새기는 문양은 크게 나타나 제자리에 찍힌다.
            float stamp = last ? half * (1 + Mth.square(1 - carving)) : half;
            int glyph = ARGB.color(last ? alpha * carving : alpha, runes.get(i).color());
            painter.paint(2, Cell.MEDALLION, x, y, stamp, angle, glyph);
            painter.paint(3, Cell.of(runes.get(i)), x, y, stamp, angle, glyph);
        }
    }

    /** 화면에 그린다. half는 마법진이 들어갈 자리의 반이다. */
    static void draw(GuiGraphicsExtractor graphics, List<Rune> runes, int centerX, int centerY, float half, float time) {
        float scale = half / (runes.contains(Rune.REPEAT) ? GEAR_RADIUS : RADIUS);
        Matrix3x2fStack pose = graphics.pose();
        arrange(runes, runes.size(), 1, 1, time, (layer, cell, x, y, cellHalf, angle, argb) -> {
            pose.pushMatrix();
            // 화면에서는 문양을 읽기 쉽게 똑바로 세운다.
            pose.translate(centerX + x * scale, centerY + y * scale).rotate(layer >= 2 ? 0 : angle).scale(cellHalf * 2 * scale / cell.size());
            graphics.blit(GuiPipeline.TEXTURED, Cell.ATLAS, -cell.size() / 2, -cell.size() / 2, cell.u(), cell.v(),
                    cell.size(), cell.size(), Cell.ATLAS_SIZE, Cell.ATLAS_SIZE, argb);
            pose.popMatrix();
        });
    }

    static boolean finished(CastCircle circle) {
        return circle.phrase() == circle.runes().size();
    }

    /** 바닥에 그린다. 완성된 마법진은 퍼지면서 사라진다. */
    static void render(PoseStack.Pose pose, VertexConsumer out, CastCircle circle, float time, float gameTime, float x, float y, float z) {
        float progress = Math.min(1, time / FADE_TICKS);
        boolean finished = finished(circle);
        float scale = finished ? 1 + 0.25f * progress : 1;
        arrange(circle.runes(), finished ? circle.phrase() : circle.phrase() + 1, finished ? 1 : progress, finished ? 1 - progress : 1, gameTime,
                (layer, cell, dx, dz, half, angle, argb) ->
                        floor(pose, out, cell, x + dx * scale, y + 0.02f + 0.01f * layer, z + dz * scale, half * scale, angle, argb));
        if (finished) {
            floor(pose, out, Cell.SHOCK, x, y + 0.02f, z, RADIUS * (1 + 1.2f * Mth.sqrt(progress)), 0,
                    ARGB.color(1 - progress, circle.runes().getFirst().color()));
        }
    }

    /** 고리에서 새어 나오는 빛. 구절을 읊을 때마다 밝아지고, 완성되면 솟아오른다. */
    static void renderLight(PoseStack.Pose pose, VertexConsumer out, CastCircle circle, float time, float x, float y, float z) {
        float progress = Math.min(1, time / FADE_TICKS);
        boolean finished = finished(circle);
        float pulse = (float) Math.exp(-time / 5);
        float light = finished ? 1 - progress : (circle.phrase() == 0 ? progress : 1) * (0.5f + 0.06f * Mth.sin(time * 0.2f)) + (circle.phrase() == 0 ? 0 : 0.5f * pulse);
        float radius = RADIUS * (finished ? 1 + 0.25f * progress : 1);
        int rgb = circle.runes().getFirst().color();
        // 바닥의 빛은 고리와 구별되게 짙은 색을 쓴다. 빛의 그림에서 바깥 고리의 반지름은 전체의 0.72이다.
        floor(pose, out, Cell.GLOW, x, y + 0.01f, z, radius / 0.72f, 0, ARGB.color(Math.min(1, light), ARGB.scaleRGB(rgb, 0.55f)));

        float height = (finished ? 0.4f + 0.8f * Mth.sqrt(progress) : 0.3f + 0.25f * pulse) / 2;
        int wall = SpellEffects.drawnTwice(ARGB.color(Math.min(1, light * 0.7f), rgb));
        float side = radius * Mth.sin(Mth.PI / WALL_SIDES);
        for (int i = 0; i < WALL_SIDES; i++) {
            float sin = Mth.sin(Mth.TWO_PI * i / WALL_SIDES);
            float cos = Mth.cos(Mth.TWO_PI * i / WALL_SIDES);
            SpellEffects.quad(pose, out, x + sin * radius, y + height, z - cos * radius,
                    cos * side, 0, sin * side, 0, height, 0, Cell.WALL, wall, LightCoordsUtil.FULL_BRIGHT);
        }
    }

    private static void floor(PoseStack.Pose pose, VertexConsumer out, Cell cell, float x, float y, float z, float half, float angle, int argb) {
        float cos = Mth.cos(angle) * half;
        float sin = Mth.sin(angle) * half;
        SpellEffects.quad(pose, out, x, y, z, cos, 0, sin, sin, 0, -cos, cell, SpellEffects.drawnTwice(argb), LightCoordsUtil.FULL_BRIGHT);
    }
}
