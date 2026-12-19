package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.CastCircle;
import pangch.pangchMagicMod.spell.EffectPayload;
import pangch.pangchMagicMod.spell.Op;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.spell.Rune;

/** 서버가 알린 마법진과 연산을 그린다. */
final class SpellEffects {

    /**
     * 128×128 그림 한 장. 왼쪽 위 64×64는 마법진, (64, 0)은 흰 픽셀이고,
     * y = 64부터 16×16 칸마다 룬 문양이 {@link Rune} 순서로 8개씩 놓인다.
     */
    private static final RenderType TYPE = RenderTypes.entityTranslucent(PangchMagicMod.id("textures/effect/spell.png"));
    static final float PIXEL_U = 72 / 128f;
    static final float PIXEL_V = 8 / 128f;
    private static final float CELL = 16 / 128f;

    // 임시 값
    private static final float CIRCLE_RADIUS = 2;
    private static final float GLYPH_DISTANCE = 1.28f;
    /** 이보다 많으면 문양이 겹치므로 줄인다. */
    private static final int FULL_SIZE_GLYPHS = 11;
    private static final float FADE_TICKS = 10;
    /** 반복이 있는 마법진의 고리가 한 바퀴 도는 틱 */
    private static final int SPIN_TICKS = 120;
    /** 이 위력부터 강한 마법으로 보고 빛나게 한다. */
    private static final float GLOW_POWER = 20;

    private static final double CLEAR_VIEW = 2;

    static final SpellParticles PARTICLES = new SpellParticles();
    private static final RandomSource RANDOM = RandomSource.create();

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(EffectPayload.TYPE, (payload, context) -> {
            ClientLevel level = context.client().level;
            switch (payload.op()) {
                case Op.SHOOT -> bolt(level, payload.from(), payload.to(), payload.power());
                case Op.DAMAGE -> hit(level, payload.to(), payload.power());
            }
        });
        ClientTickEvents.END_LEVEL_TICK.register(level -> {
            PARTICLES.tick(level);
            for (AbstractClientPlayer player : level.players()) {
                float aged = AgingDeath.progress(player, 1);
                if (aged > 0 && aged < 1) ash(level, player.getBoundingBox());
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(SpellEffects::submit);
    }

    /** 한 틱 동안 날아간 자리를 큰 덩어리와 작은 부스러기로 채운다. */
    private static void bolt(ClientLevel level, Vec3 from, Vec3 to, float power) {
        Vec3 step = to.subtract(from);
        Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        boolean glow = power >= GLOW_POWER;
        int count = scaled(Mth.ceil(step.length() * 14));
        for (int i = 0; i < count; i++) {
            Vec3 at = from.add(step.scale((i + 1.0) / count));
            // 투사체는 눈에서 출발하므로 1인칭 화면을 가리지 않게 가까운 입자는 만들지 않는다.
            if (at.distanceToSqr(camera) < CLEAR_VIEW * CLEAR_VIEW) continue;
            boolean lump = i % 2 == 0;
            double spread = lump ? 0.05 : 0.12;
            PARTICLES.add(level, at.x + jitter(spread), at.y + jitter(spread), at.z + jitter(spread),
                    jitter(0.02), jitter(0.02), jitter(0.02), 0,
                    lump ? 0.28f : 0.08f, shade(Rune.MANA_COLOR), glow, lump ? 4 : 8 + RANDOM.nextInt(8));
        }
    }

    private static void hit(ClientLevel level, Vec3 at, float power) {
        float strength = (float) Math.log10(1 + power);
        int count = scaled(Math.min(200, 15 + (int) (40 * strength)));
        for (int i = 0; i < count; i++) {
            double speed = 0.05 + 0.08 * strength * RANDOM.nextDouble();
            PARTICLES.add(level, at.x, at.y, at.z,
                    RANDOM.nextGaussian() * speed, RANDOM.nextGaussian() * speed + 0.05, RANDOM.nextGaussian() * speed, 0.01f,
                    0.1f + 0.06f * strength, shade(Rune.MANA_COLOR), power >= GLOW_POWER, 8 + RANDOM.nextInt(12));
        }
    }

    /** 늙어 죽는 몸에서 떨어지는 재 */
    private static void ash(ClientLevel level, AABB body) {
        for (int i = scaled(12); i > 0; i--) {
            int gray = 0x60 + RANDOM.nextInt(0x70);
            PARTICLES.add(level,
                    Mth.lerp(RANDOM.nextDouble(), body.minX, body.maxX),
                    Mth.lerp(RANDOM.nextDouble(), body.minY, body.maxY),
                    Mth.lerp(RANDOM.nextDouble(), body.minZ, body.maxZ),
                    jitter(0.04), RANDOM.nextDouble() * 0.03, jitter(0.04), 0.004f,
                    0.1f, ARGB.color(255, gray, gray, gray - 8), false, 20 + RANDOM.nextInt(20));
        }
    }

    /** 게임의 입자 설정에 맞춘 개수 */
    private static int scaled(int count) {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> count;
            case DECREASED -> Mth.ceil(count / 2f);
            case MINIMAL -> Mth.ceil(count / 6f);
        };
    }

    private static double jitter(double size) {
        return (RANDOM.nextDouble() * 2 - 1) * size;
    }

    private static int shade(int rgb) {
        return ARGB.scaleRGB(ARGB.opaque(rgb), 0.7f + 0.3f * RANDOM.nextFloat());
    }

    private static void submit(LevelSubmitContext context) {
        LevelRenderState state = context.levelState();
        ClientLevel level = Minecraft.getInstance().level;
        float partialTick = state.worldPartialTicks;
        if (PARTICLES.count > 0) {
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE,
                    (pose, out) -> PARTICLES.render(pose, out, state.cameraRenderState, partialTick));
        }
        for (AbstractClientPlayer player : level.players()) {
            CastCircle circle = player.getAttached(PlayerCasts.CIRCLE);
            if (circle == null) continue;
            // 서버와 시각이 조금 어긋나면 음수가 될 수 있다.
            float time = Math.max(0, level.getGameTime() - circle.since() + partialTick);
            if (circle.phrase() == circle.runes().size() && time >= FADE_TICKS) continue;
            Vec3 at = player.getPosition(partialTick).subtract(state.cameraRenderState.pos);
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE,
                    (pose, out) -> circle(pose, out, circle, time, (float) at.x, (float) at.y + 0.03f, (float) at.z,
                            circle.runes().contains(Rune.REPEAT) ? (level.getGameTime() % SPIN_TICKS + partialTick) * Mth.TWO_PI / SPIN_TICKS : 0));
        }
    }

    private static void circle(PoseStack.Pose pose, VertexConsumer out, CastCircle circle, float time, float x, float y, float z, float spin) {
        int runes = circle.runes().size();
        float carving = Math.min(1, time / FADE_TICKS);
        boolean finished = circle.phrase() == runes;
        float alpha = finished ? 1 - carving : 1;
        // 완성된 마법진은 퍼지면서 사라진다.
        float scale = finished ? 1 + 0.2f * carving : 1;

        float radius = CIRCLE_RADIUS * scale;
        float spinX = Mth.cos(spin) * radius;
        float spinZ = Mth.sin(spin) * radius;
        quad(pose, out, x, y, z, spinX, 0, spinZ, spinZ, 0, -spinX, 0, 0, 0.5f,
                ARGB.color(circle.phrase() == 0 ? carving : alpha, circle.runes().getFirst().color()), LightCoordsUtil.FULL_BRIGHT);

        float half = 0.5f * scale * Math.min(1, (float) FULL_SIZE_GLYPHS / runes);
        for (int i = 0; i < runes && i <= circle.phrase(); i++) {
            Rune rune = circle.runes().get(i);
            float angle = Mth.TWO_PI * i / runes;
            float sin = Mth.sin(angle);
            float cos = Mth.cos(angle);
            quad(pose, out, x + sin * GLYPH_DISTANCE * scale, y + 0.005f, z - cos * GLYPH_DISTANCE * scale,
                    cos * half, 0, sin * half, sin * half, 0, -cos * half,
                    rune.ordinal() % 8 * CELL, 0.5f + rune.ordinal() / 8 * CELL, CELL,
                    ARGB.color(i == circle.phrase() ? carving : alpha, rune.color()), LightCoordsUtil.FULL_BRIGHT);
        }
    }

    /** 가운데 점과 오른쪽, 위쪽 벡터로 사각형을 그린다. uv는 왼쪽 위이고 uvSize는 한 변의 길이다. */
    static void quad(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z,
                     float rx, float ry, float rz, float ux, float uy, float uz,
                     float u, float v, float uvSize, int argb, int light) {
        vertex(pose, out, x - rx + ux, y - ry + uy, z - rz + uz, u, v, argb, light);
        vertex(pose, out, x - rx - ux, y - ry - uy, z - rz - uz, u, v + uvSize, argb, light);
        vertex(pose, out, x + rx - ux, y + ry - uy, z + rz - uz, u + uvSize, v + uvSize, argb, light);
        vertex(pose, out, x + rx + ux, y + ry + uy, z + rz + uz, u + uvSize, v, argb, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v, int argb, int light) {
        out.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
}
