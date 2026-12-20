package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.spell.Code;
import pangch.pangchMagicMod.spell.CraftMethod;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Memo;
import pangch.pangchMagicMod.spell.Rune;

import java.util.ArrayList;
import java.util.List;

/** 기억한 마법과 든 마법서에서 시전할 마법을 고르는 화면 */
final class SlotScreen extends Screen {

    /** 시전 키를 누르면 시전할 슬롯 */
    static int selected;

    private static final int DISC = Piece.SEAL.width;
    /** 슬롯이 20개일 때 서로 닿지 않는 반지름 */
    private static final int RADIUS = 89;

    private final List<MagicButton> discs = new ArrayList<>();
    /** 슬롯마다 마법의 문양과 설명 */
    private final List<List<Rune>> glyphs = new ArrayList<>();
    private final List<Component> names = new ArrayList<>();

    SlotScreen() {
        super(Component.translatable("gui.pangch-magic-mod.slots"));
    }

    @Override
    protected void init() {
        discs.clear();
        glyphs.clear();
        names.clear();
        int slots = Growth.slots(minecraft.player);
        selected = Math.min(selected, slots - 1);
        boolean codes = Growth.knows(minecraft.player, CraftMethod.TEXT);
        for (int i = 0; i < slots; i++) {
            int slot = i;
            read(slot);
            boolean empty = glyphs.get(slot).isEmpty();
            float angle = Mth.TWO_PI * i / slots;
            boolean chosen = slot == selected;
            MagicButton disc = new MagicButton(width / 2 + Math.round(Mth.sin(angle) * RADIUS) - DISC / 2, height / 2 - Math.round(Mth.cos(angle) * RADIUS) - DISC / 2,
                    chosen ? Piece.SEAL_SELECTED : Piece.SEAL, chosen ? Piece.SEAL_SELECTED_HIGHLIGHTED : Piece.SEAL_HIGHLIGHTED,
                    chosen ? Piece.SEAL_SELECTED_DISABLED : Piece.SEAL_DISABLED, false,
                    Component.literal(String.valueOf(slot + 1)), () -> names.get(slot), pressed -> {
                selected = slot;
                // 빈 슬롯은 바로 코드를 쓰기 시작한다.
                if (empty) minecraft.gui.setScreen(new CodeScreen(minecraft.player, slot));
                else onClose();
            });
            disc.active = !empty || codes;
            addRenderableWidget(disc);
            discs.add(disc);
        }
        if (!codes) return;
        Component write = Component.translatable("gui.pangch-magic-mod.write_code", selected + 1);
        addRenderableWidget(new MagicButton(width - Piece.BUTTON.width - 4, 4, Piece.BUTTON, Piece.BUTTON_HIGHLIGHTED, Piece.BUTTON_DISABLED, false,
                write, () -> write, pressed -> minecraft.gui.setScreen(new CodeScreen(minecraft.player, selected))));
    }

    /** 기억한 코드가 같은 슬롯의 마법서보다 먼저다. */
    private void read(int slot) {
        Memo memo = Memo.of(minecraft.player, slot);
        List<Rune> runes = SpellBookItem.glyphs(SpellBookItem.held(minecraft.player), slot);
        if (memo.isEmpty()) {
            glyphs.add(runes);
            names.add(describe(slot, runes));
            return;
        }
        try {
            glyphs.add(Rune.glyphs(Memo.compile(minecraft.player, memo.source())));
        } catch (Code.CodeException e) {
            // 부르던 다른 마법을 잊었다. 고칠 수 있게 빈 슬롯처럼 다룬다.
            glyphs.add(List.of());
        }
        names.add(Component.literal(slot + 1 + ". " + memo.name()));
    }

    /** 가운데에 고르려는 마법의 마법진을 보여 준다. 가리킨 것이 없으면 지금 고른 마법이다. */
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int shown = selected;
        for (int i = 0; i < discs.size(); i++) if (discs.get(i).isHighlighted()) shown = i;
        List<Rune> runes = glyphs.get(shown);
        MagicCircle.draw(graphics, runes, width / 2f, height / 2f, 64, minecraft.level.getGameTime() + graphics.partialTicks(), runes.size(), 1);
        super.extractRenderState(graphics);
        graphics.centeredText(font, HandFont.of(title), width / 2, 6, 0xFFF0C75E);
        List<FormattedCharSequence> lines = font.split(names.get(shown), width - 20);
        // 긴 마법은 원판을 가리지 않을 만큼만 쓴다. 나머지는 마법진의 문양으로 볼 수 있다.
        int rows = Math.min(lines.size(), Math.max(1, (height / 2 - RADIUS - DISC / 2) / 10));
        for (int i = 0; i < rows; i++) {
            FormattedCharSequence line = lines.get(i);
            if (i == rows - 1 && rows < lines.size()) line = FormattedCharSequence.composite(line, FormattedCharSequence.forward("…", Style.EMPTY));
            graphics.centeredText(font, line, width / 2, height - 4 - (rows - i) * 10, 0xFFFFFFFF);
        }
    }

    static Component describe(int slot, List<Rune> runes) {
        return Component.literal(slot + 1 + ". ")
                .append(runes.isEmpty() ? Component.translatable("gui.pangch-magic-mod.empty_slot") : SpellBookItem.describe(runes));
    }

    /** 싸우는 중에도 고르므로 게임을 멈추지 않는다. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
