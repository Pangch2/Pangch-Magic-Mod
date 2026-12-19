package pangch.pangchMagicMod.spell;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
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
    /** 임시 값. 무영창도 잠깐 걸리게 해서 시전 키를 연타해 마법을 쏟아내지 못하게 한다. */
    static final int SILENT_TICKS = 5;

    public static void init() {
        Growth.init();
        PayloadTypeRegistry.clientboundPlay().register(EffectPayload.TYPE, EffectPayload.CODEC);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (int id = 0; id < CASTS.spell.length; id++) CASTS.release(id);
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer player && taken > 0 && source.getEntity() != player) cancel(player);
        });
    }

    public static void cast(ServerPlayer player, Spell spell, MagicConfig config) {
        if (player.isSpectator() || player.isDeadOrDying()) return;
        CASTS.start(player, spell, PlayerVitals.id(player), config.cost(spell.method()));
    }

    /** 구절을 모두 읊은 뒤에 마법이 실행된다. 한 번에 하나만 영창할 수 있다. */
    public static void chant(ServerPlayer player, ItemStack book, List<Rune> runes, Map<Rune, String> phrases, MagicConfig config) {
        if (player.isSpectator() || player.isDeadOrDying()) return;
        for (int id = 0; id < CASTS.spell.length; id++) {
            if (CASTS.caster[id] == player && CASTS.chant[id] != null) return;
        }
        Spell spell = Rune.compile(runes);
        int id = CASTS.start(player, spell, PlayerVitals.id(player), config.cost(spell.method()));
        CASTS.startChant(id, runes, phrases, book);
        if (Growth.of(player).isSilent(runes)) {
            CASTS.phrase[id] = runes.size();
            CASTS.waitTicks[id] = SILENT_TICKS;
        }
    }

    public static boolean isCasting(ServerPlayer player) {
        for (int id = 0; id < CASTS.spell.length; id++) if (CASTS.caster[id] == player) return true;
        return false;
    }

    /** 영창과 실행 중인 마법을 모두 멈춘다. 이미 쓴 마나는 돌아오지 않는다. */
    public static void cancel(ServerPlayer player) {
        boolean interrupted = false;
        for (int id = 0; id < CASTS.spell.length; id++) {
            if (CASTS.caster[id] != player) continue;
            CASTS.release(id);
            interrupted = true;
        }
        if (interrupted) CastEffects.tellInterrupted(player);
    }

    public static void tick(MagicConfig config) {
        CastSystem.tick(CASTS, PlayerVitals.VITALS, config.repeatGrowth);
    }
}
