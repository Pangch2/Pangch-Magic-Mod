package pangch.pangchMagicMod.client;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.vitals.PlayerVitals;

/** 마나나 생명력이 바닥나 순식간에 늙어 죽는 연출 */
public final class AgingDeath {

    /** 늙은 정도. 늙어 죽는 중이 아니면 없다. */
    public static final RenderStateDataKey<Float> PROGRESS = RenderStateDataKey.create();

    /** 바닐라가 시체를 치우는 시간 */
    private static final float DURATION_TICKS = 20;

    static void init() {
        HudElementRegistry.addLast(PangchMagicMod.id("aging_death"), AgingDeath::closeEyes);
    }

    /** 0이면 늙어 죽는 중이 아니고, 1이면 다 늙었다. */
    static float progress(LivingEntity entity, float partialTick) {
        return entity.deathTime > 0 && entity.hasAttached(PlayerVitals.AGED)
                ? Math.min(1, (entity.deathTime - 1 + partialTick) / DURATION_TICKS) : 0;
    }

    /** 쓰러지는 대신 선 채로 고개를 떨구며 오그라든다. 색은 믹스인이 바꾼다. */
    public static void wither(LivingEntity entity, LivingEntityRenderState state, float partialTick) {
        float progress = progress(entity, partialTick);
        if (progress == 0) return;
        state.setData(PROGRESS, progress);
        state.deathTime = 0;
        state.hasRedOverlay = false;
        state.scale *= 1 - 0.3f * progress;
        state.xRot = Mth.lerp(Math.min(1, progress * 2), state.xRot, 60);
    }

    /** 본인의 시야가 잿빛으로 바래고 눈이 감긴다. */
    private static void closeEyes(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        float progress = client.player == null ? 0 : progress(client.player, client.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        if (progress == 0) return;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        graphics.fill(0, 0, width, height, ARGB.color(Math.min(1, progress * 2) * 0.8f, 0xB8B2A8));
        int lid = Mth.ceil(height / 2f * Mth.square(progress));
        graphics.fill(0, 0, width, lid, 0xFF000000);
        graphics.fill(0, height - lid, width, height, 0xFF000000);
    }
}
