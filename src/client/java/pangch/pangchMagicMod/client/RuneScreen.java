package pangch.pangchMagicMod.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import pangch.pangchMagicMod.craft.SaveNodesPayload;
import pangch.pangchMagicMod.craft.SaveRunesPayload;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.craft.SpellTableMenu;
import pangch.pangchMagicMod.spell.CraftMethod;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Node;
import pangch.pangchMagicMod.spell.Rune;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** 룬을 순서대로 놓아 마법을 만드는 화면. 위의 룬을 누르면 끝에 놓이고, 놓인 룬을 누르면 빠진다. 슬롯마다 마법 하나를 만든다. 노드로 짠 마법은 문양만 보여 준다. */
final class RuneScreen extends AbstractContainerScreen<SpellTableMenu> {

    private static final int CELL = Piece.SLOT.width;
    private static final int COLUMNS = OpenBook.COLUMN / CELL;
    private static final int PLACED_TOP = OpenBook.TOP + 65;
    /** 고를 룬은 칸을 두르지 않으므로 더 촘촘히 놓는다. */
    private static final int CHOICE = 15;
    private static final int CHOICE_COLUMNS = 8;
    private static final int BOOKMARKS_PER_SIDE = Growth.MAX_SLOTS / 2;
    /** 잉크가 번지는 시간 */
    private static final float INK_MILLIS = 300;
    /** 마법서에 적으면 마법진이 빛난 뒤 화면이 닫힌다. */
    private static final int SAVED_MILLIS = 350;

    /** 슬롯마다 놓인 룬. 저장하기 전까지는 마법서를 바꾸지 않는다. */
    private final List<List<Rune>> placed = new ArrayList<>();
    /** 슬롯마다 직접 쓴 구절 */
    private final List<Map<Rune, String>> phrases = new ArrayList<>();
    /** 슬롯마다 노드로 짠 마법. 비어 있지 않으면 놓인 룬은 보여 주기만 하는 문양이다. */
    private final List<List<Node>> graphs = new ArrayList<>();
    private final ItemStack book;
    private final OpenBook pages = new OpenBook();
    private boolean opened;
    private int slot;
    /** 마지막 룬을 놓은 시각과 마법서에 적은 시각. 0이면 없다. */
    private long placedAt;
    private long savedAt;

    RuneScreen(SpellTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, OpenBook.WIDTH, OpenBook.HEIGHT);
        book = SpellBookItem.held(inventory.player);
        for (int i = 0; i < Growth.slots(inventory.player); i++) {
            placed.add(new ArrayList<>(SpellBookItem.glyphs(book, i)));
            graphs.add(SpellBookItem.nodes(book, i));
            phrases.add(new HashMap<>(SpellBookItem.phrases(book, i)));
        }
        slot = Math.min(SlotScreen.selected, placed.size() - 1);
    }

    /** 처음에는 책이 펼쳐지고, 영창을 쓰고 돌아오면 앞 장으로 넘어간다. */
    @Override
    public void added() {
        super.added();
        pages.start(opened ? OpenBook.Turn.BACK : OpenBook.Turn.OPEN);
        opened = true;
    }

    @Override
    protected void init() {
        super.init();
        pages.center(width, height);
        for (Rune rune : Rune.values()) {
            addRenderableWidget(new RuneButton(rune.ordinal(), OpenBook.TOP, false, !Growth.knows(minecraft.player, rune), () -> rune, () -> {
                if (runes().size() == Rune.MAX_RUNES) return;
                runes().add(rune);
                placedAt = Util.getMillis();
            }));
        }
        for (int i = 0; i < Rune.MAX_RUNES; i++) {
            int index = i;
            addRenderableWidget(new RuneButton(index, PLACED_TOP, true, false, () -> index < runes().size() ? runes().get(index) : null, () -> {
                runes().remove(index);
                placedAt = 0;
            }));
        }
        addRenderableWidget(MagicButton.foot(pages, OpenBook.RIGHT, Component.translatable("gui.pangch-magic-mod.save"), button -> save()));
        boolean graph = !graphs.get(slot).isEmpty();
        addRenderableWidget(graph ? MagicButton.foot(pages, OpenBook.LEFT, Component.translatable("gui.pangch-magic-mod.clear_nodes"), button -> setNodes(List.of()))
                : MagicButton.foot(pages, OpenBook.LEFT, Component.translatable("gui.pangch-magic-mod.write_chant"), button -> {
            if (!runes().isEmpty()) minecraft.gui.setScreen(new ChantScreen(this, runes(), phrases.get(slot)));
        }));
        if (placed.size() > 1) for (int i = 0; i < placed.size(); i++) addBookmark(i);
        if (!Growth.knows(minecraft.player, CraftMethod.NODE)) return;
        Component weave = Component.translatable("gui.pangch-magic-mod.weave_nodes");
        addRenderableWidget(new MagicButton((width - Piece.BUTTON.width) / 2, pages.y + OpenBook.HEIGHT + 2, Piece.BUTTON, Piece.BUTTON_HIGHLIGHTED, Piece.BUTTON_DISABLED, false,
                weave, () -> weave, button -> minecraft.gui.setScreen(new NodeScreen(this, graph ? graphs.get(slot) : Node.fromRunes(runes())))));
    }

    /** 노드 화면에서 짠 마법을 이 슬롯에 놓는다. 실행할 것이 없으면 다시 룬을 놓을 수 있게 비운다. */
    void setNodes(List<Node> nodes) {
        List<Rune> glyphs = nodes.isEmpty() ? List.of() : Rune.glyphs(Node.compile(nodes));
        graphs.set(slot, glyphs.isEmpty() ? List.of() : List.copyOf(nodes));
        placed.set(slot, new ArrayList<>(glyphs));
        phrases.get(slot).clear();
        placedAt = 0;
        savedAt = 0;
        rebuildWidgets();
    }

    /** 열 번째까지는 책의 오른쪽에, 나머지는 왼쪽에 꽂는다. */
    private void addBookmark(int index) {
        boolean left = index >= BOOKMARKS_PER_SIDE;
        boolean selected = index == slot;
        Piece normal = selected ? Piece.BOOKMARK_SELECTED : Piece.BOOKMARK;
        addRenderableWidget(new MagicButton(leftPos + (left ? -14 : imageWidth - 8), topPos + 13 + index % BOOKMARKS_PER_SIDE * 17,
                normal, selected ? Piece.BOOKMARK_SELECTED_HIGHLIGHTED : Piece.BOOKMARK_HIGHLIGHTED, normal, left,
                Component.literal(String.valueOf(index + 1)), () -> SlotScreen.describe(index, placed.get(index)), button -> {
            slot = index;
            placedAt = 0;
            rebuildWidgets();
        }));
    }

    private void save() {
        for (int i = 0; i < placed.size(); i++) {
            if (!graphs.get(i).isEmpty()) {
                if (!graphs.get(i).equals(SpellBookItem.nodes(book, i))) ClientPlayNetworking.send(new SaveNodesPayload(i, graphs.get(i)));
                continue;
            }
            // 구절을 쓴 뒤에 뺀 룬이 있을 수 있다.
            phrases.get(i).keySet().retainAll(placed.get(i));
            if (SpellBookItem.nodes(book, i).isEmpty() && placed.get(i).equals(SpellBookItem.runes(book, i)) && phrases.get(i).equals(SpellBookItem.phrases(book, i))) continue;
            ClientPlayNetworking.send(new SaveRunesPayload(i, List.copyOf(placed.get(i)), Map.copyOf(phrases.get(i))));
        }
        savedAt = Util.getMillis();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (savedAt != 0 && Util.getMillis() - savedAt >= SAVED_MILLIS) onClose();
    }

    private List<Rune> runes() {
        return placed.get(slot);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        pages.drawPages(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        pages.begin(graphics);
        float x = leftPos + OpenBook.LEFT + OpenBook.COLUMN / 2f;
        float y = topPos + 94;
        float glow = savedAt == 0 ? 0 : Math.min(1, (Util.getMillis() - savedAt) / 150f);
        float spread = Math.min(1, (Util.getMillis() - placedAt) / INK_MILLIS);
        if (glow > 0) Cell.DISC.draw(graphics, x, y, 60, 0, ARGB.multiplyAlpha(0xF0141E36, glow));
        MagicCircle.draw(graphics, runes(), x, y, 56, minecraft.level.getGameTime() + graphics.partialTicks(), runes().isEmpty() ? 0 : runes().size() - 1 + spread, glow);
        super.extractRenderState(graphics);
        pages.end(graphics);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        OpenBook.drawTitle(graphics, font, title, OpenBook.LEFT + OpenBook.COLUMN / 2);
        graphics.text(font, Component.translatable("gui.pangch-magic-mod.spell", slot + 1, runes().size(), Rune.MAX_RUNES),
                OpenBook.RIGHT, PLACED_TOP - 11, OpenBook.INK, false);
    }

    /** 룬 한 칸. 놓인 룬은 계속 바뀌므로 그릴 때마다 읽는다. */
    private final class RuneButton extends AbstractButton {

        private final boolean framed;
        /** 아직 배우지 않아 고를 수 없는 룬 */
        private final boolean locked;
        private final Supplier<Rune> rune;
        private final Runnable action;

        RuneButton(int index, int top, boolean framed, boolean locked, Supplier<Rune> rune, Runnable action) {
            super(leftPos + OpenBook.RIGHT + (framed ? index % COLUMNS * CELL : index % CHOICE_COLUMNS * CHOICE),
                    topPos + top + (framed ? index / COLUMNS * CELL : index / CHOICE_COLUMNS * CHOICE), framed ? CELL : CHOICE, framed ? CELL : CHOICE, CommonComponents.EMPTY);
            this.framed = framed;
            this.locked = locked;
            this.rune = rune;
            this.action = action;
        }

        /** 빈 칸과 배우지 않은 룬은 누를 수도, 키보드로 고를 수도 없다. */
        @Override
        public boolean isActive() {
            return super.isActive() && !locked && rune.get() != null && graphs.get(slot).isEmpty();
        }

        @Override
        public void onPress(InputWithModifiers input) {
            // 적은 뒤에 고치면 닫지 않고 계속 쓴다.
            savedAt = 0;
            action.run();
        }

        @Override
        public Component getMessage() {
            Rune shown = rune.get();
            if (shown == null) return CommonComponents.EMPTY;
            return locked ? shown.lockedName() : shown.displayName();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            if (framed) Piece.SLOT.draw(graphics, getX(), getY());
            Rune shown = rune.get();
            if (shown == null) return;
            MagicCircle.drawRune(graphics, shown, getX() + getWidth() / 2f, getY() + getHeight() / 2f, 7.5f, isHighlighted() && isActive() ? 1 : 0, framed || isActive() ? 1 : 0.3f);
            if (isHovered()) graphics.setTooltipForNextFrame(getMessage(), graphics.mouseX(), graphics.mouseY());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
