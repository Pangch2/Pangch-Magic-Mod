package pangch.pangchMagicMod.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.LearnedPayload;
import pangch.pangchMagicMod.spell.Rune;

import java.util.ArrayDeque;
import java.util.Queue;

/** 룬을 깨달으면 화면 위쪽에 문양이 잉크로 그려진 뒤 빛난다. 여러 개를 깨달으면 차례로 보여 준다. */
final class Awakening {

    // 밀리초
    private static final float DRAW = 600;
    private static final float GLOW = 300;
    private static final float FADE = 400;
    private static final float TOTAL = 2800;

    private static final int HALF = 22;
    private static final int PAPER = 0xF0E9D8AE;
    private static final Queue<Rune> WAITING = new ArrayDeque<>();
    private static Rune shown;
    private static long since;

    static void init() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE, PangchMagicMod.id("awakening"), Awakening::extract);
        ClientPlayNetworking.registerGlobalReceiver(LearnedPayload.TYPE, (payload, context) -> {
            WAITING.add(payload.rune());
            context.client().getNarrator().saySystemQueued(message(payload.rune()));
        });
    }

    private static Component message(Rune rune) {
        return Component.translatable("message.pangch-magic-mod.learned_rune", rune.displayName());
    }

    private static void extract(GuiGraphicsExtractor graphics) {
        float time = Util.getMillis() - since;
        if (shown == null || time >= TOTAL) {
            shown = WAITING.poll();
            since = Util.getMillis();
            time = 0;
        }
        if (shown == null) return;

        float drawn = Math.min(1, time / DRAW);
        float glow = Math.clamp((time - DRAW) / GLOW, 0, 1);
        float alpha = Math.clamp((TOTAL - time) / FADE, 0, 1);
        int x = graphics.guiWidth() / 2;
        int y = 54;
        Cell.LIGHT.draw(graphics, x, y, HALF * 2.4f, 0, ARGB.color(glow * alpha * 0.6f, shown.color()));
        Cell.DISC.draw(graphics, x, y, HALF, 0, ARGB.multiplyAlpha(PAPER, Math.min(1, time / 150) * alpha * (1 - glow)));
        // 잉크는 왼쪽부터 그려진다.
        graphics.enableScissor(x - HALF * 2, 0, x - HALF * 2 + Mth.ceil(HALF * 4 * (drawn < 1 ? 0.25f + 0.5f * drawn : 1)), graphics.guiHeight());
        MagicCircle.drawRune(graphics, shown, x, y, HALF * 0.8f, glow, alpha);
        int ring = ARGB.srgbLerp(glow, OpenBook.ink(shown.color()), ARGB.opaque(shown.color()));
        Cell.MEDALLION.draw(graphics, x, y, HALF, 0, ARGB.multiplyAlpha(ring, alpha));
        graphics.disableScissor();

        float named = Math.clamp((time - DRAW * 0.5f) / GLOW, 0, 1) * alpha;
        if (named < 0.05f) return;
        Font font = Minecraft.getInstance().font;
        Component text = HandFont.of(message(shown));
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y + HALF + 8).scale(1.4f);
        graphics.centeredText(font, text, 0, 0, ARGB.color(named, shown.color()));
        graphics.pose().popMatrix();
    }
}
