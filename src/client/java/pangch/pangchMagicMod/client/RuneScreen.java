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
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.craft.SaveRunesPayload;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.craft.SpellTableMenu;
import pangch.pangchMagicMod.spell.Rune;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 룬을 순서대로 놓아 마법을 만드는 화면. 위의 룬을 누르면 끝에 놓이고, 놓인 룬을 누르면 빠진다. */
final class RuneScreen extends AbstractContainerScreen<SpellTableMenu> {

    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
    private static final int CELL = 18;
    private static final int COLUMNS = 9;
    private static final int LEFT = 7;
    private static final int LABEL_COLOR = 0xFF404040;

    private final List<Rune> placed;

    RuneScreen(SpellTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 142);
        placed = new ArrayList<>(SpellBookItem.runes(SpellBookItem.held(inventory.player)));
    }

    @Override
    protected void init() {
        super.init();
        for (Rune rune : Rune.values()) {
            addRenderableWidget(new RuneButton(rune.ordinal(), 18, () -> rune, () -> {
                if (placed.size() < Rune.MAX_RUNES) placed.add(rune);
            }));
        }
        for (int i = 0; i < Rune.MAX_RUNES; i++) {
            int index = i;
            addRenderableWidget(new RuneButton(index, 53, () -> index < placed.size() ? placed.get(index) : null, () -> placed.remove(index)));
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.pangch-magic-mod.save"), button -> {
            ClientPlayNetworking.send(new SaveRunesPayload(List.copyOf(placed)));
            onClose();
        }).bounds(leftPos + LEFT, topPos + 114, COLUMNS * CELL, 20).build());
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
        graphics.text(font, Component.translatable("gui.pangch-magic-mod.spell", placed.size(), Rune.MAX_RUNES), LEFT + 1, 42, LABEL_COLOR, false);
    }

    /** 룬 한 칸. 놓인 룬은 계속 바뀌므로 그릴 때마다 읽는다. */
    private final class RuneButton extends AbstractButton {

        private final Supplier<Rune> rune;
        private final Runnable action;

        RuneButton(int index, int top, Supplier<Rune> rune, Runnable action) {
            super(leftPos + LEFT + index % COLUMNS * CELL, topPos + top + index / COLUMNS * CELL, CELL, CELL, CommonComponents.EMPTY);
            this.rune = rune;
            this.action = action;
        }

        /** 빈 칸은 누를 수도, 키보드로 고를 수도 없다. */
        @Override
        public boolean isActive() {
            return super.isActive() && rune.get() != null;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            action.run();
        }

        @Override
        public Component getMessage() {
            Rune shown = rune.get();
            return shown == null ? CommonComponents.EMPTY : shown.displayName();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            graphics.blitSprite(GuiPipeline.TEXTURED, SLOT, getX(), getY(), CELL, CELL);
            Rune shown = rune.get();
            if (shown == null) return;
            graphics.blitSprite(GuiPipeline.TEXTURED, PangchMagicMod.id("rune/" + shown.getSerializedName()), getX() + 1, getY() + 1, 16, 16);
            if (isHighlighted()) graphics.fill(getX() + 1, getY() + 1, getX() + 17, getY() + 17, 0x80FFFFFF);
            if (isHovered()) graphics.setTooltipForNextFrame(getMessage(), graphics.mouseX(), graphics.mouseY());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
