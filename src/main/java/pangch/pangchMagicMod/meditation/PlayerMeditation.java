package pangch.pangchMagicMod.meditation;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.PlayerCasts;
import pangch.pangchMagicMod.vitals.PlayerVitals;

import java.util.List;

/** 명상의 시작과 끝. 회복과 성장은 {@link pangch.pangchMagicMod.vitals.VitalsSystem}이 처리한다. */
public final class PlayerMeditation {

    /** 명상을 시작한 자리. 명상하는 동안에만 있고, 클라이언트는 이것을 보고 앉은 자세로 그린다. */
    public static final AttachmentType<Vec3> SEAT = AttachmentRegistry.create(PangchMagicMod.id("meditation_seat"),
            builder -> builder.syncWith(Vec3.STREAM_CODEC, AttachmentSyncPredicate.all()));

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(MeditatePayload.TYPE, MeditatePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MeditatePayload.TYPE, (payload, context) -> toggle(context.player()));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (taken > 0 && entity instanceof ServerPlayer player && player.hasAttached(SEAT)) stop(player);
        });
    }

    static void toggle(ServerPlayer player) {
        if (player.hasAttached(SEAT)) {
            stop(player);
        } else if (player.isShiftKeyDown() && player.onGround() && !player.isPassenger() && canMeditate(player)) {
            player.setAttached(SEAT, player.position());
            player.sendOverlayMessage(Component.translatable("message.pangch-magic-mod.meditation_start"));
        } else {
            player.sendOverlayMessage(Component.translatable("message.pangch-magic-mod.meditation_fail"));
        }
    }

    /** 생명력과 마나를 회복하기 직전에 호출한다. */
    public static void tick(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        for (int i = 0; i < players.size(); i++) {
            ServerPlayer player = players.get(i);
            Vec3 seat = player.getAttached(SEAT);
            if (seat != null && (player.position().distanceToSqr(seat) > 0.01 || !canMeditate(player))) {
                stop(player);
                seat = null;
            }
            PlayerVitals.VITALS.meditating[PlayerVitals.id(player)] = seat != null;
        }
    }

    private static boolean canMeditate(ServerPlayer player) {
        return !player.isDeadOrDying() && !player.isSpectator() && !player.isSleeping() && !PlayerCasts.isCasting(player);
    }

    private static void stop(ServerPlayer player) {
        player.removeAttached(SEAT);
        player.sendOverlayMessage(Component.translatable("message.pangch-magic-mod.meditation_end"));
    }
}
