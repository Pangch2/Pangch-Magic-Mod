package pangch.pangchMagicMod.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;

/** 든 마법서에서 시전할 마법을 고르는 화면 */
final class SlotScreen extends Screen {

    /** 시전 키를 누르면 시전할 슬롯 */
    static int selected;

    private static final int ROWS = 10;
    private static final int TOP = 24;

    SlotScreen() {
        super(Component.translatable("gui.pangch-magic-mod.slots"));
    }

    @Override
    protected void init() {
        ItemStack book = SpellBookItem.held(minecraft.player);
        int slots = Growth.slots(minecraft.player);
        int columns = slots > ROWS ? 2 : 1;
        int buttonWidth = Math.min(200, width / 2 - 8);
        for (int i = 0; i < slots; i++) {
            int slot = i;
            List<Rune> runes = SpellBookItem.runes(book, slot);
            MutableComponent label = Component.literal(slot + 1 + ". ")
                    .append(runes.isEmpty() ? Component.translatable("gui.pangch-magic-mod.empty_slot") : SpellBookItem.describe(runes));
            if (slot == selected) label.withStyle(ChatFormatting.YELLOW);
            Button button = Button.builder(label, pressed -> {
                selected = slot;
                onClose();
            }).bounds((width - columns * (buttonWidth + 4)) / 2 + 2 + slot / ROWS * (buttonWidth + 4), TOP + slot % ROWS * 21, buttonWidth, 20).build();
            button.active = !runes.isEmpty();
            addRenderableWidget(button);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
    }

    /** 싸우는 중에도 고르므로 게임을 멈추지 않는다. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
