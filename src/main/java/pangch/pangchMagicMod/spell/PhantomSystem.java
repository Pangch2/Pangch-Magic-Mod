package pangch.pangchMagicMod.spell;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityProcessor;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import pangch.pangchMagicMod.PangchMagicMod;

/** 마나로 만든 사람을 만들고 움직인다. 몸은 마네킹이라서 본체와 모습이 같다. */
public final class PhantomSystem {

    public static final AttachmentType<Phantom> PHANTOM = AttachmentRegistry.create(PangchMagicMod.id("phantom"),
            builder -> builder.syncWith(Phantom.CODEC, AttachmentSyncPredicate.all()));
    /** 서버가 갑자기 꺼져 월드에 저장된 것을 다시 불러올 때 알아보고 버린다. */
    static final String TAG = "pangch-magic-mod.phantom";

    private static final int MIRAGE_TICKS = 30 * 20;
    private static final double WALK_SPEED = 0.22;
    private static final double JUMP_SPEED = 0.42;
    /** 분신이 적을 알아보는 거리 */
    private static final double SIGHT = 24;
    private static final double REACH = 2.8;
    private static final int HIT_TICKS = 13;
    private static final int SPELL_TICKS = 30;

    static void init() {
        ServerEntityEvents.ALLOW_LOAD.register((entity, level, reason, newChunk) -> reason != EntitySpawnReason.LOAD || !entity.entityTags().contains(TAG));
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            Phantom phantom = entity.getAttached(PHANTOM);
            if (phantom == null || phantom.op() != Op.PUPPET || phantom.owner() != player.getId()) return InteractionResult.PASS;
            if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer owner) command(PlayerCasts.PHANTOMS, owner, entity);
            return InteractionResult.SUCCESS;
        });
    }

    static boolean isOwnedBy(Entity entity, Entity owner) {
        Phantom phantom = entity.getAttached(PHANTOM);
        return phantom != null && phantom.owner() == owner.getId();
    }

    static boolean hasMirages(Entity owner) {
        Phantoms p = PlayerCasts.PHANTOMS;
        for (int id = 0; id < p.body.length; id++) if (p.owner[id] == owner && p.op[id] == Op.MIRAGE) return true;
        return false;
    }

    // ---- 만들기 ----

    /** 본체를 둘러싸고 고르게 퍼진 자리마다 분신을 세운다. 설 수 없는 자리는 건너뛴다. */
    static void mirage(Phantoms p, ServerPlayer owner, int count) {
        // 겹쳐 쓰면 앞의 분신과 바뀐다.
        for (int id = 0; id < p.body.length; id++) if (p.owner[id] == owner && p.op[id] == Op.MIRAGE) vanish(p, id);
        float goldenAngle = Mth.PI * (3 - Mth.sqrt(5));
        for (int i = 1; i <= count; i++) {
            double distance = 1.3 * Math.sqrt(i) + 0.7;
            Vec3 at = owner.position().add(Math.cos(goldenAngle * i) * distance, 0, Math.sin(goldenAngle * i) * distance);
            spawn(p, owner, Op.MIRAGE, CastAim.ground(owner.level(), at), MIRAGE_TICKS);
        }
    }

    static void summon(Phantoms p, ServerPlayer owner, byte op, double seconds) {
        Vec3 look = CastAim.flatLook(owner);
        Vec3 side = owner.position().add(-look.z * 1.5, 0, look.x * 1.5);
        Vec3 at = CastAim.ground(owner.level(), side);
        if (!spawn(p, owner, op, at, CastEffects.ticks(seconds))) spawn(p, owner, op, owner.position(), CastEffects.ticks(seconds));
    }

    private static boolean spawn(Phantoms p, ServerPlayer owner, byte op, Vec3 at, int ticks) {
        ServerLevel level = owner.level();
        if (!level.hasChunkAt(BlockPos.containing(at)) || !level.noCollision(owner, owner.getBoundingBox().move(at.subtract(owner.position())))) return false;
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("hide_description", true);
        // 시킴을 받는 사람은 누구의 모습도 아니다.
        if (op != Op.PUPPET) tag.store("profile", ResolvableProfile.CODEC, ResolvableProfile.createResolved(owner.getGameProfile()));
        if (!(EntityType.loadEntityRecursive(EntityTypes.MANNEQUIN, tag, level, EntitySpawnReason.TRIGGERED, EntityProcessor.NOP) instanceof Mannequin body)) return false;

        body.snapTo(at.x, at.y, at.z, owner.getYRot(), owner.getXRot());
        body.setYHeadRot(owner.getYHeadRot());
        body.addTag(TAG);
        body.setAttached(PHANTOM, new Phantom(op, owner.getId()));
        if (op != Op.PUPPET) {
            body.setCustomName(owner.getDisplayName());
            body.setCustomNameVisible(true);
            body.setMainArm(owner.getMainArm());
            copyEquipment(owner, body);
        }
        if (!level.addFreshEntity(body)) return false;
        p.add(body, op, owner, ticks);
        if (op != Op.MIRAGE) show(body, op);
        return true;
    }

    private static void copyEquipment(ServerPlayer owner, Mannequin body) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            ItemStack worn = owner.getItemBySlot(slot);
            if (!ItemStack.matches(worn, body.getItemBySlot(slot))) body.setItemSlot(slot, worn.copy());
        }
    }

    private static void show(Mannequin body, byte op) {
        Vec3 center = CastAim.center(body);
        CastEffects.send((ServerLevel) body.level(), op, op == Op.PUPPET ? Element.MANA : Element.ICE, 1, center, center, body);
    }

    // ---- 움직이기 ----

    static void tick(Phantoms p) {
        for (int id = 0; id < p.body.length; id++) {
            Mannequin body = p.body[id];
            if (body == null) continue;
            ServerPlayer owner = p.owner[id];
            if (--p.ticks[id] <= 0 || body.isRemoved() || body.isDeadOrDying() || owner.isRemoved() || owner.isDeadOrDying() || owner.level() != body.level()) {
                vanish(p, id);
                continue;
            }
            if (p.cooldown[id] > 0) p.cooldown[id]--;
            switch (p.op[id]) {
                case Op.MIRAGE -> mimic(owner, body);
                case Op.TWIN -> fight(p, id);
                default -> {
                    if (p.staying[id]) stop(body);
                    else follow(owner, body);
                }
            }
        }
    }

    /** 본체의 몸짓을 그대로 따라 한다. */
    private static void mimic(ServerPlayer owner, Mannequin body) {
        Vec3 moved = owner.getKnownMovement();
        boolean jump = moved.y > 0.2 && body.onGround();
        body.setDeltaMovement(moved.x, jump ? JUMP_SPEED : body.getDeltaMovement().y, moved.z);
        body.setYRot(owner.getYRot());
        body.setXRot(owner.getXRot());
        body.setYHeadRot(owner.getYHeadRot());
        if (body.getPose() != owner.getPose()) body.setPose(owner.getPose());
        body.setSprinting(owner.isSprinting());
        if (owner.isSwinging() && !body.isSwinging()) swing(body);
        copyEquipment(owner, body);
    }

    private static void fight(Phantoms p, int id) {
        ServerPlayer owner = p.owner[id];
        Mannequin body = p.body[id];
        LivingEntity enemy = enemy(owner, body);
        if (enemy == null) {
            follow(owner, body);
            return;
        }
        face(body, enemy.getEyePosition());
        double distance = body.distanceTo(enemy);
        if (distance > REACH) walk(body, CastAim.center(enemy));
        else stop(body);
        if (p.cooldown[id] > 0) return;
        if (distance <= REACH) {
            swing(body);
            enemy.hurtServer(owner.level(), body.damageSources().mobAttack(body), (float) owner.getAttributeValue(Attributes.ATTACK_DAMAGE));
            p.cooldown[id] = HIT_TICKS;
        } else if (body.hasLineOfSight(enemy)) {
            swing(body);
            PlayerCasts.castAs(body, owner, TWIN_SPELLS[body.getRandom().nextInt(TWIN_SPELLS.length)].spell());
            p.cooldown[id] = SPELL_TICKS;
        }
    }

    private static final Magic[] TWIN_SPELLS = {Magic.ICE_BOLT, Magic.COLD_SHOT, Magic.TREMOUR};

    /** 본체가 때렸거나 본체를 때린 상대를 먼저 노리고, 없으면 가까운 몬스터를 노린다. */
    private static @Nullable LivingEntity enemy(ServerPlayer owner, Mannequin body) {
        if (isEnemy(owner, body, owner.getLastHurtMob())) return owner.getLastHurtMob();
        if (isEnemy(owner, body, owner.getLastHurtByMob())) return owner.getLastHurtByMob();
        LivingEntity nearest = null;
        for (LivingEntity entity : body.level().getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(SIGHT), entity -> entity instanceof Enemy)) {
            if (isEnemy(owner, body, entity) && body.hasLineOfSight(entity) && (nearest == null || body.distanceToSqr(entity) < body.distanceToSqr(nearest))) nearest = entity;
        }
        return nearest;
    }

    private static boolean isEnemy(ServerPlayer owner, Mannequin body, @Nullable LivingEntity entity) {
        return entity != null && entity != owner && entity.isAlive() && entity.level() == body.level() && body.distanceTo(entity) <= SIGHT
                && !isOwnedBy(entity, owner) && !entity.hasEffect(Afflictions.BANISHED) && CastEffects.mayAffect(owner, entity);
    }

    private static void follow(ServerPlayer owner, Mannequin body) {
        double distance = body.distanceTo(owner);
        if (distance > SIGHT) body.teleportTo(owner.getX(), owner.getY(), owner.getZ());
        face(body, owner.getEyePosition());
        if (distance > 3) walk(body, CastAim.center(owner));
        else stop(body);
    }

    private static void swing(Mannequin body) {
        body.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
    }

    private static void stop(Mannequin body) {
        body.setDeltaMovement(0, body.getDeltaMovement().y, 0);
    }

    /** shortcut: 길을 찾지 않고 곧장 걷다가 막히면 뛴다, 분신이 지형에 자주 걸리면 길 찾기를 쓴다 */
    private static void walk(Mannequin body, Vec3 to) {
        if (Afflictions.isHeld(body) || body.hasEffect(Afflictions.ROOTED)) return;
        Vec3 direction = new Vec3(to.x - body.getX(), 0, to.z - body.getZ()).normalize().scale(WALK_SPEED);
        boolean jump = body.horizontalCollision && body.onGround();
        body.setDeltaMovement(direction.x, jump || body.isInWater() ? JUMP_SPEED / (jump ? 1 : 4) : body.getDeltaMovement().y, direction.z);
    }

    private static void face(Mannequin body, Vec3 at) {
        Vec3 toward = at.subtract(body.getEyePosition());
        float yaw = (float) Math.toDegrees(Mth.atan2(toward.z, toward.x)) - 90;
        body.setYRot(yaw);
        body.setYHeadRot(yaw);
        body.setXRot((float) -Math.toDegrees(Mth.atan2(toward.y, toward.horizontalDistance())));
    }

    private static void command(Phantoms p, ServerPlayer owner, Entity body) {
        for (int id = 0; id < p.body.length; id++) {
            if (p.body[id] != body) continue;
            p.staying[id] = !p.staying[id];
            CastEffects.tell(owner, p.staying[id] ? "puppet_stays" : "puppet_follows");
        }
    }

    // ---- 사라지기 ----

    /** 몸이 있는 것은 얼음 분신뿐이다. 나머지는 건드리면 흩어진다. 피해를 받지 않았으면 true */
    static boolean scatter(Phantoms p, LivingEntity entity) {
        Phantom phantom = entity.getAttached(PHANTOM);
        if (phantom == null || phantom.op() == Op.TWIN) return false;
        for (int id = 0; id < p.body.length; id++) if (p.body[id] == entity) vanish(p, id);
        return true;
    }

    static void vanish(Phantoms p, int id) {
        Mannequin body = p.body[id];
        p.release(id);
        if (body.isRemoved()) return;
        show(body, p.op[id]);
        body.discard();
    }
}
