package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** 화면의 바탕이 되는 펼친 책. 펼쳐지거나 책장이 넘어가는 동안에는 드러난 면만 보여 준다. 그동안에도 누를 수 있다. */
final class OpenBook {

    enum Turn {OPEN, FORWARD, BACK}

    static final int WIDTH = Piece.BOOK.width;
    static final int HEIGHT = Piece.BOOK.height;
    /** 두 면에서 글과 그림이 들어가는 자리 */
    static final int LEFT = 16;
    static final int RIGHT = 157;
    static final int COLUMN = 119;
    static final int TOP = 18;
    static final int FOOT = 160;

    /** 짙은 잉크의 색 */
    static final int INK = 0xFF2B1B3A;
    private static final int SPINE = WIDTH / 2;
    /** 책 밖으로 나온 책갈피까지 가리는 폭 */
    private static final int REACH = SPINE + 16;
    private static final float TURN_MILLIS = 300;

    private Turn turn;
    private long since;
    int x;
    int y;

    void start(Turn newTurn) {
        turn = newTurn;
        since = Util.getMillis();
    }

    void center(int screenWidth, int screenHeight) {
        x = (screenWidth - WIDTH) / 2;
        y = (screenHeight - HEIGHT) / 2;
    }

    private float progress() {
        return Math.min(1, (Util.getMillis() - since) / TURN_MILLIS);
    }

    /** 책의 바탕을 그린다. */
    void drawPages(GuiGraphicsExtractor graphics) {
        // 책장을 넘길 때는 빈 종이가 이미 양쪽에 보인다.
        if (turn == Turn.OPEN) begin(graphics);
        Piece.BOOK.draw(graphics, x, y);
        if (turn == Turn.OPEN) graphics.disableScissor();
    }

    /** 면에 적힌 것을 그리기 전에 부르고, 다 그린 뒤 {@link #end}를 부른다. */
    void begin(GuiGraphicsExtractor graphics) {
        float progress = progress();
        // 절반이 지나면 넘긴 책장이 반대쪽에 내려앉으며 그 면이 드러난다.
        int landed = progress == 1 ? SPINE * 4 : Math.round(REACH * Mth.sin(Math.max(0, progress - 0.5f) * Mth.PI));
        int spine = x + SPINE;
        if (turn == Turn.BACK) graphics.enableScissor(spine - SPINE * 4, 0, spine + landed, graphics.guiHeight());
        else graphics.enableScissor(spine - landed, 0, spine + SPINE * 4, graphics.guiHeight());
    }

    void end(GuiGraphicsExtractor graphics) {
        graphics.disableScissor();
        float progress = progress();
        if (progress >= 0.5f) return;
        // 들리는 책장은 좁아지면서 어두워진다.
        int width = Math.round(SPINE * Mth.cos(progress * Mth.PI));
        int shade = ARGB.scaleRGB(0xFFFFFFFF, 1 - 0.7f * progress);
        boolean back = turn == Turn.BACK;
        (turn == Turn.OPEN ? Piece.COVER : Piece.LEAF).draw(graphics, x + SPINE - (back ? width : 0), y, width, back, shade);
    }

    /** 면 위쪽 가운데에 손글씨로 제목을 쓴다. centerX는 책에서 잰 위치다. */
    static void drawTitle(GuiGraphicsExtractor graphics, Font font, Component title, int centerX) {
        FormattedCharSequence text = HandFont.of(title).getVisualOrderText();
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX, TOP).scale(1.4f);
        graphics.text(font, text, -font.width(text) / 2, 0, INK, false);
        graphics.pose().popMatrix();
    }

    /** 종이에 쓰는 계열색 잉크. 짙은 잉크에 계열색이 살짝 돈다. */
    static int ink(int rgb) {
        return ARGB.srgbLerp(0.25f, INK, ARGB.opaque(rgb));
    }
}
