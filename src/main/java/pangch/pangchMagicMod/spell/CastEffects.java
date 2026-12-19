package pangch.pangchMagicMod.spell;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.vitals.Vitals;
import pangch.pangchMagicMod.vitals.VitalsSystem;

import java.util.List;
import java.util.function.Predicate;

/** 연산이 마인크래프트 월드에 작용하는 경계 */
final class CastEffects {

    /** bypasses_cooldown 태그가 있다. 없으면 이어지는 피해가 피격 후 무적에 막혀 비용만 들고 사라진다. */
    private static final ResourceKey<DamageType> SPELL = ResourceKey.create(Registries.DAMAGE_TYPE, PangchMagicMod.id("spell"));
    private static final int MAX_FLIGHT_TICKS = 100;
    /** 이펙트가 보이는 거리 */
    private static final double EFFECT_RANGE = 64;
    private static final float PROJECTILE_RADIUS = 0.1f;
    /** 자동 조준은 시야 중심에서 20도 안쪽만 잡는다. */
    private static final double AIM_CONE = Math.cos(Math.toRadians(20));
    private static final Predicate<Entity> TARGETABLE =
            entity -> entity instanceof LivingEntity && entity.isAlive() && entity.isPickable() && !entity.isSpectator();

    /** 주변 사람은 머리 위의 글자로, 시전자는 화면 아래의 글자로 구절을 본다. */
    static void speak(Casts c, int id) {
        showCircle(c, id);
        Component phrase = Growth.of(c.caster[id]).phrase(c.chant[id][c.phrase[id]]);
        c.caster[id].sendOverlayMessage(phrase);
        boolean first = c.bubble[id] == null;
        if (first) {
            c.bubble[id] = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, c.level[id]) {
                /** 영창 중에 서버가 꺼져도 월드에 글자가 남지 않게 한다. */
                @Override
                public boolean shouldBeSaved() {
                    return false;
                }
            };
            c.bubble[id].setBillboardConstraints(Display.BillboardConstraints.CENTER);
            c.bubble[id].setPosRotInterpolationDuration(2);
            // 기본값은 밝은 하늘이나 어두운 동굴에서 읽기 어렵다.
            c.bubble[id].setBrightnessOverride(Brightness.FULL_BRIGHT);
            c.bubble[id].setBackgroundColor(0xB0000000);
            moveBubble(c, id);
        }
        c.bubble[id].setText(phrase);
        if (first) c.level[id].addFreshEntity(c.bubble[id]);
    }

    static void showCircle(Casts c, int id) {
        c.caster[id].setAttached(PlayerCasts.CIRCLE, new CastCircle(List.of(c.chant[id]), c.phrase[id], c.level[id].getGameTime()));
    }

    private static void sendEffect(ServerLevel level, byte op, double power, Vec3 from, Vec3 to) {
        EffectPayload payload = new EffectPayload(op, (float) power, from, to);
        for (ServerPlayer player : PlayerLookup.around(level, to, EFFECT_RANGE)) ServerPlayNetworking.send(player, payload);
    }

    /** 이름표와 겹치지 않게 그 위에 띄운다. 서버에서는 플레이어에 태울 수 없어 직접 옮긴다. */
    static void moveBubble(Casts c, int id) {
        ServerPlayer caster = c.caster[id];
        c.bubble[id].setPos(caster.getX(), caster.getY() + caster.getBbHeight() + 0.8, caster.getZ());
    }

    static void tellInterrupted(ServerPlayer caster) {
        caster.sendOverlayMessage(Component.translatable("message.pangch-magic-mod.cast_interrupted"));
    }

    /** 성장 배율 (임시 값). 싸우는 중이면 3배, 체력이나 마나가 바닥나 목숨이 위태로우면 5배다. */
    static double danger(ServerPlayer caster, Vitals vitals, int vitalsId) {
        if (caster.getHealth() <= caster.getMaxHealth() * 0.3 || vitals.mana[vitalsId] <= VitalsSystem.maxMana(vitals, vitalsId) * 0.1) return 5;
        // 나를 때린 상대는 5초가 지나면 게임이 지우지만, 내가 때린 상대는 시각을 직접 확인해야 한다.
        LivingEntity attacker = caster.getLastHurtByMob();
        LivingEntity victim = caster.getLastHurtMob();
        boolean fighting = attacker != null && attacker != caster
                || (victim instanceof Enemy || victim instanceof Player) && caster.tickCount - caster.getLastHurtMobTimestamp() < 100;
        return fighting ? 3 : 1;
    }

    static void tellFizzled(ServerPlayer caster) {
        caster.sendOverlayMessage(Component.translatable("message.pangch-magic-mod.fizzled"));
    }

    static void look(Casts c, int id, double range) {
        HitResult hit = ProjectileUtil.getHitResultOnViewVector(c.caster[id], TARGETABLE, range);
        c.target[id] = hit instanceof EntityHitResult entityHit ? (LivingEntity) entityHit.getEntity() : null;
    }

    static void aim(Casts c, int id, double range) {
        ServerPlayer caster = c.caster[id];
        LivingEntity current = target(c, id);
        if (current != null && current != caster) return;

        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        LivingEntity best = null;
        double bestAlignment = AIM_CONE;
        for (LivingEntity entity : c.level[id].getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range), TARGETABLE)) {
            if (entity == caster) continue;
            double alignment = entity.getBoundingBox().getCenter().subtract(eye).normalize().dot(look);
            if (alignment > bestAlignment && caster.hasLineOfSight(entity)) {
                best = entity;
                bestAlignment = alignment;
            }
        }
        c.target[id] = best;
    }

    static void shoot(Casts c, int id, double blocksPerSecond) {
        ServerPlayer caster = c.caster[id];
        LivingEntity target = target(c, id);
        Vec3 from = caster.getEyePosition();
        Vec3 velocity = (target == null || target == caster
                ? caster.getLookAngle()
                : target.getBoundingBox().getCenter().subtract(from).normalize()).scale(blocksPerSecond / 20);
        c.x[id] = from.x;
        c.y[id] = from.y;
        c.z[id] = from.z;
        c.vx[id] = velocity.x;
        c.vy[id] = velocity.y;
        c.vz[id] = velocity.z;
        c.flightTicks[id] = MAX_FLIGHT_TICKS;
    }

    /** 투사체를 한 틱 움직인다. 맞으면 true이고, 맞거나 빗나가면 flightTicks가 0이 된다. */
    static boolean fly(Casts c, int id) {
        ServerLevel level = c.level[id];
        Vec3 from = new Vec3(c.x[id], c.y[id], c.z[id]);
        Vec3 to = from.add(c.vx[id], c.vy[id], c.vz[id]);
        c.flightTicks[id]--;
        // 로드되지 않은 청크로 나가면 멈춘다. 그대로 검사하면 청크를 강제로 불러온다.
        if (!level.hasChunksAt(BlockPos.containing(from), BlockPos.containing(to))) {
            c.flightTicks[id] = 0;
            return false;
        }

        BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c.caster[id]));
        boolean blocked = block.getType() != HitResult.Type.MISS;
        if (blocked) to = block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, c.caster[id], from, to,
                new AABB(from, to).inflate(1), TARGETABLE, PROJECTILE_RADIUS);
        if (hit != null) c.target[id] = (LivingEntity) hit.getEntity();
        if (hit != null || blocked) c.flightTicks[id] = 0;
        c.x[id] = to.x;
        c.y[id] = to.y;
        c.z[id] = to.z;
        sendEffect(level, Op.SHOOT, 1, from, to);
        return hit != null;
    }

    static void damage(Casts c, int id, double amount) {
        LivingEntity target = target(c, id);
        if (target == null) return;
        ServerPlayer caster = c.caster[id];
        ServerLevel level = c.level[id];
        Vec3 center = target.getBoundingBox().getCenter();
        if (target.hurtServer(level, new DamageSource(
                level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(SPELL), caster, caster), (float) amount)) {
            sendEffect(level, Op.DAMAGE, amount, center, center);
            // 화살처럼 시전자가 때린 것으로 남긴다. 전투 중인지 판단할 때 쓴다.
            if (target != caster) caster.setLastHurtMob(target);
        }
    }

    /** 세기가 음수면 끌어당긴다. */
    static void push(Casts c, int id, double strength) {
        LivingEntity target = target(c, id);
        ServerPlayer caster = c.caster[id];
        // 피해와 달리 밀기는 게임이 PvP 설정과 팀을 검사해 주지 않는다.
        if (target == null || target != caster && target instanceof Player player && !caster.canHarmPlayer(player)) return;
        Vec3 direction = target == caster
                ? caster.getLookAngle()
                : target.getBoundingBox().getCenter().subtract(caster.getBoundingBox().getCenter()).normalize();
        target.push(direction.scale(strength));
        target.syncVelocity = true;
    }

    static LivingEntity target(Casts c, int id) {
        LivingEntity target = c.target[id];
        return target != null && target.isAlive() && target.level() == c.level[id] ? target : null;
    }
}
