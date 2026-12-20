package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/** 마도서 화면의 단추. 크기는 그림을 따른다. */
class MagicButton extends Button {

    private final Piece normal;
    private final Piece highlighted;
    private final Piece disabled;
    private final boolean mirrored;

    /** @param narration 화면을 읽어 줄 때 쓰는 말. 번호만 적힌 단추도 무엇인지 알 수 있게 한다. */
    MagicButton(int x, int y, Piece normal, Piece highlighted, Piece disabled, boolean mirrored, Component label, Supplier<Component> narration, OnPress action) {
        super(x, y, normal.width, normal.height, label, action, usual -> wrapDefaultNarrationMessage(narration.get()));
        this.normal = normal;
        this.highlighted = highlighted;
        this.disabled = disabled;
        this.mirrored = mirrored;
    }

    /** 책의 한 면 아래 가운데에 놓는 단추 */
    static MagicButton foot(OpenBook book, int column, Component label, OnPress action) {
        return new MagicButton(book.x + column + (OpenBook.COLUMN - Piece.BUTTON.width) / 2, book.y + OpenBook.FOOT,
                Piece.BUTTON, Piece.BUTTON_HIGHLIGHTED, Piece.BUTTON_DISABLED, false, label, () -> label, action);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        Piece piece = !active ? disabled : isHighlighted() ? highlighted : normal;
        piece.draw(graphics, getX(), getY(), piece.width, mirrored, 0xFFFFFFFF);
        extractDefaultLabel(graphics.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE));
    }
}
