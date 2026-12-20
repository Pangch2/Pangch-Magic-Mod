package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.CastCircle;
import pangch.pangchMagicMod.spell.PlayerCasts;

/** 읊는 구절을 한 글자씩 써 보인다. 다 써지면 그 구절이 끝난다. 남에게는 머리 위에, 1인칭인 본인에게는 화면 아래에 보인다. */
final class Chant {

    /** 화면을 읽어 주는 기능에 마지막으로 넘긴 구절 */
    private static CastCircle narrated;

    static void init() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.OVERLAY_MESSAGE, PangchMagicMod.id("chant"), Chant::extract);
        ClientTickEvents.END_LEVEL_TICK.register(level -> {
            Minecraft client = Minecraft.getInstance();
            CastCircle circle = client.player.getAttached(PlayerCasts.CIRCLE);
            if (circle == narrated) return;
            narrated = circle;
            if (circle != null && !MagicCircle.finished(circle)) client.getNarrator().saySystemQueued(circle.line());
        });
    }

    static boolean isOwnView(LivingEntity entity) {
        Minecraft client = Minecraft.getInstance();
        return entity == client.getCameraEntity() && client.options.getCameraType().isFirstPerson();
    }

    private static void extract(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !isOwnView(client.player)) return;
        CastCircle circle = client.player.getAttached(PlayerCasts.CIRCLE);
        if (circle == null || MagicCircle.finished(circle)) return;
        float time = Math.max(0, client.level.getGameTime() - circle.since() + client.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        FormattedCharSequence line = HandFont.of(circle.line()).getVisualOrderText();
        graphics.pose().pushMatrix();
        graphics.pose().translate(graphics.guiWidth() / 2f, graphics.guiHeight() - 84).scale(1.5f);
        graphics.text(client.font, written(line, MagicCircle.progress(circle, time)), -client.font.width(line) / 2, 0, 0xFFFFFFFF);
        graphics.pose().popMatrix();
    }

    /** 이름표와 겹치지 않게 그 위에 쓴다. at은 카메라에서 본 발의 위치다. */
    static void submit(LevelSubmitContext context, LivingEntity caster, CastCircle circle, float time, Vec3 at) {
        if (MagicCircle.finished(circle) || isOwnView(caster)) return;
        Font font = Minecraft.getInstance().font;
        FormattedCharSequence line = HandFont.large(circle.line()).getVisualOrderText();
        PoseStack poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(at.x, at.y + caster.getBbHeight() + 1.15, at.z);
        poseStack.rotate(context.levelState().cameraRenderState.orientation);
        poseStack.scale(0.0175f, -0.0175f, 0.0175f);
        int color = ARGB.opaque(circle.runes().get(circle.phrase()).color());
        // 밝은 하늘에서도 읽히도록 같은 색의 짙은 테두리를 두른다.
        context.submitNodeCollector().submitText(poseStack, -font.width(line) / 2f, 0, written(line, MagicCircle.progress(circle, time)), false,
                Font.DisplayMode.POLYGON_OFFSET, LightCoordsUtil.FULL_BRIGHT, color, 0, ARGB.scaleRGB(color, 0.22f));
        poseStack.popPose();
    }

    /** 앞에서부터 progress만큼의 글자 */
    private static FormattedCharSequence written(FormattedCharSequence line, float progress) {
        int[] length = new int[1];
        line.accept((index, style, codepoint) -> ++length[0] > 0);
        int shown = Mth.ceil(length[0] * progress);
        return sink -> {
            int[] count = new int[1];
            return line.accept((index, style, codepoint) -> count[0]++ >= shown || sink.accept(index, style, codepoint));
        };
    }
}
