package pangch.pangchMagicMod.spell;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import pangch.pangchMagicMod.MagicConfig;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.vitals.PlayerVitals;

import java.util.List;
import java.util.Map;

/** 플레이어가 마법을 시전하고 멈추는 입구 */
public final class PlayerCasts {

    public static final AttachmentType<CastCircle> CIRCLE = AttachmentRegistry.create(PangchMagicMod.id("cast_circle"),
            builder -> builder.syncWith(CastCircle.CODEC, AttachmentSyncPredicate.all()));
    private static final Casts CASTS = new Casts();
    static final Barriers BARRIERS = new Barriers();
    static final Phantoms PHANTOMS = new Phantoms();
    static final Conditions CONDITIONS = new Conditions();
    private static boolean changeTerrain;
    /** 임시 값. 무영창도 잠깐 걸리게 해서 시전 키를 연타해 마법을 쏟아내지 못하게 한다. */
    static final int SILENT_TICKS = 5;

    public static void init(MagicConfig config) {
        changeTerrain = config.changeTerrain;
        Growth.init();
        Memo.init();
        Afflictions.init();
        PhantomSystem.init();
        BarrierSystem.init();
        Weapon.init();
        PayloadTypeRegistry.clientboundPlay().register(EffectPayload.TYPE, EffectPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(LearnedPayload.TYPE, LearnedPayload.CODEC);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (int id = 0; id < CASTS.spell.length; id++) CASTS.release(id);
            for (int id = 0; id < BARRIERS.ticks.length; id++) if (BARRIERS.ticks[id] > 0) BarrierSystem.drop(BARRIERS, id);
            for (int id = 0; id < PHANTOMS.body.length; id++) if (PHANTOMS.body[id] != null) PhantomSystem.vanish(PHANTOMS, id);
            while (CONDITIONS.count > 0) CONDITIONS.remove(CONDITIONS.count - 1);
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !entity.hasEffect(Afflictions.BANISHED)
                && !(source.getEntity() instanceof LivingEntity attacker && (attacker.hasEffect(Afflictions.BANISHED) || attacker.hasEffect(Afflictions.MORPHED)))
                && !(entity.hasEffect(Afflictions.BLAZING) && source.is(DamageTypeTags.IS_FIRE))
                && !BarrierSystem.blocks(BARRIERS, entity, source, amount)
                && !PhantomSystem.scatter(PHANTOMS, entity));
        // 서버와 클라이언트가 같은 판단을 하도록 양쪽에서 막는다.
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> hold(player));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> hold(player));
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> hold(player));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> hold(player));
        UseItemCallback.EVENT.register((player, level, hand) -> Afflictions.isHelpless(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            ReactionSystem.shatter(entity, source, taken);
            if (entity instanceof ServerPlayer player && taken > 0 && source.getEntity() != player) interrupt(player, true, true);
        });
    }

    /** 얼어붙거나 홀린 몸으로는 아무것도 건드릴 수 없다. */
    private static InteractionResult hold(Player player) {
        return Afflictions.isHeld(player) || Afflictions.isHelpless(player) ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    static boolean changesTerrain() {
        return changeTerrain;
    }

    private static boolean canCast(ServerPlayer player) {
        return !player.isSpectator() && !player.isDeadOrDying() && !Afflictions.isHelpless(player);
    }

    public static void cast(ServerPlayer player, Spell spell, MagicConfig config) {
        if (!canCast(player)) return;
        CASTS.start(player, spell, PlayerVitals.id(player), config.cost(spell.method()));
    }

    /** 분신이 본체의 마법을 쓴다. 마나는 분신을 만들 때 모두 치렀다. */
    static void castAs(LivingEntity body, ServerPlayer owner, Spell spell) {
        int id = CASTS.start(owner, spell, PlayerVitals.id(owner), 0);
        CASTS.scroll[id] = true;
        CASTS.body[id] = body;
    }

    /** 이름이 모두 떠오르면 스크롤이 타 없어지며 마법이 실행된다. 시작하지 못했으면 false */
    public static boolean read(ServerPlayer player, ItemStack stack, Component name, List<Rune> glyphs, Spell spell, @Nullable GlobalPos destination) {
        if (!canCast(player) || isChanting(player)) return false;
        int id = CASTS.start(player, spell, PlayerVitals.id(player), 0);
        CASTS.startScroll(id, glyphs, name, stack, destination);
        return true;
    }

    private static boolean isChanting(ServerPlayer player) {
        for (int id = 0; id < CASTS.spell.length; id++) if (CASTS.caster[id] == player && CASTS.chant[id] != null) return true;
        return false;
    }

    /** 구절을 모두 읊은 뒤에 마법이 실행된다. 한 번에 하나만 영창할 수 있다. */
    public static void chant(ServerPlayer player, ItemStack book, List<Rune> runes, Map<Rune, String> phrases, MagicConfig config) {
        chant(player, book, Rune.compile(runes), runes, phrases, config);
    }

    /** @param book 영창하는 동안 들고 있어야 하는 마법서. 기억한 마법이면 null이다. */
    public static void chant(ServerPlayer player, @Nullable ItemStack book, Spell spell, List<Rune> runes, Map<Rune, String> phrases, MagicConfig config) {
        if (!canCast(player) || isChanting(player)) return;
        if (player.hasEffect(Afflictions.SILENCED)) {
            CastEffects.tell(player, "silenced");
            return;
        }
        int id = CASTS.start(player, spell, PlayerVitals.id(player), config.cost(spell.method()));
        CASTS.startChant(id, runes, phrases, book);
        if (Growth.of(player).isSilent(runes, Growth.key(runes, spell))) {
            CASTS.phrase[id] = runes.size();
            CASTS.waitTicks[id] = SILENT_TICKS;
        }
    }

    /** 쥔 무기로 때린다. 쥔 것이 없으면 아무 일도 없다. */
    public static void strike(ServerPlayer player) {
        if (canCast(player)) CastWeapons.strike(CASTS, player);
    }

    /** 쥔 무기를 던진다. 쥔 것이 없으면 false */
    public static boolean throwWeapon(ServerPlayer player) {
        return canCast(player) && CastWeapons.release(CASTS, player);
    }

    public static boolean isCasting(ServerPlayer player) {
        for (int id = 0; id < CASTS.spell.length; id++) if (CASTS.caster[id] == player) return true;
        return false;
    }

    /** 영창과 실행 중인 마법을 모두 멈춘다. 이미 쓴 마나는 돌아오지 않는다. */
    public static void cancel(ServerPlayer player) {
        interrupt(player, true, false);
    }

    /** 스크롤로 쓴 마법만 남기고 멈춘다. */
    static void silence(ServerPlayer player) {
        interrupt(player, false, false);
    }

    /** @param hurt 피해를 입어 끊기는지. 쥔 무기는 흐트러지기만 한다. */
    private static void interrupt(ServerPlayer player, boolean scrolls, boolean hurt) {
        boolean interrupted = false;
        for (int id = 0; id < CASTS.spell.length; id++) {
            if (CASTS.caster[id] != player || CASTS.scroll[id] && !scrolls) continue;
            if (hurt && CastWeapons.isHeld(CASTS, id) && CastWeapons.endure(CASTS, id)) continue;
            CASTS.release(id);
            interrupted = true;
        }
        if (interrupted) CastEffects.tell(player, "cast_interrupted");
    }

    /** 범위 안에 있는 남의 마법과 막을 없앤다. */
    static void dispel(ServerPlayer caster, ServerLevel level, Vec3 center, double radius) {
        for (int id = 0; id < CASTS.spell.length; id++) {
            if (CASTS.spell[id] == null || CASTS.caster[id] == caster || CASTS.level[id] != level) continue;
            Vec3 at = CASTS.flightTicks[id] > 0 ? new Vec3(CASTS.x[id], CASTS.y[id], CASTS.z[id]) : CASTS.body[id].position();
            if (at.distanceTo(center) > radius) continue;
            CastEffects.tell(CASTS.caster[id], "cast_interrupted");
            CASTS.release(id);
        }
        for (int id = 0; id < BARRIERS.ticks.length; id++) {
            if (BARRIERS.ticks[id] > 0 && BARRIERS.owner[id] != caster && BARRIERS.level[id] == level
                    && center.distanceTo(new Vec3(BARRIERS.x[id], BARRIERS.y[id], BARRIERS.z[id])) <= radius) BarrierSystem.drop(BARRIERS, id);
        }
    }

    public static void tick(MagicConfig config) {
        // 막이 먼저 주인을 따라 움직여야 이번 틱의 투사체가 지금 자리의 막에 걸린다.
        BarrierSystem.tick(BARRIERS);
        PhantomSystem.tick(PHANTOMS);
        CastSystem.tick(CASTS, PlayerVitals.VITALS, config.repeatGrowth);
        CollisionSystem.tick(CASTS);
        ReactionSystem.tick(CONDITIONS);
    }
}
