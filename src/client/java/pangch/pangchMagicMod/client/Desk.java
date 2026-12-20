package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import pangch.pangchMagicMod.PangchMagicMod;

/** 노드와 코드 화면의 책상과 종이. 원본은 resources/MagicArt.java에서 만들고, 조각의 위치는 그곳과 같다. */
final class Desk {

    static final int CARD_WIDTH = 78;
    static final int CARD_HEIGHT = 15;

    private static final Identifier TEXTURE = PangchMagicMod.id("textures/gui/desk.png");
    private static final int SIZE = 1024;

    /** 화면 전체를 덮는 책상 */
    static void wood(GuiGraphicsExtractor graphics) {
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE, 0, 0, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 960, 540, SIZE, SIZE);
    }

    static void sheet(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE, x, y, 0, 540, width, height, 900, 435, SIZE, SIZE);
    }

    static void card(GuiGraphicsExtractor graphics, int x, int y, boolean lit, int argb) {
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE, x, y, lit ? 240 : 0, 978, CARD_WIDTH, CARD_HEIGHT, 234, 45, SIZE, SIZE, argb);
    }
}
