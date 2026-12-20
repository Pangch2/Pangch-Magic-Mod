package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Node;
import pangch.pangchMagicMod.spell.Rune;

import java.util.ArrayList;
import java.util.List;

/** 책상 위에 조각을 늘어놓고 이어 마법을 짜는 화면. 왼쪽 종이에서 고른 조각은 고른 조각 뒤에 이어지고, 조각의 작은 매듭을 끌어 다르게 이을 수 있다. 스크롤의 마법은 보기만 한다. */
final class NodeScreen extends Screen {

    private static final int W = Desk.CARD_WIDTH;
    private static final int H = Desk.CARD_HEIGHT;
    /** 왼쪽 종이와 아래쪽 종이의 크기 */
    private static final int PALETTE = 138;
    private static final int BAR = 46;
    private static final int PALETTE_ROW = 10;
    private static final int PALETTE_COLUMNS = 3;
    private static final int PALETTE_COLUMN = 41;
    private static final int MARGIN = 10;
    /** 조각을 놓을 수 있는 범위 */
    private static final int REACH = 4000;
    /** 매듭을 잡을 수 있는 거리 */
    private static final int GRAB = 4;

    private static final int NEXT = 0xFFE9D8AE;
    private static final int INSIDE = 0xFFB98CF0;
    private static final int FADED = 0xFF9A8666;

    private final Screen parent;
    /** 스크롤의 마법은 고칠 수 없다. */
    private final boolean editable;
    private final List<Node> initial;
    /** 맨 앞은 시작 조각이다. */
    private final List<Node> nodes;
    private int selected;
    private double panX;
    private double panY;
    private boolean panning;
    /** 선을 끌고 있는 조각. 없으면 -1 */
    private int wire = -1;
    private boolean wireInside;
    private double wireX;
    private double wireY;

    private final List<Card> cards = new ArrayList<>();
    private EditBox amount;
    private MagicButton delete;

    NodeScreen(RuneScreen parent, List<Node> nodes) {
        this(parent, Component.translatable("gui.pangch-magic-mod.nodes"), nodes, true);
    }

    /** 스크롤에 담긴 마법을 보여 준다. */
    NodeScreen(ScrollScreen parent, Component name, List<Node> nodes) {
        this(parent, name, nodes, false);
    }

    private NodeScreen(Screen parent, Component title, List<Node> nodes, boolean editable) {
        super(title);
        this.parent = parent;
        this.editable = editable;
        initial = nodes;
        this.nodes = new ArrayList<>(nodes);
    }

    @Override
    protected void init() {
        Node.Kind[] kinds = Node.Kind.values();
        // 시작 조각은 이미 놓여 있다.
        for (int i = 1; editable && kinds[i].craftable(); i++) addRenderableWidget(new Choice(kinds[i], i - 1));
        amount = new EditBox(font, PALETTE + 12, height - 22, 50, 12, Component.translatable("gui.pangch-magic-mod.amount"));
        amount.setBordered(false);
        amount.setTextShadow(false);
        amount.setTextColor(OpenBook.INK);
        amount.setMaxLength(9);
        amount.setResponder(this::setAmount);
        addRenderableWidget(amount);
        Component remove = Component.translatable("gui.pangch-magic-mod.delete_node");
        delete = addRenderableWidget(new MagicButton(PALETTE + 68, height - 26, Piece.BOOKMARK, Piece.BOOKMARK_HIGHLIGHTED,
                Piece.BOOKMARK, false, Component.literal("×"), () -> remove, button -> delete()));
        addRenderableWidget(new MagicButton(width - 10 - Piece.BUTTON.width, height - 27, Piece.BUTTON,
                Piece.BUTTON_HIGHLIGHTED, Piece.BUTTON_DISABLED, false, CommonComponents.GUI_DONE, () -> CommonComponents.GUI_DONE, button -> onClose()));
        cards.clear();
        for (int i = 0; i < nodes.size(); i++) cards.add(addWidget(new Card(i)));
        select(selected);
    }

    // ---- 고치기 ----

    private void select(int index) {
        selected = index;
        Node node = nodes.get(index);
        amount.setVisible(editable && node.kind().adjustable);
        amount.setValue(node.amount());
        delete.setVisible(editable && index != 0);
    }

    /** 범위를 벗어난 수는 붉게 보이고 조각에는 들어가지 않는다. */
    private void setAmount(String text) {
        Node node = nodes.get(selected);
        if (!node.kind().adjustable) return;
        double value;
        try {
            value = Double.parseDouble(text);
        } catch (NumberFormatException e) {
            value = -1;
        }
        boolean valid = value >= 0 && value <= node.kind().max;
        amount.setTextColor(valid ? OpenBook.INK : 0xFFB02020);
        if (valid) nodes.set(selected, node.withValue(value));
    }

    /** 고른 조각의 안쪽이 비어 있으면 안쪽에, 아니면 바로 뒤에 끼워 넣는다. */
    private void add(Node.Kind kind) {
        if (nodes.size() == Node.MAX_NODES) return;
        Node from = nodes.get(selected);
        boolean inside = hasRoom(from);
        int x = from.x() + (inside ? Node.INDENT : 0);
        int y = (inside ? from.y() : lowest(from.y(), from.inside())) + Node.ROW;
        boolean taken = false;
        for (Node node : nodes) taken |= Math.abs(node.x() - x) < W && Math.abs(node.y() - y) < H;
        // 자리가 없으면 그 아래를 모두 한 칸 내린다.
        if (taken) nodes.replaceAll(node -> Math.abs(node.x() - x) < W && node.y() > y - H ? node.at(node.x(), node.y() + Node.ROW) : node);
        int index = nodes.size();
        from = nodes.get(selected);
        nodes.add(Node.of(kind, x, y).linked(inside ? -1 : from.next(), -1));
        nodes.set(selected, inside ? from.linked(from.next(), index) : from.linked(index, from.inside()));
        selected = index;
        reveal();
        rebuildWidgets();
    }

    /** 안쪽에 아직 이은 조각이 없는지 */
    private static boolean hasRoom(Node node) {
        return node.kind().hasInside() && node.inside() == -1;
    }

    /** 이어진 조각들 가운데 가장 아래의 자리 */
    private int lowest(int y, int index) {
        if (index == -1) return y;
        Node node = nodes.get(index);
        return lowest(lowest(Math.max(y, node.y()), node.inside()), node.next());
    }

    /** 고른 조각이 보이게 책상을 움직인다. */
    private void reveal() {
        Node node = nodes.get(selected);
        panX = Math.clamp(panX, node.x() + W + MARGIN * 2 - (width - PALETTE), node.x());
        panY = Math.clamp(panY, node.y() + H + MARGIN * 2 - (height - BAR), node.y());
    }

    /** 앞뒤의 조각을 서로 잇는다. 안쪽에 있던 조각은 책상에 남는다. */
    private void delete() {
        if (selected == 0 || !editable) return;
        int gone = selected;
        int after = nodes.get(gone).next();
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            if (node.next() == gone || node.inside() == gone) selected = i;
            nodes.set(i, node.linked(without(gone, node.next() == gone ? after : node.next()), without(gone, node.inside() == gone ? after : node.inside())));
        }
        nodes.remove(gone);
        selected = selected == gone ? 0 : without(gone, selected);
        rebuildWidgets();
    }

    private static int without(int gone, int index) {
        return index > gone ? index - 1 : index;
    }

    /** 끌던 선을 조각에 잇거나, 빈 곳에 놓아 끊는다. 시작이나 자기 앞의 조각에 이으면 끝없이 돌게 되므로 막는다. */
    private void connect(int to) {
        if (to == 0 || contains(to, wire)) return;
        if (to != -1) {
            nodes.replaceAll(node -> node.linked(node.next() == to ? -1 : node.next(), node.inside() == to ? -1 : node.inside()));
        }
        Node from = nodes.get(wire);
        nodes.set(wire, wireInside ? from.linked(from.next(), to) : from.linked(to, from.inside()));
    }

    /** root에서 이어진 조각 가운데 target이 있는지 */
    private boolean contains(int root, int target) {
        return root != -1 && (root == target || contains(nodes.get(root).next(), target) || contains(nodes.get(root).inside(), target));
    }

    // ---- 입력 ----

    private int x(int index) {
        return PALETTE + MARGIN + nodes.get(index).x() - (int) panX;
    }

    private int y(int index) {
        return MARGIN + nodes.get(index).y() - (int) panY;
    }

    private boolean onDesk(double x, double y) {
        return x >= PALETTE && y < height - BAR;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean desk = event.isLeftMouse() && onDesk(event.x(), event.y());
        for (int i = nodes.size() - 1; desk && editable && i >= 0; i--) {
            boolean next = near(event, x(i) + W / 2, y(i) + H);
            if (!next && !(nodes.get(i).kind().hasInside() && near(event, x(i) + W, y(i) + H / 2))) continue;
            wire = i;
            wireInside = !next;
            wireX = event.x();
            wireY = event.y();
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        panning = desk;
        return desk;
    }

    private static boolean near(MouseButtonEvent event, int x, int y) {
        return Math.abs(event.x() - x) <= GRAB && Math.abs(event.y() - y) <= GRAB;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (wire != -1) {
            wireX = event.x();
            wireY = event.y();
            return true;
        }
        if (panning) {
            panX = Math.clamp(panX - dx, -REACH, REACH);
            panY = Math.clamp(panY - dy, -REACH, REACH);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        panning = false;
        if (wire == -1) return super.mouseReleased(event);
        int to = -1;
        for (int i = 0; i < cards.size(); i++) if (cards.get(i).isMouseOver(event.x(), event.y())) to = i;
        // 매듭을 누르기만 한 것은 끊는 것이 아니다.
        boolean moved = !near(event, x(wire) + (wireInside ? W : W / 2), y(wire) + (wireInside ? H / 2 : H));
        if (to != wire && moved) connect(to);
        wire = -1;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (!onDesk(x, y)) return super.mouseScrolled(x, y, scrollX, scrollY);
        panX = Math.clamp(panX - scrollX * Node.ROW, -REACH, REACH);
        panY = Math.clamp(panY - scrollY * Node.ROW, -REACH, REACH);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_DELETE && getFocused() != amount) {
            delete();
            return true;
        }
        return super.keyPressed(event);
    }

    // ---- 그리기 ----

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        Desk.wood(graphics);
        Desk.sheet(graphics, 2, 2, PALETTE - 6, height - 4);
        Desk.sheet(graphics, PALETTE, height - BAR + 2, width - PALETTE - 2, BAR - 4);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        graphics.enableScissor(PALETTE - 3, 0, width, height - BAR);
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            if (node.next() != -1 && !(wire == i && !wireInside)) thread(graphics, i, false, x(node.next()) + W / 2, y(node.next()));
            if (node.inside() != -1 && !(wire == i && wireInside)) thread(graphics, i, true, x(node.inside()) + W / 2, y(node.inside()));
        }
        for (Card card : cards) card.extractRenderState(graphics);
        if (wire != -1) thread(graphics, wire, wireInside, (int) wireX, (int) wireY);
        graphics.disableScissor();
        super.extractRenderState(graphics);
        if (!editable) graphics.textWithWordWrap(font, title, 10, 12, PALETTE - 22, OpenBook.INK, false);

        Node node = nodes.get(selected);
        Component text = node.kind().description();
        if (editable && node.kind().adjustable) {
            text = text.copy().append(" ").append(Component.translatable("gui.pangch-magic-mod.up_to", node.withValue(node.kind().max).amount()));
            Piece.LINE.draw(graphics, PALETTE + 10, height - 12, 54, false, 0xFFFFFFFF);
        }
        graphics.textWithWordWrap(font, text, PALETTE + 10, height - BAR + 7, width - PALETTE - 22, OpenBook.INK, false);
    }

    /** 조각의 매듭에서 다른 조각의 위쪽 가운데까지 꺾인 실을 그린다. */
    private void thread(GuiGraphicsExtractor graphics, int from, boolean inside, int toX, int toY) {
        int color = inside ? INSIDE : NEXT;
        int startX = x(from) + (inside ? W : W / 2), startY = y(from) + (inside ? H / 2 : H);
        int above = toY - 4;
        if (!inside && above >= startY) {
            graphics.verticalLine(startX, startY, above, color);
            graphics.horizontalLine(startX, toX, above, color);
        } else {
            // 오른쪽으로 나와서 위나 아래로 돌아간다.
            int side = Math.max(startX + (inside ? 4 : 0), inside ? 0 : x(from) + W + 4);
            int out = inside ? startY : startY + 3;
            if (!inside) graphics.verticalLine(startX, startY, out, color);
            graphics.horizontalLine(startX, side, out, color);
            graphics.verticalLine(side, out, above, color);
            graphics.horizontalLine(side, toX, above, color);
        }
        graphics.verticalLine(toX, above, toY, color);
    }

    @Override
    public void onClose() {
        if (parent instanceof RuneScreen book && !nodes.equals(initial)) book.setNodes(nodes);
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

    /** 왼쪽 종이에 적힌 조각의 이름. 누르면 책상에 놓인다. */
    private final class Choice extends AbstractButton {

        private final Node.Kind kind;

        Choice(Node.Kind kind, int index) {
            super(10 + index % PALETTE_COLUMNS * PALETTE_COLUMN, 12 + index / PALETTE_COLUMNS * PALETTE_ROW, PALETTE_COLUMN - 1, PALETTE_ROW, kind.displayName());
            this.kind = kind;
            Rune rune = kind.rune();
            active = rune == null || Growth.knows(minecraft.player, rune);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            add(kind);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            if (active && isHighlighted()) graphics.fill(getX() - 2, getY(), getRight() - 1, getBottom(), 0x50B98227);
            graphics.text(font, getMessage(), getX(), getY() + 1, active ? OpenBook.INK : FADED, false);
            if (!isHovered()) return;
            Component text = active ? kind.description()
                    : kind.rune().lockedName();
            graphics.setTooltipForNextFrame(font.split(text, 180), graphics.mouseX(), graphics.mouseY());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** 책상 위의 조각. 끌어서 옮기고, 아래 매듭은 다음 조각으로, 오른쪽 매듭은 안쪽 조각으로 이어진다. */
    private final class Card extends AbstractButton {

        private final int index;
        private double grabX;
        private double grabY;

        Card(int index) {
            super(0, 0, W, H, CommonComponents.EMPTY);
            this.index = index;
        }

        @Override
        public int getX() {
            return x(index);
        }

        @Override
        public int getY() {
            return y(index);
        }

        @Override
        public Component getMessage() {
            Node node = nodes.get(index);
            return node.kind().adjustable ? Component.empty().append(node.kind().displayName()).append(" " + node.amount()) : node.kind().displayName();
        }

        /** 종이 밑으로 들어간 부분은 누를 수 없다. */
        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return onDesk(mouseX, mouseY) && super.isMouseOver(mouseX, mouseY);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            super.onClick(event, doubleClick);
            grabX = event.x() - nodes.get(index).x();
            grabY = event.y() - nodes.get(index).y();
        }

        @Override
        public void onPress(InputWithModifiers input) {
            select(index);
        }

        @Override
        protected void onDrag(MouseButtonEvent event, double dx, double dy) {
            nodes.set(index, nodes.get(index).at(Math.clamp((int) Math.round(event.x() - grabX), -REACH, REACH), Math.clamp((int) Math.round(event.y() - grabY), -REACH, REACH)));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            Node node = nodes.get(index);
            // 시작에서 이어지지 않은 조각은 실행되지 않으므로 흐리게 보인다.
            int tint = contains(0, index) ? 0xFFFFFFFF : 0xFF9A9A9A;
            int x = getX(), y = getY();
            Desk.card(graphics, x, y, index == selected || isFocused(), tint);
            Rune rune = node.kind().rune();
            if (rune != null) MagicCircle.drawRune(graphics, rune, x + 9, y + H / 2f, 6, 0, 1);
            graphics.text(font, getMessage(), x + (rune == null ? 6 : 18), y + 4, OpenBook.INK, false);
            graphics.fill(x + W / 2 - 2, y + H - 1, x + W / 2 + 3, y + H + 2, NEXT);
            if (node.kind().hasInside()) graphics.fill(x + W - 1, y + H / 2 - 2, x + W + 2, y + H / 2 + 3, INSIDE);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
