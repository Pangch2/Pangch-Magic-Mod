package pangch.pangchMagicMod.client;

import net.minecraft.resources.Identifier;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.Rune;

/** 256×256 이펙트 그림 한 장에서 잘라 쓰는 정사각형 칸. 월드와 화면이 함께 쓴다. 단위는 픽셀이다. */
record Cell(int u, int v, int size) {

    static final Identifier ATLAS = PangchMagicMod.id("textures/effect/spell.png");
    static final int ATLAS_SIZE = 256;

    /** 문자가 새겨진 바깥 고리 */
    static final Cell RING = new Cell(0, 0, 128);
    /** 반복을 나타내는 화살 고리 */
    static final Cell GEAR = new Cell(128, 0, 128);
    static final Cell STAR = new Cell(0, 128, 64);
    static final Cell SHOCK = new Cell(128, 128, 64);
    /** 문양의 바탕 */
    static final Cell MEDALLION = new Cell(192, 128, 32);
    static final Cell FLASH = new Cell(192, 160, 32);
    static final Cell PIXEL = new Cell(224, 160, 16);
    static final Cell ORB = new Cell(240, 160, 16);
    static final Cell STREAK = new Cell(240, 176, 16);

    // 부드럽게 번지는 빛
    static final Cell GLOW = new Cell(64, 128, 64);
    static final Cell SPARK = new Cell(224, 128, 32);
    static final Cell WALL = new Cell(224, 176, 16);

    private static final Cell[] RUNES = new Cell[Rune.values().length];

    static {
        for (int i = 0; i < RUNES.length; i++) RUNES[i] = new Cell(i % 16 * 16, 192 + i / 16 * 16, 16);
    }

    static Cell of(Rune rune) {
        return RUNES[rune.ordinal()];
    }
}
