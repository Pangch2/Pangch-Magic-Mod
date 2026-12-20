package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.Afflictions;
import pangch.pangchMagicMod.spell.Afflictions.Look;
import pangch.pangchMagicMod.spell.BarrierSystem;
import pangch.pangchMagicMod.spell.Element;
import pangch.pangchMagicMod.spell.Op;
import pangch.pangchMagicMod.spell.Phantom;
import pangch.pangchMagicMod.spell.PhantomSystem;
import pangch.pangchMagicMod.spell.Veil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 상태에 걸린 몸, 몸을 두른 막, 분신의 모습. 무엇을 보여 줄지는 서버가 붙임 데이터로 알린다. */
public final class BodyLooks {

    /** 몸에 덧입히는 색. 없으면 그대로 그린다. */
    public static final RenderStateDataKey<Integer> TINT = RenderStateDataKey.create();

    // shortcut: 본체의 이펙트를 따라 내는 분신은 40명까지만이다, 이보다 많이 보여야 하면 마법진을 한 번에 묶어 그린다
    private static final int MAX_MIRRORED = 40;
    private static final List<LivingEntity> LOOKED = new ArrayList<>();
    private static final List<LivingEntity> MIRAGES = new ArrayList<>();
    /** 변이한 몸 대신 그리는 짐승 */
    private static final Map<LivingEntity, LivingEntity> DISGUISES = new HashMap<>();

    static void init() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.HOTBAR, PangchMagicMod.id("body_look"), BodyLooks::clouded);
    }

    /** 월드의 생물을 한 번 훑어 이번 틱에 다르게 보일 몸을 모은다. */
    static void tick(ClientLevel level) {
        LOOKED.clear();
        MIRAGES.clear();
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity body)) continue;
            Look look = body.getAttached(Afflictions.LOOK);
            if (look != null) {
                LOOKED.add(body);
                if (!Chant.isOwnView(body)) aura(level, body, look);
            }
            Phantom phantom = body.getAttached(PhantomSystem.PHANTOM);
            if (phantom != null && phantom.op() == Op.MIRAGE && MIRAGES.size() < MAX_MIRRORED) MIRAGES.add(body);
        }
        DISGUISES.keySet().removeIf(body -> body.isRemoved() || !isMorphed(body.getAttached(Afflictions.LOOK)));
        for (LivingEntity body : LOOKED) if (isMorphed(body.getAttached(Afflictions.LOOK))) disguise(level, body);
    }

    private static void aura(ClientLevel level, LivingEntity body, Look look) {
        switch (look) {
            case FROZEN, CHAINED -> OpEffects.aura(level, Element.ICE, body.getBoundingBox(), 15);
            case ROOTED -> OpEffects.aura(level, Element.NATURE, body.getBoundingBox(), 10);
            case STUNNED -> OpEffects.sparks(level, body.getBoundingBox(), 0.4f);
            case CHARGED -> OpEffects.sparks(level, body.getBoundingBox().inflate(0.2), 0.9f);
            case BLAZING -> OpEffects.aura(level, Element.FIRE, body.getBoundingBox().inflate(0.2), 600);
            case RABBIT, PIG, BANISHED -> {
            }
        }
    }

    /** 이 사람의 마법을 따라 내는 분신들 */
    static List<LivingEntity> mirages(Entity owner) {
        if (MIRAGES.isEmpty()) return List.of();
        List<LivingEntity> own = new ArrayList<>();
        for (LivingEntity mirage : MIRAGES) {
            Phantom phantom = mirage.getAttached(PhantomSystem.PHANTOM);
            if (phantom != null && phantom.owner() == owner.getId()) own.add(mirage);
        }
        return own;
    }

    // ---- 몸을 대신하거나 물들이기: 믹스인이 부른다 ----

    /** 추방된 몸은 본인에게만 보인다. */
    public static boolean isHidden(Entity entity) {
        return entity instanceof LivingEntity && entity.getAttached(Afflictions.LOOK) == Look.BANISHED && entity != Minecraft.getInstance().player;
    }

    /** 월드에 그릴 몸. 변이했으면 짐승이다. */
    public static Entity shown(Entity entity) {
        return entity instanceof LivingEntity body ? DISGUISES.getOrDefault(body, body) : entity;
    }

    private static boolean isMorphed(Look look) {
        return look == Look.RABBIT || look == Look.PIG;
    }

    private static void disguise(ClientLevel level, LivingEntity body) {
        LivingEntity shape = DISGUISES.get(body);
        if (shape == null) {
            shape = (body.getAttached(Afflictions.LOOK) == Look.RABBIT ? EntityTypes.RABBIT : EntityTypes.PIG).create(level, EntitySpawnReason.LOAD);
            if (shape == null) return;
            // 월드에 넣지 않는 몸이라 번호가 없으면 그릴 수 없다.
            shape.setId(body.getId());
            shape.snapTo(body.position(), body.getYRot(), 0);
            DISGUISES.put(body, shape);
        }
        boolean moving = body.position().distanceToSqr(shape.getX(), body.getY(), shape.getZ()) > 1e-4;
        double hop = 0;
        if (shape instanceof Rabbit rabbit) {
            if (moving) {
                hop = 0.35 * Math.abs(Mth.sin(body.tickCount * 0.6f));
                rabbit.hopAnimationState.startIfStopped(shape.tickCount);
            } else {
                rabbit.hopAnimationState.stop();
            }
        }
        shape.setOldPosAndRot();
        shape.yBodyRotO = shape.yBodyRot;
        shape.yHeadRotO = shape.yHeadRot;
        shape.setPos(body.getX(), body.getY() + hop, body.getZ());
        shape.setYRot(body.getYRot());
        shape.setXRot(body.getXRot());
        shape.yBodyRot = body.yBodyRot;
        shape.yHeadRot = body.yHeadRot;
        shape.tickCount++;
        shape.calculateEntityAnimation(false);
    }

    public static void extract(LivingEntity body, LivingEntityRenderState state) {
        Phantom phantom = body.getAttached(PhantomSystem.PHANTOM);
        if (phantom != null && phantom.op() == Op.PUPPET) state.setData(TINT, ARGB.opaque(Element.MANA.color));
        Look look = body.getAttached(Afflictions.LOOK);
        if (look == Look.FROZEN) state.setData(TINT, 0xFF9CCBFF);
        if (look == Look.BLAZING) {
            state.setData(TINT, 0xFFFFB060);
            state.displayFireAnimation = true;
        }
    }

    /** 본인의 시야에 덧씌우는 색 */
    private static void clouded(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        Look look = client.player == null ? null : client.player.getAttached(Afflictions.LOOK);
        int veil = look == Look.BANISHED ? 0x90101430 : look == Look.FROZEN ? 0x50CFE8FF : 0;
        if (veil != 0) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), veil);
    }

    // ---- 월드에 그리기 ----

    static void submit(LevelSubmitContext context, ClientLevel level, float partialTick) {
        CameraRenderState camera = context.levelState().cameraRenderState;
        for (LivingEntity body : LOOKED) {
            Look look = body.getAttached(Afflictions.LOOK);
            if (Chant.isOwnView(body)) continue;
            Vec3 at = body.getPosition(partialTick).subtract(camera.pos);
            if (look == Look.FROZEN) {
                SpellEffects.submitLight(context, 0, SpellEffects.LIGHT, (pose, out) -> block(pose, out, at, body.getBbWidth() / 2 + 0.15f, body.getBbHeight() + 0.15f));
            } else if (look == Look.ROOTED || look == Look.CHAINED) {
                int light = LightCoordsUtil.getLightCoords(level, BlockPos.containing(body.position().add(0, 0.5, 0)));
                context.submitNodeCollector().submitCustomGeometry(context.poseStack(), SpellEffects.SOLID,
                        (pose, out) -> bonds(pose, out, at, body.getBbWidth() / 2 + 0.1f, body.getBbHeight(), look == Look.CHAINED, light));
            }
        }
        for (AbstractClientPlayer player : level.players()) {
            List<Veil> veils = player.getAttached(BarrierSystem.VEILS);
            if (veils == null) continue;
            submitVeils(context, camera, player, player, veils, partialTick);
            for (LivingEntity mirage : mirages(player)) submitVeils(context, camera, player, mirage, veils, partialTick);
        }
    }

    /** 몸을 가둔 얼음덩이 */
    private static void block(PoseStack.Pose pose, VertexConsumer out, Vec3 at, float half, float height) {
        Shape.box(pose, out, (float) at.x, (float) at.y + height / 2, (float) at.z, new Vector3f(half, 0, 0), new Vector3f(0, height / 2, 0), new Vector3f(0, 0, half),
                Cell.ICE, SpellEffects.drawnTwice(ARGB.color(0.75f, Element.ICE.color)), 0.35f);
    }

    /** 땅에서 솟아 몸을 묶은 뿌리나 사슬 */
    private static void bonds(PoseStack.Pose pose, VertexConsumer out, Vec3 at, float half, float height, boolean chained, int light) {
        float up = chained ? height * 0.5f : Math.min(0.6f, height * 0.4f);
        int argb = ARGB.opaque(chained ? Element.ICE.color : Element.NATURE.color);
        float width = Math.max(half, up * 0.7f);
        for (int i = 0; i < 4; i++) {
            float angle = Mth.HALF_PI * i + Mth.PI / 4;
            float nx = Mth.sin(angle), nz = Mth.cos(angle);
            // 위로 갈수록 몸에 감기도록 기울인다.
            SpellEffects.quad(pose, out, (float) at.x + nx * half * 0.9f, (float) at.y + up, (float) at.z + nz * half * 0.9f,
                    nz * width, 0, -nx * width, -nx * half * 0.3f, up, -nz * half * 0.3f, chained ? Cell.CHAIN : Cell.ROOT, argb, light);
        }
    }

    /** body는 막을 그릴 몸이다. 분신이면 본체의 막을 그 몸에 옮겨 그린다. */
    private static void submitVeils(LevelSubmitContext context, CameraRenderState camera, AbstractClientPlayer owner, LivingEntity body, List<Veil> veils, float partialTick) {
        Vec3 feet = body.getPosition(partialTick).subtract(camera.pos);
        Vec3 middle = feet.add(0, body.getBbHeight() / 2, 0);
        Vec3 ahead = Vec3.directionFromRotation(0, body.getViewYRot(partialTick));
        float clear = Chant.isOwnView(body) ? 0.4f : 0.85f;
        float time = owner.level().getGameTime() % Shape.CYCLE + partialTick;
        for (Veil veil : veils) {
            int color = veil.op() == Op.ORB ? Element.ICE.color : Element.MANA.color;
            float worn = 0.35f + 0.65f * veil.whole();
            float strength = clear * worn;
            SpellEffects.submitLight(context, 0, SpellEffects.LIGHT, (pose, out) -> {
                switch (veil.op()) {
                    case Op.MIRROR, Op.ORB -> Shape.sphere(pose, out, (float) middle.x, (float) middle.y, (float) middle.z, veil.half(), time, ARGB.color(strength, color));
                    case Op.WALL -> plate(pose, out, veil.center().subtract(camera.pos).add(body.position()).subtract(owner.position()), veil.normal(), veil, color, 0.85f * worn);
                    default -> plate(pose, out, feet.add(ahead.scale(BarrierSystem.PLATE_DISTANCE)).add(0, veil.height() / 2 - 0.3, 0), ahead, veil, color, strength);
                }
            });
        }
    }

    /** 육각형 무늬를 이어 붙인 판. 빛은 앞면만 그려지므로 양쪽에서 보이게 앞뒤를 모두 그린다. */
    private static void plate(PoseStack.Pose pose, VertexConsumer out, Vec3 center, Vec3 normal, Veil veil, int rgb, float strength) {
        float height = veil.height();
        int columns = Math.max(1, Math.round(veil.half() * 2 / 1.1f));
        int rows = Math.max(1, Math.round(height / 1.1f));
        float w = veil.half() / columns, h = height / 2 / rows;
        int argb = SpellEffects.drawnTwice(ARGB.color(strength, rgb));
        for (int i = 0; i < columns; i++) {
            for (int j = 0; j < rows; j++) {
                float side = (2 * i + 1 - columns) * w;
                for (int face = -1; face <= 1; face += 2) {
                    SpellEffects.quad(pose, out, (float) (center.x - normal.z * side), (float) center.y + (2 * j + 1 - rows) * h, (float) (center.z + normal.x * side),
                            (float) normal.z * w * face, 0, (float) -normal.x * w * face, 0, h, 0, Cell.PLATE, argb, LightCoordsUtil.FULL_BRIGHT);
                }
            }
        }
    }
}
