package pangch.pangchMagicMod.spell;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** 몸이나 시야를 다른 곳으로 옮기는 연산의 경계 */
final class CastMoves {

    private static final double EYE_HEIGHT = 24;

    /** 벽을 넘지 않고 앞뒤로 순간이동한다. */
    static void blink(Casts c, int id, double distance, boolean back) {
        ServerPlayer caster = c.caster[id];
        ServerLevel level = c.level[id];
        Vec3 direction = back ? CastAim.flatLook(caster).reverse() : caster.getLookAngle();
        Vec3 eye = caster.getEyePosition();
        double open = level.clip(new ClipContext(eye, eye.add(direction.scale(distance)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster))
                .getLocation().distanceTo(eye);
        Vec3 from = caster.position();
        for (double d = open; d > 0.5; d -= 0.25) {
            Vec3 at = from.add(direction.scale(d));
            if (!level.noCollision(caster, caster.getBoundingBox().move(at.subtract(from)))) continue;
            if (go(c, id, caster, level, at)) caster.resetFallDistance();
            return;
        }
    }

    /** 무리는 서로 떨어진 간격을 지키며 함께 옮겨 간다. */
    static void warp(Casts c, int id, double distance) {
        CastEffects.dropBosses(c, id);
        ServerPlayer caster = c.caster[id];
        GlobalPos written = c.destination[id];
        ServerLevel level = written == null ? c.level[id] : c.level[id].getServer().getLevel(written.dimension());
        if (level == null) {
            CastEffects.tell(caster, "lost_destination");
            return;
        }
        Vec3 center = caster.position();
        Vec3 to = written == null ? center.add(CastAim.flatLook(caster).scale(distance)) : Vec3.atBottomCenterOf(written.pos());
        for (LivingEntity target : c.targets[id]) {
            if (!CastAim.isPresent(c, id, target) || !CastEffects.mayAffect(caster, target)) continue;
            Vec3 apart = written != null && target == caster ? Vec3.ZERO : target.position().subtract(center);
            go(c, id, target, level, stand(level, target, level.getWorldBorder().clampVec3ToBound(to.add(apart.x, 0, apart.z)), written != null));
        }
    }

    static void send(Casts c, int id, double range) {
        CastEffects.dropBosses(c, id);
        ServerPlayer caster = c.caster[id];
        Vec3 to = caster.pick(range, 1, false).getLocation();
        for (LivingEntity target : c.targets[id]) {
            if (CastAim.isPresent(c, id, target) && CastEffects.mayAffect(caster, target)) go(c, id, target, c.level[id], stand(c.level[id], target, to, true));
        }
    }

    /**
     * 몸이 들어갈 수 있는 자리. near면 그 높이에서, 아니면 땅 위에서 찾는다.
     * shortcut: 아직 만들어지지 않은 청크면 서버가 만들 때까지 멈춘다, 먼 순간이동으로 서버가 끊기면 청크를 미리 요청하고 기다린다
     */
    private static Vec3 stand(ServerLevel level, LivingEntity entity, Vec3 at, boolean near) {
        level.getChunkAt(BlockPos.containing(at));
        boolean surface = !near && !level.dimensionType().hasCeiling();
        double y = surface ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z)) : at.y;
        // 천장이 있는 차원에서는 지금 높이에서 위아래로 빈 곳을 찾는다.
        for (int i = 0; i < 128; i++) {
            Vec3 spot = new Vec3(at.x, y + (i % 2 == 0 ? i / 2 : -(i + 1) / 2), at.z);
            BlockPos below = BlockPos.containing(spot).below();
            if (!level.isInsideBuildHeight(below.getY())) continue;
            if (level.noCollision(entity, entity.getDimensions(entity.getPose()).makeBoundingBox(spot))
                    && (near || !level.getBlockState(below).getCollisionShape(level, below).isEmpty() || !level.getFluidState(below).isEmpty())) return spot;
        }
        return new Vec3(at.x, y, at.z);
    }

    private static boolean go(Casts c, int id, LivingEntity entity, ServerLevel level, Vec3 to) {
        if (entity.is(ConventionalEntityTypeTags.TELEPORTING_NOT_SUPPORTED)) return false;
        Vec3 up = new Vec3(0, entity.getBbHeight() / 2, 0);
        Vec3 from = entity.position();
        entity.stopRiding();
        if (level == entity.level()) entity.teleportTo(to.x, to.y, to.z);
        else if (!entity.teleportTo(level, to.x, to.y, to.z, Set.of(), entity.getYRot(), entity.getXRot(), true)) return false;
        // 떠난 자리와 도착한 자리에 모두 흔적이 남는다.
        CastEffects.send(c, id, Op.BLINK, 1, from.add(up), from.add(up));
        CastEffects.send(level, Op.BLINK, c.element[id], 1, level == c.level[id] ? from.add(up) : to.add(up), to.add(up), entity);
        return true;
    }

    /** 눈은 시전자에게 보이는 청크 안에만 띄울 수 있다. */
    static void openEye(Casts c, int id, double distance) {
        if (c.eye[id] != null) return;
        ServerPlayer caster = c.caster[id];
        ServerLevel level = c.level[id];
        double far = Math.min(distance, (level.getServer().getPlayerList().getViewDistance() - 1) * 16);
        Vec3 look = CastAim.flatLook(caster);
        Vec3 at = caster.getEyePosition().add(look.scale(far));
        if (!level.hasChunkAt(BlockPos.containing(at))) return;
        double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
        Entity eye = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
        eye.snapTo(at.x - look.x * EYE_HEIGHT, Math.max(at.y, ground) + EYE_HEIGHT, at.z - look.z * EYE_HEIGHT, caster.getYRot(), 45);
        eye.addTag(PhantomSystem.TAG);
        if (!level.addFreshEntity(eye)) return;
        c.eye[id] = eye;
        caster.connection.send(new ClientboundSetCameraPacket(eye));
    }

    static void closeEye(Casts c, int id) {
        c.caster[id].connection.send(new ClientboundSetCameraPacket(c.caster[id]));
        c.eye[id].discard();
        c.eye[id] = null;
    }
}
