package pangch.pangchMagicMod.spell;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SimpleExplosionDamageCalculator;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.vitals.Vitals;
import pangch.pangchMagicMod.vitals.VitalsSystem;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 연산이 생물과 지형에 작용하는 경계 */
final class CastEffects {

    /** bypasses_cooldown 태그가 있다. 없으면 이어지는 피해가 피격 후 무적에 막혀 비용만 들고 사라진다. */
    static final ResourceKey<DamageType> SPELL = ResourceKey.create(Registries.DAMAGE_TYPE, PangchMagicMod.id("spell"));
    /** 이펙트가 보이는 거리 */
    private static final double EFFECT_RANGE = 64;
    static final int MORPH_TICKS = 20 * 20;
    private static final int BUFF_TICKS = 30 * 20;
    private static final double SCORCH_RANGE = 2.5;
    /** 임시 값. 전기가 번지는 거리의 상한 */
    private static final double MAX_SHOCK_REACH = 8;

    /** 지금 읊는 구절을 알린다. 글자와 마법진은 각 클라이언트가 그린다. */
    static void speak(Casts c, int id, int ticks) {
        showCircle(c, id, ticks, c.lines[id][c.phrase[id]]);
    }

    static void showFinishedCircle(Casts c, int id) {
        showCircle(c, id, 0, CommonComponents.EMPTY);
    }

    private static void showCircle(Casts c, int id, int ticks, Component line) {
        c.caster[id].setAttached(PlayerCasts.CIRCLE, new CastCircle(List.of(c.chant[id]), c.phrase[id], c.level[id].getGameTime(), ticks, line));
    }

    static void send(Casts c, int id, byte op, double power, Vec3 from, Vec3 to) {
        send(c.level[id], new EffectPayload(op, c.element[id], source(c.body[id]), (float) power, from, to,
                Form.now(c, id, Form.LENGTH), Form.now(c, id, Form.WIDTH), Form.now(c, id, Form.THICKNESS), Form.now(c, id, Form.POINT)));
    }

    static void send(ServerLevel level, byte op, Element element, double power, Vec3 from, Vec3 to, LivingEntity source) {
        send(level, new EffectPayload(op, element, source(source), (float) power, from, to));
    }

    private static void send(ServerLevel level, EffectPayload payload) {
        for (ServerPlayer player : PlayerLookup.around(level, payload.to(), EFFECT_RANGE)) ServerPlayNetworking.send(player, payload);
    }

    private static int source(LivingEntity body) {
        return PhantomSystem.hasMirages(body) ? body.getId() : -1;
    }

    static void tell(ServerPlayer caster, String message) {
        caster.sendOverlayMessage(Component.translatable("message.pangch-magic-mod." + message));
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

    static void damage(Casts c, int id, double amount) {
        ServerPlayer caster = c.caster[id];
        ServerLevel level = c.level[id];
        Element element = c.element[id];
        DamageSource source = source(level, caster);
        Conditions conditions = PlayerCasts.CONDITIONS;
        double contact = Form.contact(c, id);
        LivingEntity[] targets = c.targets[id];
        List<LivingEntity> shocked = element == Element.LIGHTNING ? new ArrayList<>(List.of(targets)) : List.of();
        for (LivingEntity target : targets) {
            if (!CastAim.isPresent(c, id, target)) continue;
            // 불은 얼음을 깨지 않고 녹인다.
            if (element == Element.FIRE) ReactionSystem.thaw(conditions, target);
            float dealt = ReactionSystem.strengthen(conditions, element, target, (float) (amount * c.force[id]));
            if (!hurt(level, source, element, caster, target, dealt, dealt * contact)) continue;
            if (element == Element.LIGHTNING) conduct(c, id, target, dealt, shocked);
            // 자신이 감전되어 마법이 끊길 수 있다.
            if (c.spell[id] == null) return;
        }
    }

    /** 피해를 입히고 속성의 성질을 남긴다. 막혔으면 false */
    private static boolean hurt(ServerLevel level, DamageSource source, Element element, ServerPlayer caster, LivingEntity target, float dealt, double touched) {
        Vec3 center = CastAim.center(target);
        if (!target.hurtServer(level, source, dealt)) return false;
        send(level, Op.DAMAGE, element, dealt, center, center, caster);
        // 화살처럼 시전자가 때린 것으로 남긴다. 전투 중인지 판단할 때 쓴다.
        if (target != caster) caster.setLastHurtMob(target);
        if (target.isAlive()) ReactionSystem.touch(PlayerCasts.CONDITIONS, element, caster, target, touched);
        return true;
    }

    /** 전기가 잘 통하는 몸에서 가까운 다른 몸으로 번진다. 세기에 비례해 멀리 가고, 시전자도 감전된다. 이미 맞은 생물은 다시 맞지 않는다. */
    private static void conduct(Casts c, int id, LivingEntity from, float dealt, List<LivingEntity> shocked) {
        TerrainSystem.conduct(c, id, from.blockPosition(), dealt, shocked);
        Conditions conditions = PlayerCasts.CONDITIONS;
        if (c.spell[id] == null || !ReactionSystem.conducts(conditions, from)) return;
        ServerPlayer caster = c.caster[id];
        ServerLevel level = c.level[id];
        double reach = Math.min(MAX_SHOCK_REACH, 1 + dealt * 0.5);
        Vec3 at = CastAim.center(from);
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(reach))) {
            if (shocked.contains(near) || !CastAim.isPresent(c, id, near) || near != caster && PhantomSystem.isOwnedBy(near, caster)
                    || !ReactionSystem.conducts(conditions, near)) continue;
            shocked.add(near);
            send(level, EffectPayload.ARC, Element.LIGHTNING, dealt, at, CastAim.center(near), caster);
            shock(c, id, near, dealt / 2);
            if (c.spell[id] == null) return;
        }
    }

    /** 번진 전기에 맞는다. */
    static void shock(Casts c, int id, LivingEntity target, float dealt) {
        hurt(c.level[id], source(c.level[id], c.caster[id]), Element.LIGHTNING, c.caster[id], target, dealt, dealt);
    }

    static DamageSource source(ServerLevel level, @Nullable Entity attacker) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(SPELL), attacker, attacker);
    }

    /** 세기가 음수면 끌어당긴다. */
    static void push(Casts c, int id, double strength) {
        ServerPlayer caster = c.caster[id];
        for (LivingEntity target : c.targets[id]) {
            if (!CastAim.isPresent(c, id, target)) continue;
            Vec3 direction = target == caster ? caster.getLookAngle() : CastAim.center(target).subtract(CastAim.center(caster)).normalize();
            move(caster, target, direction.scale(strength));
        }
    }

    static void lift(Casts c, int id, double strength) {
        for (LivingEntity target : c.targets[id]) if (CastAim.isPresent(c, id, target)) move(c.caster[id], target, new Vec3(0, strength, 0));
    }

    static void gather(Casts c, int id, double strength) {
        Vec3 to = new Vec3(c.x[id], c.y[id], c.z[id]);
        for (LivingEntity target : c.targets[id]) {
            if (!CastAim.isPresent(c, id, target)) continue;
            // 땅에서는 마찰로 곧 멈추므로 살짝 띄워서 당긴다.
            move(c.caster[id], target, to.subtract(CastAim.center(target)).scale(0.12 * strength).add(0, 0.35, 0));
        }
    }

    static void move(ServerPlayer caster, LivingEntity target, Vec3 velocity) {
        if (!mayAffect(caster, target)) return;
        target.push(velocity);
        target.syncVelocity = true;
    }

    /** 피해와 달리 나머지 효과는 게임이 PvP 설정과 팀을 검사해 주지 않는다. */
    static boolean mayAffect(LivingEntity caster, LivingEntity target) {
        return target == caster || !(target instanceof Player victim) || !(caster instanceof Player player) || player.canHarmPlayer(victim);
    }

    // ---- 상태 ----

    /** 상태를 남길 수 있는 상대인지. 크리에이티브인 남에게는 남기지 않는다. */
    static boolean mayAfflict(LivingEntity caster, LivingEntity target) {
        return mayAffect(caster, target) && (target == caster || !(target instanceof Player player) || !player.isCreative());
    }

    static void afflict(ServerPlayer caster, LivingEntity target, Holder<MobEffect> effect, int ticks, int level) {
        if (ticks <= 0 || !mayAfflict(caster, target)) return;
        target.addEffect(new MobEffectInstance(effect, ticks, level, false, false, true), caster);
        if (target instanceof ServerPlayer player && Afflictions.isHelpless(player)) PlayerCasts.cancel(player);
    }

    private static void afflictAll(Casts c, int id, byte op, Holder<MobEffect> effect, int ticks, int level) {
        for (LivingEntity target : c.targets[id]) {
            if (!CastAim.isPresent(c, id, target)) continue;
            afflict(c.caster[id], target, effect, (int) (ticks * ReactionSystem.susceptibility(PlayerCasts.CONDITIONS, op, c.element[id], target)), level);
            // 상태를 거는 도중에 시전자의 마법이 끊길 수 있다.
            if (c.spell[id] == null) return;
            Vec3 center = CastAim.center(target);
            send(c, id, op, ticks, center, center);
        }
    }

    static void burn(Casts c, int id, double seconds) {
        for (LivingEntity target : c.targets[id]) {
            if (CastAim.isPresent(c, id, target) && mayAfflict(c.caster[id], target)) ReactionSystem.heat(PlayerCasts.CONDITIONS, c.caster[id], target, ReactionSystem.LIMIT, seconds);
        }
    }

    static void freeze(Casts c, int id, double seconds) {
        for (LivingEntity target : c.targets[id]) if (CastAim.isPresent(c, id, target)) ReactionSystem.douse(target);
        afflictAll(c, id, Op.FREEZE, Afflictions.FROZEN, ticks(seconds), 0);
    }

    static void stun(Casts c, int id, double seconds) {
        afflictAll(c, id, Op.STUN, Afflictions.STUNNED, ticks(seconds), 0);
    }

    static void root(Casts c, int id, double seconds) {
        // 냉기로 묶으면 뿌리 대신 얼음 사슬로 보인다.
        afflictAll(c, id, Op.ROOT, Afflictions.ROOTED, ticks(seconds), c.element[id] == Element.ICE ? 1 : 0);
    }

    static void blind(Casts c, int id, double seconds) {
        afflictAll(c, id, Op.BLIND, MobEffects.BLINDNESS, ticks(seconds), 0);
        // 실명은 몬스터의 눈을 가리지 못하므로 쫓던 대상을 잊게 한다.
        for (LivingEntity target : c.targets[id]) if (target instanceof Mob mob) mob.setTarget(null);
    }

    static void silence(Casts c, int id, double seconds) {
        LivingEntity[] targets = c.targets[id];
        afflictAll(c, id, Op.SILENCE, Afflictions.SILENCED, ticks(seconds), 0);
        for (LivingEntity target : targets) {
            if (target instanceof ServerPlayer player && player.hasEffect(Afflictions.SILENCED)) PlayerCasts.silence(player);
        }
    }

    static void morph(Casts c, int id, int kind) {
        dropBosses(c, id);
        afflictAll(c, id, Op.MORPH, Afflictions.MORPHED, MORPH_TICKS, kind);
    }

    static void buff(Casts c, int id, int level) {
        if (level > 0) afflictAll(c, id, Op.BUFF, Afflictions.CHARGED, BUFF_TICKS, level - 1);
    }

    static void blaze(Casts c, int id, double seconds) {
        afflictAll(c, id, Op.BLAZE, Afflictions.BLAZING, ticks(seconds), 0);
    }

    static void cleanse(Casts c, int id) {
        for (LivingEntity target : c.targets[id]) {
            if (!CastAim.isPresent(c, id, target)) continue;
            target.removeEffect(Afflictions.FROZEN);
            target.removeEffect(Afflictions.ROOTED);
            target.removeEffect(MobEffects.SLOWNESS);
            target.setTicksFrozen(0);
            send(c, id, Op.CLEANSE, 1, CastAim.center(target), CastAim.center(target));
        }
    }

    /** HOLD로 신호를 기다리는 동안 힘이 머무는 자리를 보여 준다. 대상이 없으면 손에 쥔 창이다. */
    static void showHeld(Casts c, int id) {
        if (c.eye[id] != null) return;
        LivingEntity target = CastAim.target(c, id);
        if (target != null) {
            Vec3 head = target.getEyePosition().add(0, 0.3, 0);
            send(c, id, Op.HOLD, 1, head, head);
            return;
        }
        LivingEntity body = c.body[id];
        Vec3 look = body.getLookAngle();
        Vec3 flat = CastAim.flatLook(body);
        Vec3 hand = body.getEyePosition().add(-flat.z * 0.55, -0.1, flat.x * 0.55).add(look.scale(0.3));
        send(c, id, Op.HOLD, 1, hand.subtract(look.scale(1.1)), hand.add(look.scale(1.3)));
    }

    /** 보스는 모습을 바꾸거나 다른 곳으로 보낼 수 없다. */
    static void dropBosses(Casts c, int id) {
        List<LivingEntity> rest = new ArrayList<>();
        for (LivingEntity target : c.targets[id]) if (!target.is(ConventionalEntityTypeTags.BOSSES)) rest.add(target);
        c.targets[id] = rest.toArray(LivingEntity[]::new);
    }

    /** 불덩어리가 된 몸이 10틱마다 가까운 생물을 태운다. */
    static void scorchAround(ServerLevel level, LivingEntity body) {
        body.clearFire();
        if (body.tickCount % 10 != 0) return;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(SCORCH_RANGE),
                entity -> entity != body && entity.isAlive() && !PhantomSystem.isOwnedBy(entity, body))) {
            if (!mayAffect(body, target)) continue;
            ReactionSystem.heat(PlayerCasts.CONDITIONS, body, target, ReactionSystem.LIMIT, 3);
            target.hurtServer(level, source(level, body), 2);
        }
    }

    // ---- 시간을 끄는 연산 ----

    /** 추방을 한 틱 이어 간다. 대상이 움직일수록 남은 시간이 빨리 준다. 끝났으면 false */
    static boolean banish(Casts c, int id) {
        LivingEntity target = CastAim.target(c, id);
        if (target == null) return false;
        double moved = target.position().distanceTo(new Vec3(c.x[id], c.y[id], c.z[id]));
        CastAim.place(c, id, target.position());
        if (c.holdTicks[id] % 10 == 0 || !target.hasEffect(Afflictions.BANISHED)) {
            afflict(c.caster[id], target, Afflictions.BANISHED, 15, 0);
            if (!target.hasEffect(Afflictions.BANISHED)) return false;
        }
        // 걷기만 해도 두 배, 달리고 뛰면 네 배까지 빨라진다.
        c.holdTicks[id] -= 1 + (int) Math.min(3, moved * 10);
        return c.holdTicks[id] > 0;
    }

    /** 대상이 한 걸음 움직일 때마다 시전자에게만 발자국을 보여 준다. 끝났으면 false */
    static boolean track(Casts c, int id) {
        LivingEntity target = CastAim.target(c, id);
        if (target == null || --c.holdTicks[id] <= 0) return false;
        Vec3 at = target.position();
        Vec3 last = new Vec3(c.x[id], c.y[id], c.z[id]);
        if (target.onGround() && at.distanceToSqr(last) > 0.8 * 0.8) {
            CastAim.place(c, id, at);
            ServerPlayNetworking.send(c.caster[id], new EffectPayload(Op.TRACK, c.element[id], -1, c.holdTicks[id], last, at));
        }
        return true;
    }

    // ---- 지형 ----

    static void strike(Casts c, int id, double radius) {
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(c.level[id], EntitySpawnReason.TRIGGERED);
        if (bolt != null) {
            bolt.setVisualOnly(true);
            bolt.snapTo(CastAim.center(c, id));
            c.level[id].addFreshEntity(bolt);
        }
        CastAim.area(c, id, Op.STRIKE, radius);
    }

    static void blast(Casts c, int id, double power) {
        ServerPlayer caster = c.caster[id];
        ServerLevel level = c.level[id];
        // 생물이 입는 피해는 DAMAGE가 맡으므로 지형만 부순다.
        level.explode(caster, null, new SimpleExplosionDamageCalculator(true, false, Optional.of(0f), Optional.empty()) {
            @Override
            public boolean shouldBlockExplode(Explosion explosion, BlockGetter blocks, BlockPos pos, BlockState state, float blockPower) {
                return mayBuild(caster, level, pos) && super.shouldBlockExplode(explosion, blocks, pos, state, blockPower);
            }
        }, CastAim.center(c, id), (float) power, c.element[id] == Element.FIRE && PlayerCasts.changesTerrain(),
                PlayerCasts.changesTerrain() ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE);
    }

    static void dry(Casts c, int id, double radius) {
        ServerPlayer caster = c.caster[id];
        ServerLevel level = c.level[id];
        Vec3 center = CastAim.center(c, id);
        send(c, id, Op.DRY, radius, center, center);
        if (!PlayerCasts.changesTerrain()) return;
        int r = (int) radius;
        BlockPos middle = BlockPos.containing(center);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (pos.distSqr(middle) > radius * radius || !level.hasChunkAt(pos) || !level.getFluidState(pos).is(FluidTags.WATER) || !mayBuild(caster, level, pos)) continue;
            BlockState state = level.getBlockState(pos);
            boolean picked = state.getBlock() instanceof BucketPickup water && !water.pickupBlock(caster, level, pos, state).isEmpty();
            if (!picked && state.getBlock() instanceof LiquidBlock) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    static boolean mayBuild(ServerPlayer caster, ServerLevel level, BlockPos pos) {
        return caster.mayBuild() && level.mayInteract(caster, pos);
    }

    static void dispel(Casts c, int id, double radius) {
        Vec3 center = CastAim.center(c, id);
        PlayerCasts.dispel(c.caster[id], c.level[id], center, radius);
        send(c, id, Op.DISPEL, radius, center, center);
    }

    static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }
}
