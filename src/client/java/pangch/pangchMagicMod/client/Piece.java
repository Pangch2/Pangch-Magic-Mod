package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import pangch.pangchMagicMod.PangchMagicMod;

/** 마도서 화면의 그림 조각. 원본은 resources/MagicArt.java에서 만들고, 화면 한 픽셀이 그림에서는 3×3이다. */
enum Piece {
    BOOK(0, 0, 292, 196),
    /** 펼친 책의 오른쪽 면. 넘어가는 책장으로 쓴다. */
    LEAF(146, 0, 146, 196),
    COVER(0, 200, 146, 196),
    BUTTON(150, 200, 110, 18),
    BUTTON_HIGHLIGHTED(150, 220, 110, 18),
    BUTTON_DISABLED(150, 240, 110, 18),
    BOOKMARK(264, 200, 22, 16),
    BOOKMARK_HIGHLIGHTED(264, 220, 22, 16),
    BOOKMARK_SELECTED(264, 240, 22, 16),
    BOOKMARK_SELECTED_HIGHLIGHTED(264, 260, 22, 16),
    SEAL(150, 262, 26, 26),
    SEAL_HIGHLIGHTED(178, 262, 26, 26),
    SEAL_DISABLED(206, 262, 26, 26),
    SEAL_SELECTED(150, 290, 26, 26),
    SEAL_SELECTED_HIGHLIGHTED(178, 290, 26, 26),
    SEAL_SELECTED_DISABLED(206, 290, 26, 26),
    /** 룬을 놓는 칸 */
    SLOT(240, 262, 17, 17),
    /** 글을 쓰는 밑줄 */
    LINE(150, 322, 120, 1);

    static final Identifier TEXTURE = PangchMagicMod.id("textures/gui/spell_book.png");
    private static final int SCALE = 3;

    private final int u;
    private final int v;
    final int width;
    final int height;

    Piece(int u, int v, int width, int height) {
        this.u = u;
        this.v = v;
        this.width = width;
        this.height = height;
    }

    void draw(GuiGraphicsExtractor graphics, int x, int y) {
        draw(graphics, x, y, width, false, 0xFFFFFFFF);
    }

    /** 폭을 바꾸거나 좌우를 뒤집어 그린다. */
    void draw(GuiGraphicsExtractor graphics, int x, int y, int drawnWidth, boolean mirrored, int argb) {
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE, x, y, (mirrored ? u + width : u) * SCALE, v * SCALE, drawnWidth, height,
                (mirrored ? -width : width) * SCALE, height * SCALE, 1024, 1280, argb);
    }
}
