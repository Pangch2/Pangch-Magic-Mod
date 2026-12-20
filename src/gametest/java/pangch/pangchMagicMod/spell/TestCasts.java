package pangch.pangchMagicMod.spell;

import net.minecraft.server.level.ServerPlayer;

/** 다른 패키지의 테스트가 연습량을 정하거나 마법의 흔적을 지울 때 쓴다. */
public final class TestCasts {

    public static void train(ServerPlayer player, double practice) {
        Growth.of(player).practice = practice;
    }

    public static void clear(ServerPlayer player) {
        PlayerCasts.cancel(player);
        player.removeAttached(PlayerCasts.CIRCLE);
        player.removeAllEffects();
        player.clearFire();
        for (int id = 0; id < PlayerCasts.BARRIERS.ticks.length; id++) if (PlayerCasts.BARRIERS.owner[id] == player) BarrierSystem.drop(PlayerCasts.BARRIERS, id);
    }
}
