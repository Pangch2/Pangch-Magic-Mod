package pangch.pangchMagicMod.vitals;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import pangch.pangchMagicMod.PangchMagicMod;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** 마인크래프트 플레이어와 {@link Vitals} 컴포넌트 사이의 경계 */
public final class PlayerVitals {

    public static final Vitals VITALS = new Vitals();
    /** 마나 자체의 색. 마력계열 마법의 색({@code Element.MANA})과 다르다. */
    public static final int MANA_COLOR = 0x8FE9FF;

    // 임시 값: 초당 생명력 회복 비율
    private static final double REGENERATION_PER_LEVEL = 0.02;
    private static final double SLEEPING = 0.1;

    static final ResourceKey<DamageType> AGING = ResourceKey.create(Registries.DAMAGE_TYPE, PangchMagicMod.id("aging"));
    static final AttachmentType<VitalsData> SAVED = AttachmentRegistry.createPersistent(PangchMagicMod.id("vitals"), VitalsData.CODEC);
    /** 늙어 죽는 중인 플레이어. 클라이언트가 전용 연출을 보여준다. */
    public static final AttachmentType<Unit> AGED = AttachmentRegistry.create(PangchMagicMod.id("aged"),
            builder -> builder.syncWith(StreamCodec.unit(Unit.INSTANCE), AttachmentSyncPredicate.all()));
    private static final Object2IntMap<UUID> IDS = new Object2IntOpenHashMap<>();

    static {
        IDS.defaultReturnValue(-1);
    }

    public static void init() {
        ServerPlayerEvents.JOIN.register(PlayerVitals::load);
        ServerPlayerEvents.LEAVE.register(player -> {
            store(player);
            int id = IDS.removeInt(player.getUUID());
            if (id >= 0) VITALS.release(id);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, player, alive) -> {
            if (!alive) VitalsSystem.weaken(VITALS, id(player));
        });
        // 싱글플레이에서 다른 월드를 열 때 이전 월드의 값이 남지 않게 한다.
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            for (int id : IDS.values()) VITALS.release(id);
            IDS.clear();
        });
    }

    /** 접속 중인 플레이어의 엔티티 ID */
    public static int id(ServerPlayer player) {
        return IDS.getInt(player.getUUID());
    }

    private static void load(ServerPlayer player) {
        VitalsData data = player.getAttachedOrGet(SAVED, () -> VitalsData.roll(player.getRandom()));
        int id = VITALS.allocate();
        VITALS.maxMana[id] = data.maxMana();
        VITALS.mana[id] = data.mana();
        VITALS.manaRegen[id] = data.manaRegen();
        VITALS.maxLife[id] = data.maxLife();
        VITALS.life[id] = data.life();
        VITALS.weakTicks[id] = data.weakTicks();
        VITALS.focusTicks[id] = data.focusTicks();
        VITALS.baseLifeRegen[id] = data.lifeRegen();
        IDS.put(player.getUUID(), id);
    }

    /** 플레이어 데이터가 저장되기 직전에 호출된다. */
    public static void store(ServerPlayer player) {
        int id = id(player);
        if (id < 0) return; // 접속이 끝나기 전에 끊겼거나, LEAVE에서 이미 저장했다.
        player.setAttached(SAVED, new VitalsData(VITALS.maxMana[id], VITALS.mana[id], VITALS.manaRegen[id],
                VITALS.maxLife[id], VITALS.life[id], VITALS.weakTicks[id], VITALS.focusTicks[id],
                VITALS.baseLifeRegen[id]));
    }

    public static void tick(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        for (int i = 0; i < players.size(); i++) {
            ServerPlayer player = players.get(i);
            // 황금사과와 재생 포션은 모두 재생 효과를 준다.
            MobEffectInstance regeneration = player.getEffect(MobEffects.REGENERATION);
            double perSecond = regeneration == null ? 0 : (regeneration.getAmplifier() + 1) * REGENERATION_PER_LEVEL;
            VITALS.lifeRegen[id(player)] = player.isSleeping() ? perSecond + SLEEPING : perSecond;
        }

        VitalsSystem.tick(VITALS);

        for (int i = 0; i < players.size(); i++) {
            ServerPlayer player = players.get(i);
            int id = id(player);
            if (!VitalsSystem.isDepleted(VITALS, id) || player.isDeadOrDying()) continue;
            if (player.isCreative() || player.isSpectator()) {
                VitalsSystem.refill(VITALS, id);
            } else {
                player.hurtServer(player.level(), new DamageSource(
                        player.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(AGING)), Float.MAX_VALUE);
                if (player.isDeadOrDying()) player.setAttached(AGED, Unit.INSTANCE);
            }
        }
    }

    public static Component describe(ServerPlayer player) {
        int id = id(player);
        return Component.translatable("commands.pangch-magic-mod.see",
                mana(format(VITALS.mana[id])), mana(format(VitalsSystem.maxMana(VITALS, id))), mana(String.format(Locale.ROOT, "%.3f", VITALS.manaRegen[id])),
                format(VITALS.life[id]), format(VitalsSystem.maxLife(VITALS, id)), String.format(Locale.ROOT, "%.3f", VITALS.baseLifeRegen[id]));
    }

    private static Component mana(String value) {
        return Component.literal(value).withColor(MANA_COLOR);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
