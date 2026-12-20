package pangch.pangchMagicMod.spell;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** 마법을 만든 방식. 방식마다 소모 배율이 다르고, 앞에서부터 차례로 깨닫는다. */
public enum CraftMethod {
    RUNE, NODE, CIRCLE, TEXT;

    public Component displayName() {
        return Component.translatable("method.pangch-magic-mod." + name().toLowerCase(Locale.ROOT));
    }
}
