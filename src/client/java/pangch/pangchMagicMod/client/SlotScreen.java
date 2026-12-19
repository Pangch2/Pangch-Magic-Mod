package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Rune;

import java.util.ArrayList;
import java.util.List;

/** 든 마법서에서 시전할 마법을 고르는 화면 */
final class SlotScreen extends Screen {

    /** 시전 키를 누르면 시전할 슬롯 */
    static int selected;

    private static final int DISC = 26;
    /** 슬롯이 20개일 때 서로 닿지 않는 반지름 */
    private static final int RADIUS = 89;

    private ItemStack book;
    private final List<MagicButton> discs = new ArrayList<>();

    SlotScreen() {
        super(Component.translatable("gui.pangch-magic-mod.slots"));
    }

    @Override
    protected void init() {
        book = SpellBookItem.held(minecraft.player);
        discs.clear();
        int slots = Growth.slots(minecraft.player);
        for (int i = 0; i < slots; i++) {
            int slot = i;
            List<Rune> runes = SpellBookItem.runes(book, slot);
            float angle = Mth.TWO_PI * i / slots;
            MagicButton disc = new MagicButton(width / 2 + Math.round(Mth.sin(angle) * RADIUS) - DISC / 2,
                    height / 2 - Math.round(Mth.cos(angle) * RADIUS) - DISC / 2, DISC, DISC,
                    slot == selected ? "disc_selected" : "disc", Component.literal(String.valueOf(slot + 1)), pressed -> {
                selected = slot;
                onClose();
            }) {
                /** 원판에는 번호만 보이므로 어떤 마법인지 읽어 준다. */
                @Override
                protected MutableComponent createNarrationMessage() {
                    return wrapDefaultNarrationMessage(describe(slot, runes));
                }
            };
            disc.active = !runes.isEmpty();
            addRenderableWidget(disc);
            discs.add(disc);
        }
    }

    /** 가운데에 고르려는 마법의 마법진을 보여 준다. 가리킨 것이 없으면 지금 고른 마법이다. */
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int shown = selected;
        for (int i = 0; i < discs.size(); i++) if (discs.get(i).isHighlighted()) shown = i;
        List<Rune> runes = SpellBookItem.runes(book, shown);
        MagicCircle.draw(graphics, runes, width / 2, height / 2, 64, minecraft.level.getGameTime() + graphics.partialTicks());
        super.extractRenderState(graphics);
        graphics.centeredText(font, title, width / 2, 6, 0xFFF0C75E);
        List<FormattedCharSequence> lines = font.split(describe(shown, runes), width - 20);
        // 긴 마법은 원판을 가리지 않을 만큼만 쓴다. 나머지는 마법진의 문양으로 볼 수 있다.
        int rows = Math.min(lines.size(), Math.max(1, (height / 2 - RADIUS - DISC / 2) / 10));
        for (int i = 0; i < rows; i++) {
            FormattedCharSequence line = lines.get(i);
            if (i == rows - 1 && rows < lines.size()) line = FormattedCharSequence.composite(line, FormattedCharSequence.forward("…", Style.EMPTY));
            graphics.centeredText(font, line, width / 2, height - 4 - (rows - i) * 10, 0xFFFFFFFF);
        }
    }

    private static Component describe(int slot, List<Rune> runes) {
        return Component.literal(slot + 1 + ". ")
                .append(runes.isEmpty() ? Component.translatable("gui.pangch-magic-mod.empty_slot") : SpellBookItem.describe(runes));
    }

    /** 싸우는 중에도 고르므로 게임을 멈추지 않는다. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
