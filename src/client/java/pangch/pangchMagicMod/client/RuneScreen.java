package pangch.pangchMagicMod.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.craft.SaveRunesPayload;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.craft.SpellTableMenu;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Rune;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** 룬을 순서대로 놓아 마법을 만드는 화면. 위의 룬을 누르면 끝에 놓이고, 놓인 룬을 누르면 빠진다. 슬롯마다 마법 하나를 만든다. */
final class RuneScreen extends AbstractContainerScreen<SpellTableMenu> {

    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
    private static final int CELL = 18;
    private static final int COLUMNS = 9;
    private static final int LEFT = 7;
    private static final int LABEL_COLOR = 0xFF404040;

    /** 슬롯마다 놓인 룬. 저장하기 전까지는 마법서를 바꾸지 않는다. */
    private final List<List<Rune>> placed = new ArrayList<>();
    /** 슬롯마다 직접 쓴 구절 */
    private final List<Map<Rune, String>> phrases = new ArrayList<>();
    private final ItemStack book;
    private int slot;

    RuneScreen(SpellTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 160);
        book = SpellBookItem.held(inventory.player);
        for (int i = 0; i < Growth.slots(inventory.player); i++) {
            placed.add(new ArrayList<>(SpellBookItem.runes(book, i)));
            phrases.add(new HashMap<>(SpellBookItem.phrases(book, i)));
        }
        slot = Math.min(SlotScreen.selected, placed.size() - 1);
    }

    @Override
    protected void init() {
        super.init();
        for (Rune rune : Rune.values()) {
            addRenderableWidget(new RuneButton(rune.ordinal(), 18, !Growth.knows(minecraft.player, rune), () -> rune, () -> {
                if (runes().size() < Rune.MAX_RUNES) runes().add(rune);
            }));
        }
        for (int i = 0; i < Rune.MAX_RUNES; i++) {
            int index = i;
            addRenderableWidget(new RuneButton(index, 71, false, () -> index < runes().size() ? runes().get(index) : null, () -> runes().remove(index)));
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.pangch-magic-mod.save"), button -> {
            for (int i = 0; i < placed.size(); i++) {
                // 구절을 쓴 뒤에 뺀 룬이 있을 수 있다.
                phrases.get(i).keySet().retainAll(placed.get(i));
                if (placed.get(i).equals(SpellBookItem.runes(book, i)) && phrases.get(i).equals(SpellBookItem.phrases(book, i))) continue;
                ClientPlayNetworking.send(new SaveRunesPayload(i, List.copyOf(placed.get(i)), Map.copyOf(phrases.get(i))));
            }
            onClose();
        }).bounds(leftPos + LEFT + 56, topPos + 132, COLUMNS * CELL - 56, 20).build());
        if (placed.size() > 1) {
            addSlotButton("<", 2, -1);
            addSlotButton(">", 1, 1);
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.pangch-magic-mod.write_chant"), button -> {
            if (!runes().isEmpty()) minecraft.gui.setScreen(new ChantScreen(this, runes(), phrases.get(slot)));
        }).bounds(leftPos + LEFT, topPos + 132, 54, 20).build());
    }

    private void addSlotButton(String label, int fromRight, int step) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> slot = Math.floorMod(slot + step, placed.size()))
                .bounds(leftPos + LEFT + COLUMNS * CELL - fromRight * 14, topPos + 57, 13, 13).build());
    }

    private List<Rune> runes() {
        return placed.get(slot);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int right = leftPos + imageWidth;
        int bottom = topPos + imageHeight;
        graphics.fill(leftPos, topPos, right, bottom, 0xFF000000);
        graphics.fill(leftPos + 1, topPos + 1, right - 1, bottom - 1, 0xFF555555);
        graphics.fill(leftPos + 1, topPos + 1, right - 3, bottom - 3, 0xFFFFFFFF);
        graphics.fill(leftPos + 3, topPos + 3, right - 3, bottom - 3, 0xFFC6C6C6);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, title, LEFT + 1, 6, LABEL_COLOR, false);
        graphics.text(font, Component.translatable("gui.pangch-magic-mod.spell", slot + 1, runes().size(), Rune.MAX_RUNES), LEFT + 1, 60, LABEL_COLOR, false);
    }

    /** 룬 한 칸. 놓인 룬은 계속 바뀌므로 그릴 때마다 읽는다. */
    private final class RuneButton extends AbstractButton {

        /** 아직 배우지 않아 고를 수 없는 룬 */
        private final boolean locked;
        private final Supplier<Rune> rune;
        private final Runnable action;

        RuneButton(int index, int top, boolean locked, Supplier<Rune> rune, Runnable action) {
            super(leftPos + LEFT + index % COLUMNS * CELL, topPos + top + index / COLUMNS * CELL, CELL, CELL, CommonComponents.EMPTY);
            this.locked = locked;
            this.rune = rune;
            this.action = action;
        }

        /** 빈 칸과 배우지 않은 룬은 누를 수도, 키보드로 고를 수도 없다. */
        @Override
        public boolean isActive() {
            return super.isActive() && !locked && rune.get() != null;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            action.run();
        }

        @Override
        public Component getMessage() {
            Rune shown = rune.get();
            if (shown == null) return CommonComponents.EMPTY;
            return locked ? Component.translatable("gui.pangch-magic-mod.locked_rune", shown.displayName(), shown.precision()) : shown.displayName();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            graphics.blitSprite(GuiPipeline.TEXTURED, SLOT, getX(), getY(), CELL, CELL);
            Rune shown = rune.get();
            if (shown == null) return;
            graphics.blitSprite(GuiPipeline.TEXTURED, PangchMagicMod.id("rune/" + shown.getSerializedName()), getX() + 1, getY() + 1, 16, 16);
            if (locked) graphics.fill(getX() + 1, getY() + 1, getX() + 17, getY() + 17, 0xB0202020);
            if (isHighlighted()) graphics.fill(getX() + 1, getY() + 1, getX() + 17, getY() + 17, 0x80FFFFFF);
            if (isHovered()) graphics.setTooltipForNextFrame(getMessage(), graphics.mouseX(), graphics.mouseY());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
