package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;
import java.util.Map;

/** 마법에 든 룬마다 읊을 구절을 직접 쓰는 다음 장. 쓴 구절은 제작 화면에서 마법서에 적을 때 함께 저장된다. */
final class ChantScreen extends Screen {

    private static final int ROWS = 5;
    /** 두 면에 들어가는 룬의 종류. 더 많으면 장을 나눈다. */
    private static final int SPREAD = ROWS * 2;
    private static final int ROW = 23;
    private static final int TEXT = 19;
    private static final Style HINT = Style.EMPTY.withColor(0x8A7355).withoutShadow();

    private final Screen parent;
    /** 마법에 든 룬의 종류. 같은 룬은 같은 구절을 읊는다. */
    private final List<Rune> spell;
    /** 지금 펼친 두 면의 룬 */
    private List<Rune> runes;
    private int page;
    private final Map<Rune, String> phrases;
    private final OpenBook pages = new OpenBook();

    ChantScreen(Screen parent, List<Rune> spell, Map<Rune, String> phrases) {
        super(Component.translatable("gui.pangch-magic-mod.chant"));
        this.parent = parent;
        this.spell = spell.stream().distinct().toList();
        this.phrases = phrases;
    }

    @Override
    public void added() {
        super.added();
        pages.start(OpenBook.Turn.FORWARD);
    }

    @Override
    protected void init() {
        pages.center(width, height);
        Font hand = HandFont.forInput();
        runes = spell.subList(page * SPREAD, Math.min(spell.size(), (page + 1) * SPREAD));
        for (int i = 0; i < runes.size(); i++) {
            Rune rune = runes.get(i);
            boolean editable = Growth.canRephrase(minecraft.player, rune);
            // 쓸 수 없는 이유는 설명이므로 바닐라 글꼴로 보여 준다.
            EditBox box = new EditBox(editable || phrases.containsKey(rune) ? hand : font, x(i) + TEXT, y(i) + 2, OpenBook.COLUMN - TEXT, 12, rune.displayName());
            box.setBordered(false);
            box.setTextShadow(false);
            box.setTextColor(OpenBook.INK);
            box.setTextColorUneditable(OpenBook.INK);
            box.setMaxLength(Rune.MAX_PHRASE_LENGTH);
            box.setValue(phrases.getOrDefault(rune, ""));
            box.setEditable(editable);
            box.setHint((editable ? rune.phrase(false).plainCopy() : Component.translatable("gui.pangch-magic-mod.unfamiliar_rune", Growth.FAMILIAR_USES)).withStyle(HINT));
            box.setResponder(phrase -> {
                if (phrase.isBlank()) phrases.remove(rune);
                else phrases.put(rune, phrase);
            });
            addRenderableWidget(box);
        }
        addRenderableWidget(MagicButton.foot(pages, OpenBook.RIGHT, CommonComponents.GUI_DONE, button -> onClose()));
        if (spell.size() <= SPREAD) return;
        addRenderableWidget(MagicButton.foot(pages, OpenBook.LEFT, Component.translatable("gui.pangch-magic-mod.next_page"), button -> {
            page = (page + 1) * SPREAD < spell.size() ? page + 1 : 0;
            pages.start(page == 0 ? OpenBook.Turn.BACK : OpenBook.Turn.FORWARD);
            rebuildWidgets();
        }));
    }

    private int x(int index) {
        return pages.x + (index < ROWS ? OpenBook.LEFT : OpenBook.RIGHT);
    }

    private int y(int index) {
        return pages.y + OpenBook.TOP + 24 + index % ROWS * ROW;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        pages.drawPages(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        pages.begin(graphics);
        graphics.pose().pushMatrix();
        graphics.pose().translate(pages.x, pages.y);
        OpenBook.drawTitle(graphics, font, title, OpenBook.LEFT + OpenBook.COLUMN / 2);
        graphics.pose().popMatrix();
        for (int i = 0; i < runes.size(); i++) {
            MagicCircle.drawRune(graphics, runes.get(i), x(i) + 8, y(i) + 7, 7.5f, children().get(i).isFocused() ? 1 : 0, 1);
            Piece.LINE.draw(graphics, x(i) + TEXT - 2, y(i) + 13, OpenBook.COLUMN - TEXT + 2, false, 0xFFFFFFFF);
        }
        super.extractRenderState(graphics);
        pages.end(graphics);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    /** 제작 화면과 같은 배경을 쓴다. */
    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
