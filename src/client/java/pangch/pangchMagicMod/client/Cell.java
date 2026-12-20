package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.Rune;

/** 이펙트 그림에서 잘라 쓰는 정사각형 칸. 월드와 화면이 함께 쓴다. 단위는 픽셀이다. */
record Cell(Identifier atlas, int atlasWidth, int atlasHeight, int u, int v, int size) {

    /** 고해상도 문양. 흰 선이라서 색을 입혀 쓴다. 원본은 resources/MagicArt.java에서 만든다. */
    static final Identifier CIRCLE = PangchMagicMod.id("textures/effect/circle.png");
    /** 도트 입자 */
    static final Identifier PARTICLE = PangchMagicMod.id("textures/effect/spell.png");

    /** 문자가 새겨진 바깥 고리 */
    static final Cell RING = circle(0, 0, 512);
    /** 반복을 나타내는 화살 고리 */
    static final Cell GEAR = circle(512, 0, 512);
    /** 공통 문양인 원 안의 육각별 */
    static final Cell STAR = circle(0, 512, 256);
    /** 룬 문양을 두르는 고리와 그 바탕 */
    static final Cell MEDALLION = circle(256, 512, 128);
    static final Cell DISC = circle(384, 512, 128);
    static final Cell GLOW = circle(512, 512, 256);
    static final Cell WAVE = circle(768, 512, 256);
    static final Cell WALL = circle(256, 640, 64);
    static final Cell LIGHT = circle(320, 640, 64);

    static final Cell SHOCK = particle(0, 0, 64);
    static final Cell FLASH = particle(64, 0, 32);
    static final Cell SPARK = particle(96, 0, 32);
    static final Cell PIXEL = particle(64, 32, 16);
    static final Cell STREAK = particle(96, 32, 16);
    /** 육각형이 이어지는 판. 이어 붙일 수 있다. */
    static final Cell PLATE = particle(192, 0, 64);
    static final Cell ICE = particle(128, 64, 16);
    static final Cell ROOT = particle(144, 64, 16);
    static final Cell CHAIN = particle(160, 64, 16);
    static final Cell FOOT = particle(176, 64, 16);
    static final Cell FLAME = particle(192, 64, 16);
    static final Cell SHARD = particle(208, 64, 16);
    static final Cell LEAF = particle(224, 64, 16);
    static final Cell GUST = particle(240, 64, 16);
    // 입체 도형의 껍질과 후광
    static final Cell FACE = particle(128, 80, 16);
    /** 위가 꼭짓점인 세모난 면 */
    static final Cell FACET = particle(144, 80, 16);
    /** 빛줄기의 옆면과 후광. 가로로 늘여도 무늬가 같다. */
    static final Cell TUBE = particle(160, 80, 16);
    static final Cell SHEEN = particle(176, 80, 16);
    static final Cell HALO = particle(128, 96, 32);

    private static final Cell[] RUNES = new Cell[Rune.values().length];

    static {
        for (int i = 0; i < RUNES.length; i++) RUNES[i] = circle(i % 8 * 128, 768 + i / 8 * 128, 128);
    }

    private static Cell circle(int u, int v, int size) {
        return new Cell(CIRCLE, 1024, 1280, u, v, size);
    }

    private static Cell particle(int u, int v, int size) {
        return new Cell(PARTICLE, 256, 256, u, v, size);
    }

    static Cell of(Rune rune) {
        return RUNES[rune.ordinal()];
    }

    /** 칸 안의 위치를 그림 전체의 좌표로 바꾼다. 칸의 중심이 0이고 양 끝이 -1과 1이다. */
    float u(float x) {
        return (u + (x + 1) / 2 * size) / atlasWidth;
    }

    float v(float y) {
        return (v + (y + 1) / 2 * size) / atlasHeight;
    }

    /** 화면에 그린다. half는 한 변의 반이다. */
    void draw(GuiGraphicsExtractor graphics, float centerX, float centerY, float half, float angle, int argb) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX, centerY).rotate(angle).scale(half);
        graphics.blit(GuiPipeline.TEXTURED, atlas, -1, -1, u, v, 2, 2, size, size, atlasWidth, atlasHeight, argb);
        graphics.pose().popMatrix();
    }
}
