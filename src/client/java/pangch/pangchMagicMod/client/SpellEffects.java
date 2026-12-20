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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import pangch.pangchMagicMod.spell.CastCircle;
import pangch.pangchMagicMod.spell.EffectPayload;
import pangch.pangchMagicMod.spell.PlayerCasts;

/** 서버가 알린 영창과 연산을 그린다. */
final class SpellEffects {

    /** 주변 밝기를 따르는 불투명한 입자 */
    static final RenderType SOLID = RenderTypes.entityTranslucent(Cell.PARTICLE);
    /** 반투명한 것은 모두 이것으로 그린다. 깊이를 기록하면 나중에 그려지는 유리와 물이 그 자리에서 사라진다. */
    static final RenderType LIGHT = RenderTypes.eyes(Cell.PARTICLE);
    private static final RenderType CIRCLE = RenderTypes.eyes(Cell.CIRCLE);

    /** 시전할 때는 영창과 마법의 이펙트만 보인다. 발밑의 마법진은 다른 곳에 쓸 때까지 꺼 둔다. */
    private static final boolean CAST_CIRCLE = false;

    static final SpellParticles PARTICLES = new SpellParticles();

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(EffectPayload.TYPE, (payload, context) -> {
            ClientLevel level = context.client().level;
            OpEffects.play(level, payload, Vec3.ZERO);
            Entity source = payload.source() < 0 ? null : level.getEntity(payload.source());
            if (source == null) return;
            for (LivingEntity mirage : BodyLooks.mirages(source)) OpEffects.play(level, payload, mirage.position().subtract(source.position()));
        });
        ClientTickEvents.END_LEVEL_TICK.register(level -> {
            PARTICLES.tick(level);
            for (AbstractClientPlayer player : level.players()) {
                float aged = AgingDeath.progress(player, 1);
                if (aged > 0 && aged < 1) OpEffects.ash(level, player.getBoundingBox());
                CastCircle circle = player.getAttached(PlayerCasts.CIRCLE);
                if (CAST_CIRCLE && circle != null && !MagicCircle.finished(circle)) OpEffects.motes(level, player.position(), MagicCircle.color(circle.runes()));
            }
            HeldWeapon.tick(level);
            Updrafts.tick(level);
            BodyLooks.tick(level);
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(SpellEffects::submit);
    }

    private static void submit(LevelSubmitContext context) {
        LevelRenderState state = context.levelState();
        ClientLevel level = Minecraft.getInstance().level;
        float partialTick = state.worldPartialTicks;
        if (PARTICLES.count > 0) {
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), SOLID,
                    (pose, out) -> PARTICLES.render(pose, out, state.cameraRenderState, partialTick, false));
            submitLight(context, 0, LIGHT, (pose, out) -> PARTICLES.render(pose, out, state.cameraRenderState, partialTick, true));
        }
        for (AbstractClientPlayer player : level.players()) {
            HeldWeapon.submit(context, player, partialTick);
            CastCircle circle = player.getAttached(PlayerCasts.CIRCLE);
            if (circle == null) continue;
            float gameTime = level.getGameTime() + partialTick;
            // 서버와 시각이 조금 어긋나면 음수가 될 수 있다.
            float time = Math.max(0, level.getGameTime() - circle.since() + partialTick);
            if (MagicCircle.finished(circle) && time >= MagicCircle.FADE_TICKS) continue;
            submitCast(context, player, circle, time, gameTime, partialTick);
            for (LivingEntity mirage : BodyLooks.mirages(player)) submitCast(context, mirage, circle, time, gameTime, partialTick);
        }
        BodyLooks.submit(context, level, partialTick);
    }

    private static void submitCast(LevelSubmitContext context, LivingEntity caster, CastCircle circle, float time, float gameTime, float partialTick) {
        Vec3 at = caster.getPosition(partialTick).subtract(context.levelState().cameraRenderState.pos);
        Chant.submit(context, caster, circle, time, at);
        if (!CAST_CIRCLE) return;
        // 빛을 먼저 깔아야 고리의 글자가 또렷하다.
        submitLight(context, -1, CIRCLE, (pose, out) -> MagicCircle.renderLight(pose, out, circle, time, (float) at.x, (float) at.y, (float) at.z));
        submitLight(context, 0, CIRCLE, (pose, out) -> MagicCircle.render(pose, out, circle, time, gameTime, (float) at.x, (float) at.y, (float) at.z));
    }

    /**
     * 유리와 물 같은 블록을 그리기 전과 후에 한 번씩 그린다. 블록 뒤에 있으면 먼저 그린 것이 비쳐 보이고,
     * 앞에 있으면 나중에 그린 것이 블록 위에 놓인다. 색은 {@link #drawnTwice}로 맞춘다.
     */
    static void submitLight(LevelSubmitContext context, int order, RenderType type, SubmitNodeCollector.CustomGeometryRenderer renderer) {
        OrderedSubmitNodeCollector collector = context.submitNodeCollector().order(order);
        collector.submitCustomGeometry(context.poseStack(), type, renderer);
        if (collector instanceof SubmitNodeCollection nodes) {
            nodes.afterTerrain.submit(new CustomFeatureRenderer.Submit(context.poseStack().last().copy(), type, renderer));
        }
    }

    /** 두 번 겹쳐 그렸을 때 원래 진하기가 되는 색 */
    static int drawnTwice(int argb) {
        return ARGB.color(1 - Mth.sqrt(1 - ARGB.alphaFloat(argb)), argb);
    }

    /** 가운데 점과 오른쪽, 위쪽 벡터로 사각형을 그린다. */
    static void quad(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z,
                     float rx, float ry, float rz, float ux, float uy, float uz, Cell cell, int argb, int light) {
        vertex(pose, out, x - rx + ux, y - ry + uy, z - rz + uz, cell.u(-1), cell.v(-1), argb, light);
        vertex(pose, out, x - rx - ux, y - ry - uy, z - rz - uz, cell.u(-1), cell.v(1), argb, light);
        vertex(pose, out, x + rx - ux, y + ry - uy, z + rz - uz, cell.u(1), cell.v(1), argb, light);
        vertex(pose, out, x + rx + ux, y + ry + uy, z + rz + uz, cell.u(1), cell.v(-1), argb, light);
    }

    /** 두 점을 잇는 띠. side는 폭의 반이고 양 끝에서 각각 start, end배가 된다. */
    static void band(PoseStack.Pose pose, VertexConsumer out, float x0, float y0, float z0, float x1, float y1, float z1,
                     Vector3f side, float start, float end, Cell cell, int argb, int light) {
        vertex(pose, out, x0 + side.x * start, y0 + side.y * start, z0 + side.z * start, cell.u(-1), cell.v(-1), argb, light);
        vertex(pose, out, x0 - side.x * start, y0 - side.y * start, z0 - side.z * start, cell.u(-1), cell.v(1), argb, light);
        vertex(pose, out, x1 - side.x * end, y1 - side.y * end, z1 - side.z * end, cell.u(1), cell.v(1), argb, light);
        vertex(pose, out, x1 + side.x * end, y1 + side.y * end, z1 + side.z * end, cell.u(1), cell.v(-1), argb, light);
    }

    static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v, int argb, int light) {
        out.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
}
