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
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import pangch.pangchMagicMod.spell.CastCircle;
import pangch.pangchMagicMod.spell.EffectPayload;
import pangch.pangchMagicMod.spell.Op;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.spell.Rune;

/** 서버가 알린 마법진과 연산을 그린다. */
final class SpellEffects {

    /** 주변 밝기를 따르는 불투명한 입자 */
    private static final RenderType SOLID = RenderTypes.entityTranslucent(Cell.ATLAS);
    /** 반투명한 것은 모두 이것으로 그린다. 깊이를 기록하면 나중에 그려지는 유리와 물이 그 자리에서 사라진다. */
    private static final RenderType LIGHT = RenderTypes.eyes(Cell.ATLAS);

    /** 임시 값. 이 위력부터 강한 마법으로 보고 빛나게 한다. */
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
                CastCircle circle = player.getAttached(PlayerCasts.CIRCLE);
                if (circle != null && !MagicCircle.finished(circle)) motes(level, player.position(), circle.runes().getFirst().color());
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(SpellEffects::submit);
    }

    /** 마법진의 고리에서 떠오르는 빛 알갱이 */
    private static void motes(ClientLevel level, Vec3 center, int rgb) {
        for (int i = scaled(2); i > 0; i--) {
            float angle = RANDOM.nextFloat() * Mth.TWO_PI;
            double distance = MagicCircle.RADIUS * (0.7 + 0.3 * RANDOM.nextDouble());
            PARTICLES.add(level, Cell.PIXEL, center.x + Mth.sin(angle) * distance, center.y + 0.05, center.z + Mth.cos(angle) * distance,
                    0, 0.02 + 0.03 * RANDOM.nextDouble(), 0, 0, 0.07f, shade(rgb), true, 14 + RANDOM.nextInt(12));
        }
    }

    /** 한 틱 동안 날아가는 머리와 꼬리, 떨어져 나오는 부스러기 */
    private static void bolt(ClientLevel level, Vec3 from, Vec3 to, float power) {
        // 투사체는 눈에서 출발하므로 1인칭 화면을 가리지 않게 가까운 입자는 만들지 않는다.
        if (nearCamera(from)) return;
        Vec3 step = to.subtract(from);
        boolean glow = power >= GLOW_POWER;
        int color = ARGB.opaque(Rune.MANA_COLOR);
        PARTICLES.add(level, Cell.STREAK, from.x, from.y, from.z, step.x, step.y, step.z, 0, 0.3f, color, glow, 8);
        PARTICLES.add(level, Cell.ORB, from.x, from.y, from.z, step.x, step.y, step.z, 0, 0.5f, 0xFFFFFFFF, glow, 2);
        if (glow) PARTICLES.add(level, Cell.SPARK, from.x, from.y, from.z, step.x, step.y, step.z, 0, 3, color, true, 2);
        for (int i = scaled(Mth.ceil(step.length() * 5)); i > 0; i--) {
            Vec3 at = from.add(step.scale(RANDOM.nextDouble()));
            PARTICLES.add(level, Cell.PIXEL, at.x + jitter(0.12), at.y + jitter(0.12), at.z + jitter(0.12),
                    jitter(0.03), jitter(0.03), jitter(0.03), 0.002f, 0.1f, shade(Rune.MANA_COLOR), glow, 8 + RANDOM.nextInt(8));
        }
    }

    private static void hit(ClientLevel level, Vec3 at, float power) {
        float strength = (float) Math.log10(1 + power);
        boolean glow = power >= GLOW_POWER;
        if (!nearCamera(at)) {
            // 맞은 몸에 가리지 않게 카메라 쪽으로 당긴다.
            Vec3 front = at.add(camera().subtract(at).normalize().scale(0.8));
            int color = ARGB.opaque(Rune.MANA_COLOR);
            PARTICLES.add(level, Cell.FLASH, front.x, front.y, front.z, 0, 0, 0, 0, 1 + 1.2f * strength, 0xFFFFFFFF, glow, 6);
            PARTICLES.add(level, Cell.SHOCK, front.x, front.y, front.z, 0, 0, 0, 0, 1 + 2 * strength, color, glow, 9);
            if (glow) PARTICLES.add(level, Cell.SPARK, front.x, front.y, front.z, 0, 0, 0, 0, 2 + 3 * strength, color, true, 8);
        }
        for (int i = scaled(Math.min(200, 15 + (int) (40 * strength))); i > 0; i--) {
            double speed = 0.05 + 0.08 * strength * RANDOM.nextDouble();
            PARTICLES.add(level, Cell.PIXEL, at.x, at.y, at.z,
                    RANDOM.nextGaussian() * speed, RANDOM.nextGaussian() * speed + 0.05, RANDOM.nextGaussian() * speed, 0.01f,
                    0.06f + 0.06f * strength * RANDOM.nextFloat(), shade(Rune.MANA_COLOR), glow, 8 + RANDOM.nextInt(12));
        }
    }

    private static Vec3 camera() {
        return Minecraft.getInstance().gameRenderer.mainCamera().position();
    }

    private static boolean nearCamera(Vec3 at) {
        return at.distanceToSqr(camera()) < CLEAR_VIEW * CLEAR_VIEW;
    }

    /** 늙어 죽는 몸에서 떨어지는 재 */
    private static void ash(ClientLevel level, AABB body) {
        for (int i = scaled(12); i > 0; i--) {
            int gray = 0x60 + RANDOM.nextInt(0x70);
            PARTICLES.add(level, Cell.PIXEL,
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
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), SOLID,
                    (pose, out) -> PARTICLES.render(pose, out, state.cameraRenderState, partialTick, false));
            submitLight(context, 0, (pose, out) -> PARTICLES.render(pose, out, state.cameraRenderState, partialTick, true));
        }
        for (AbstractClientPlayer player : level.players()) {
            CastCircle circle = player.getAttached(PlayerCasts.CIRCLE);
            if (circle == null) continue;
            float gameTime = level.getGameTime() + partialTick;
            // 서버와 시각이 조금 어긋나면 음수가 될 수 있다.
            float time = Math.max(0, level.getGameTime() - circle.since() + partialTick);
            if (MagicCircle.finished(circle) && time >= MagicCircle.FADE_TICKS) continue;
            Vec3 at = player.getPosition(partialTick).subtract(state.cameraRenderState.pos);
            // 빛을 먼저 깔아야 고리의 글자가 또렷하다.
            submitLight(context, -1, (pose, out) -> MagicCircle.renderLight(pose, out, circle, time, (float) at.x, (float) at.y, (float) at.z));
            submitLight(context, 0, (pose, out) -> MagicCircle.render(pose, out, circle, time, gameTime, (float) at.x, (float) at.y, (float) at.z));
        }
    }

    /**
     * 유리와 물 같은 블록을 그리기 전과 후에 한 번씩 그린다. 블록 뒤에 있으면 먼저 그린 것이 비쳐 보이고,
     * 앞에 있으면 나중에 그린 것이 블록 위에 놓인다. 색은 {@link #drawnTwice}로 맞춘다.
     */
    private static void submitLight(LevelSubmitContext context, int order, SubmitNodeCollector.CustomGeometryRenderer renderer) {
        OrderedSubmitNodeCollector collector = context.submitNodeCollector().order(order);
        collector.submitCustomGeometry(context.poseStack(), LIGHT, renderer);
        if (collector instanceof SubmitNodeCollection nodes) {
            nodes.afterTerrain.submit(new CustomFeatureRenderer.Submit(context.poseStack().last().copy(), LIGHT, renderer));
        }
    }

    /** 두 번 겹쳐 그렸을 때 원래 진하기가 되는 색 */
    static int drawnTwice(int argb) {
        return ARGB.color(1 - Mth.sqrt(1 - ARGB.alphaFloat(argb)), argb);
    }

    /** 가운데 점과 오른쪽, 위쪽 벡터로 사각형을 그린다. */
    static void quad(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z,
                     float rx, float ry, float rz, float ux, float uy, float uz, Cell cell, int argb, int light) {
        float u = (float) cell.u() / Cell.ATLAS_SIZE;
        float v = (float) cell.v() / Cell.ATLAS_SIZE;
        float size = (float) cell.size() / Cell.ATLAS_SIZE;
        vertex(pose, out, x - rx + ux, y - ry + uy, z - rz + uz, u, v, argb, light);
        vertex(pose, out, x - rx - ux, y - ry - uy, z - rz - uz, u, v + size, argb, light);
        vertex(pose, out, x + rx - ux, y + ry - uy, z + rz - uz, u + size, v + size, argb, light);
        vertex(pose, out, x + rx + ux, y + ry + uy, z + rz + uz, u + size, v, argb, light);
    }

    /** 두 점을 잇는 띠. side는 폭의 반이고 양 끝에서 각각 start, end배가 된다. */
    static void band(PoseStack.Pose pose, VertexConsumer out, float x0, float y0, float z0, float x1, float y1, float z1,
                     Vector3f side, float start, float end, Cell cell, int argb, int light) {
        float u = (float) cell.u() / Cell.ATLAS_SIZE;
        float v = (float) cell.v() / Cell.ATLAS_SIZE;
        float size = (float) cell.size() / Cell.ATLAS_SIZE;
        vertex(pose, out, x0 + side.x * start, y0 + side.y * start, z0 + side.z * start, u, v, argb, light);
        vertex(pose, out, x0 - side.x * start, y0 - side.y * start, z0 - side.z * start, u, v + size, argb, light);
        vertex(pose, out, x1 - side.x * end, y1 - side.y * end, z1 - side.z * end, u + size, v + size, argb, light);
        vertex(pose, out, x1 + side.x * end, y1 + side.y * end, z1 + side.z * end, u + size, v, argb, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v, int argb, int light) {
        out.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
}
