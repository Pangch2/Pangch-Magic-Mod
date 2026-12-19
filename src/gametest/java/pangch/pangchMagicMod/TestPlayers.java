package pangch.pangchMagicMod;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;

public final class TestPlayers {

    public static PlayerList players(GameTestHelper helper) {
        return helper.getLevel().getServer().getPlayerList();
    }

    /** 저장된 데이터가 있으면 불러온다. 헬퍼의 모의 플레이어는 항상 크리에이티브라 쓸 수 없다. */
    public static ServerPlayer load(GameTestHelper helper, GameProfile profile) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), profile,
                CommonListenerCookie.createInitial(profile, false).clientInformation());
        players(helper).loadPlayerData(player.nameAndId()).ifPresent(tag ->
                player.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag)));
        return player;
    }

    public static ServerPlayer join(GameTestHelper helper, GameProfile profile) {
        ServerPlayer player = load(helper, profile);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        players(helper).placeNewPlayer(connection, player, CommonListenerCookie.createInitial(profile, false));
        player.setGameMode(GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }
}
