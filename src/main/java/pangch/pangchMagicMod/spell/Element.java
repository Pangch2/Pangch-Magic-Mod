package pangch.pangchMagicMod.spell;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** 마법의 계열. 순서가 {@link Op#ELEMENT}의 인자로 저장되므로 바꾸지 않는다. */
public enum Element {
    MANA(0xB06CFF, 0, 0, 0),
    FIRE(0xFF8A2A, 2, 1, -1),
    ICE(0xDFF3FF, -2, 0, -1),
    LIGHTNING(0xFFE04A, 1, 0, 0),
    WIND(0x9CF0DA, 0, 2, 0),
    NATURE(0x6FD45C, 0, 0, 2);

    public final int color;
    // 성질 값 (임시 값). 마법끼리 부딪힐 때 부호가 반대면 서로 지운다.
    /** 온도 */
    final int heat;
    /** 흐름. 부딪힌 마법을 밀고 퍼뜨린다. */
    final int flow;
    /** 생명 */
    final int life;

    Element(int color, int heat, int flow, int life) {
        this.color = color;
        this.heat = heat;
        this.flow = flow;
        this.life = life;
    }

    public Component displayName() {
        return Component.translatable("element.pangch-magic-mod." + name().toLowerCase(Locale.ROOT)).withColor(color);
    }
}
