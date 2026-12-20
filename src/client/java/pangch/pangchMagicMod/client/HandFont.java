package pangch.pangchMagicMod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.mixin.client.FontAccessor;

/** 화면 제목, 영창, 깨달음에 쓰는 손글씨 */
final class HandFont {

    private static final FontDescription HAND = new FontDescription.Resource(PangchMagicMod.id("hand"));
    /** 크기가 두 배인 손글씨. 테두리의 굵기는 크기와 상관없으므로, 줄여서 쓰면 테두리가 가늘고 깨끗하다. */
    private static final FontDescription LARGE = new FontDescription.Resource(PangchMagicMod.id("hand_large"));

    static Component of(Component text) {
        return text.copy().withStyle(style -> style.withFont(HAND));
    }

    static Component large(Component text) {
        return text.copy().withStyle(style -> style.withFont(LARGE));
    }

    /** 모든 글자를 손글씨로 쓰는 글꼴. 입력칸은 글자의 폭을 직접 재므로, 글자 모양만 바꾸면 커서가 어긋난다. */
    static Font forInput() {
        Font.Provider vanilla = ((FontAccessor) Minecraft.getInstance().font).pangchMagicMod$provider();
        return new Font(new Font.Provider() {
            @Override
            public GlyphSource glyphs(FontDescription font) {
                return vanilla.glyphs(HAND);
            }

            @Override
            public EffectGlyph effect() {
                return vanilla.effect();
            }
        });
    }
}
