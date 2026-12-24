package com.flansmod.warforge.api.modularui;

import com.lowdragmc.lowdraglib2.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.inventory.InventorySlots;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyPosition;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Supplier;

/**
 * WarForge menus on LDLib2 = ModularUI menus of 1.20.1 (ModularGuiStyle). Layout parity with ModularUI:
 * <ul>
 * <li>Flow: children on main axis, centred on cross axis ({@link #section}, {@link #flow}).</li>
 * <li>Text widget: as wide as its text, wrapped at parent width ({@link #fit}, {@link #wrap}).</li>
 * <li>{@code Text.BOLD} / {@code style(BOLD)} never rendered there => plain text; only inline formatting is bold.</li>
 * </ul>
 */
public final class WarForgeUiTheme {
    // Loaded by WarForgeUiThemeLoader; 0 before first client reload.
    public static int PANEL_FILL;
    public static int PANEL_BORDER;
    public static int BEVEL_LIGHT;
    public static int ACCENT;
    public static int HEADER_FILL;
    public static int HEADER_BORDER;
    public static int SECTION_FILL;
    public static int SECTION_BORDER;
    public static int INSET_FILL;
    public static int ROW_FILL;
    public static int BUTTON_FILL;
    public static int BUTTON_HIGHLIGHT_FILL;
    public static int BUTTON_DISABLED_FILL;
    public static int MAP_BACKDROP_FILL;
    public static int TEXT_PRIMARY;
    public static int TEXT_SECONDARY;
    public static int TEXT_MUTED;
    public static int TEXT_DISABLED;
    public static int TEXT_SUCCESS;
    public static int TEXT_WARNING;
    public static int TEXT_DANGER;
    public static int TEXT_HINT;
    public static int TEXT_LEADER_ACTION;
    public static int TEXT_DIM;
    public static int TEXT_OFFLINE;
    public static int TEXT_PENDING;
    public static int TEXT_BAD;
    public static int UPGRADE_STRIPE;
    public static int UPGRADE_BEFORE;
    public static int UPGRADE_AFTER;
    public static int TEXT_INFO;
    public static int DANGER_FILL;
    public static int DANGER_HOVER_FILL;
    public static int NO_FACTION_STRIPE;
    /** panelStyle = plates; else flat boxes on a vanilla panel. */
    public static boolean PLATES;

    public static final int PLATE_CUT = 3;
    public static final int CONTENT_LEFT = 12;
    public static final int HEADER_HEIGHT = 40;
    public static final int HEADER_Y = 12;
    public static final int SUBTITLE_Y = 27;
    public static final int BODY_Y = 54;
    public static final int INVENTORY_GAP = 8;
    public static final int INVENTORY_BOX_HEIGHT = 86;
    public static final int BUTTON_HEIGHT = 18;
    public static final float TITLE_FONT_SIZE = 9f * 1.15f;

    private WarForgeUiTheme() {
    }

    public static IGuiTexture fill(int argb) {
        return new ColorRectTexture(argb);
    }

    public static IGuiTexture plate(int fill, int edge) {
        return PLATES ? new PlateTexture(fill, edge, edge) : bordered(fill, edge);
    }

    public static IGuiTexture buttonPlate(int fill, int ring) {
        return PLATES ? new PlateTexture(fill, ring, HEADER_BORDER, true) : bordered(fill, HEADER_BORDER);
    }

    private static IGuiTexture bordered(int fill, int border) {
        return IGuiTexture.group(new ColorRectTexture(fill), new ColorBorderTexture(-1, border));
    }

    public static IGuiTexture outlinedPlate(int fill) {
        return buttonPlate(fill, ACCENT);
    }

    public static IGuiTexture headerBackdrop() {
        return plate(HEADER_FILL, HEADER_BORDER);
    }

    public static IGuiTexture sectionBackdrop() {
        return plate(SECTION_FILL, SECTION_BORDER);
    }

    public static IGuiTexture insetBackdrop() {
        return plate(INSET_FILL, SECTION_BORDER);
    }

    public static IGuiTexture insetBackdrop(int fill) {
        return plate(fill, SECTION_BORDER);
    }

    public static UIElement screenRoot() {
        UIElement root = new UIElement();
        root.layout(l -> l.flexDirection(FlexDirection.COLUMN).alignItems(AlignItems.CENTER));
        return root;
    }

    public static UIElement panel(int width, int height) {
        return panel(width, height, true);
    }

    /** client = false on the server: painter replaced by an empty element, same tree. */
    public static UIElement panel(int width, int height, boolean client) {
        UIElement panel = new UIElement();
        panel.layout(l -> l.width(width).height(height));
        place(panel, backdrop(client), 0, 0, width, height);
        return panel;
    }

    private static UIElement backdrop(boolean client) {
        UIElement backdrop = new UIElement();
        if (client) {
            if (!PLATES) {
                return new VanillaPanelElement();
            }
            backdrop.style(s -> s.background(plate(PANEL_FILL, PANEL_BORDER)));
        }
        return backdrop;
    }

    public static <T extends UIElement> T place(UIElement parent, T child, float x, float y, float width, float height) {
        child.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(width).height(height));
        parent.addChild(child);
        return child;
    }

    public static <T extends UIElement> T place(UIElement parent, T child, float x, float y) {
        child.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y));
        parent.addChild(child);
        return child;
    }

    public static UIElement box(int width, int height) {
        UIElement box = new UIElement();
        box.layout(l -> l.width(width).height(height).flexShrink(0));
        return box;
    }

    public static UIElement box(int width, int height, IGuiTexture background) {
        UIElement box = box(width, height);
        box.style(s -> s.background(background));
        return box;
    }

    public static UIElement headerBackdrop(UIElement panel, int width) {
        return place(panel, box(width, HEADER_HEIGHT, headerBackdrop()), 0, 0, width, HEADER_HEIGHT);
    }

    public static UIElement colorStripe(UIElement panel, int color, int height) {
        return place(panel, box(6, height, fill(0xFF000000 | (color & 0xFFFFFF))), 0, 0, 6, height);
    }

    public static UIElement flow(FlexDirection direction) {
        UIElement flow = new UIElement();
        flow.layout(l -> l.flexDirection(direction).alignItems(AlignItems.CENTER).flexShrink(0));
        return flow;
    }

    public static UIElement section(int width, int height) {
        UIElement section = flow(FlexDirection.COLUMN);
        section.layout(l -> l.width(width).height(height).paddingAll(5));
        section.style(s -> s.background(sectionBackdrop()));
        return section;
    }

    public static <T extends UIElement> T fromEnd(T child, float distance, float parentPadding) {
        child.layout(l -> l.alignSelf(AlignItems.END).marginRight(distance - parentPadding));
        return child;
    }

    public static UIElement section(UIElement panel, int x, int y, int width, int height) {
        return place(panel, section(width, height), x, y, width, height);
    }

    public static UIElement row(int width, int height) {
        UIElement row = new UIElement();
        row.layout(l -> l.flexDirection(FlexDirection.ROW).alignItems(AlignItems.CENTER).width(width).height(height).flexShrink(0));
        return row;
    }

    public static UIElement listRow(int width, int height) {
        UIElement row = row(width, height);
        row.layout(l -> l.paddingAll(3).marginBottom(2));
        row.style(s -> s.background(insetBackdrop(ROW_FILL)));
        return row;
    }

    public static ScrollerView insetList(int width, int height) {
        return insetList(width, height, insetBackdrop());
    }

    public static ScrollerView insetList(int width, int height, IGuiTexture background) {
        ScrollerView list = new ScrollerView();
        list.layout(l -> l.width(width).height(height).flexShrink(0));
        list.scrollerStyle(s -> s.horizontalScrollDisplay(ScrollDisplay.NEVER).verticalScrollDisplay(ScrollDisplay.AUTO));
        list.viewPort(v -> {
            v.layout(l -> l.paddingAll(0));
            v.style(s -> s.background(background));
        });
        list.viewContainer(c -> c.layout(l -> l.alignItems(AlignItems.CENTER).minWidthPercent(100)));
        return list;
    }

    /** LDLib2 26 slot sprite rim thicker/darker than 1.21.1; fixed 18x18 sprite matches on both. */
    private static final IGuiTexture VANILLA_SLOT = SpriteTexture.of("minecraft:textures/gui/sprites/container/slot.png");

    public static <T extends UIElement> T vanillaSlots(T element) {
        if (element instanceof ItemSlot slot) {
            slot.style(s -> s.backgroundTexture(VANILLA_SLOT));
        }
        for (UIElement child : element.getChildren()) {
            vanillaSlots(child);
        }
        return element;
    }

    public static UIElement inventoryPanel(boolean client, int gap) {
        InventorySlots inventory = vanillaSlots(new InventorySlots());
        UIElement box = new UIElement();
        box.layout(l -> l.paddingAll(5).marginTop(gap));
        UIElement backdrop = backdrop(client);
        backdrop.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(0).top(0).widthPercent(100).heightPercent(100));
        box.addChild(backdrop);
        box.addChild(inventory);
        return box;
    }

    public static Component literal(String value, int rgb, boolean bold) {
        Style style = Style.EMPTY.withColor(TextColor.fromRgb(rgb & 0xFFFFFF));
        if (bold) {
            style = style.withBold(true);
        }
        return Component.literal(value).withStyle(style);
    }

    public static Label label(Component value) {
        Label label = new Label();
        label.setValue(value);
        label.textStyle(t -> t.textShadow(false).lineSpacing(0));
        label.layout(l -> l.height(8));
        return label;
    }

    public static Label text(String value, int rgb) {
        return label(literal(value, rgb, false));
    }

    public static Label boldText(String value, int rgb) {
        return label(literal(value, rgb, true));
    }

    public static Label shadowText(String value, int rgb, boolean bold) {
        Label label = label(literal(value, rgb, bold));
        label.textStyle(t -> t.textShadow(true));
        return label;
    }

    public static Label title(String value, int rgb) {
        Label label = fit(shadowText(value, rgb, false));
        label.textStyle(t -> t.fontSize(TITLE_FONT_SIZE));
        label.layout(l -> l.height(10));
        return label;
    }

    public static Label title(UIElement panel, String value, int rgb) {
        return place(panel, title(value, rgb), CONTENT_LEFT, HEADER_Y);
    }

    public static Label subtitle(UIElement panel, Label label) {
        return place(panel, fit(label), CONTENT_LEFT, SUBTITLE_Y);
    }

    public static <T extends Label> T fit(T label) {
        label.textStyle(t -> t.adaptiveWidth(true));
        label.layout(l -> l.flexShrink(0));
        return label;
    }

    /** client = false trees are never drawn, skip the font. */
    public static Label wrap(Label label, int maxWidth, boolean client) {
        int[] size = client ? ClientText.wrappedSize(label.getText(), maxWidth) : new int[]{maxWidth, 8};
        label.textStyle(t -> t.textWrap(TextWrap.WRAP));
        label.layout(l -> l.width(size[0]).height(size[1]).flexShrink(0));
        return label;
    }

    public static Label wrap(Label label, int maxWidth) {
        return wrap(label, maxWidth, true);
    }

    public static Label scrollingText(Component value, int width) {
        Label label = label(value);
        label.layout(l -> l.width(width).flexShrink(0));
        label.textStyle(t -> t.textWrap(TextWrap.HOVER_ROLL));
        return label;
    }

    public static <T extends UIElement> T width(T element, int width) {
        element.layout(l -> l.width(width).flexShrink(0));
        return element;
    }

    public static <T extends UIElement> T tooltip(T element, String... lines) {
        Component[] components = new Component[lines.length];
        for (int i = 0; i < lines.length; i++) {
            components[i] = Component.literal(lines[i]);
        }
        return tooltip(element, components);
    }

    public static <T extends UIElement> T tooltip(T element, Component... lines) {
        element.style(s -> s.tooltips(lines));
        return element;
    }

    public static <T extends UIElement> T dynamicTooltip(T element, Supplier<List<Component>> lines) {
        Component[][] cached = new Component[1][];
        element.addEventListener(UIEvents.HOVER_TOOLTIPS, (UIEventListener) event -> {
            if (cached[0] == null) {
                cached[0] = lines.get().toArray(new Component[0]);
            }
            if (cached[0].length == 0) {
                return;
            }
            event.hoverTooltips = (event.hoverTooltips == null ? HoverTooltips.empty() : event.hoverTooltips)
                    .append(cached[0]);
        });
        return element;
    }

    private static Button button(String label, int width, int height, int textColor) {
        Button button = new Button();
        button.setText(Component.literal(label));
        // The TEXT_* colours are RGB. Before 1.21.6 text drew them opaque; 26.x reads a zero alpha as invisible.
        button.textStyle(t -> t.textColor(0xFF000000 | textColor).textShadow(true));
        button.layout(l -> l.width(width).height(height).flexShrink(0));
        return button;
    }

    private static Button skin(Button button, IGuiTexture base, IGuiTexture hover, IGuiTexture pressed) {
        button.buttonStyle(s -> s.baseTexture(base).hoverTexture(hover).pressedTexture(pressed));
        return button;
    }

    private static Button skin(Button button, int fill, int hoverFill) {
        return skin(button, buttonPlate(fill, HEADER_BORDER), outlinedPlate(hoverFill), outlinedPlate(darken(hoverFill)));
    }

    private static int darken(int argb) {
        int r = (argb >> 16 & 0xFF) * 82 / 100;
        int g = (argb >> 8 & 0xFF) * 82 / 100;
        int b = (argb & 0xFF) * 82 / 100;
        return argb & 0xFF000000 | r << 16 | g << 8 | b;
    }

    public static Button actionButton(String label, int width, boolean enabled, Runnable action) {
        Button button = actionButton(label, width, enabled);
        if (enabled && action != null) {
            button.setOnClick(event -> action.run());
        }
        return button;
    }

    public static Button actionButton(String label, int width, Runnable action) {
        return actionButton(label, width, true, action);
    }

    public static Button actionButton(String label, int width, boolean enabled) {
        Button button = button(label, width, BUTTON_HEIGHT, enabled ? TEXT_PRIMARY : TEXT_DISABLED);
        if (enabled) {
            return skin(button, BUTTON_FILL, BUTTON_HIGHLIGHT_FILL);
        }
        IGuiTexture disabled = plate(BUTTON_DISABLED_FILL, HEADER_BORDER);
        return skin(button, disabled, disabled, disabled);
    }

    public static Button tabButton(String label, int width, boolean selected, Runnable action) {
        Button button = button(label, width, BUTTON_HEIGHT, selected ? TEXT_PRIMARY : TEXT_MUTED);
        skin(button, selected ? ACCENT : BUTTON_FILL, BUTTON_HIGHLIGHT_FILL);
        if (action != null) {
            button.setOnClick(event -> action.run());
        }
        return button;
    }

    public static Button dangerButton(String label, int width, int height, Runnable action) {
        Button button = button(label, width, height, TEXT_DANGER);
        skin(button, DANGER_FILL, DANGER_HOVER_FILL);
        if (height < 14) {
            button.layout(l -> l.paddingAll(0));
            button.text.layout(l -> l.marginHorizontal(0));
            button.textStyle(t -> t.fontSize(Math.max(6f, height - 1f)));
        }
        if (action != null) {
            button.setOnClick(event -> action.run());
        }
        return button;
    }

    public static Button dangerButton(String label, int width, Runnable action) {
        return dangerButton(label, width, BUTTON_HEIGHT, action);
    }

    /** Button beside a slot grid: stock grey unless PLATES. */
    public static Button sideButton(String label, int width, int height) {
        if (PLATES) {
            return actionButton(label, width, true);
        }
        Button button = button(label, width, height, TEXT_PRIMARY);
        return skin(button, bordered(0xFF6F6F6F, 0xFF000000), bordered(0xFF8C8C8C, 0xFFFFFFFF), bordered(0xFF8C8C8C, 0xFFFFFFFF));
    }

    public static Button closeButton(UIElement panel, int panelWidth, boolean client) {
        Button button = new Button();
        button.setText(Component.empty());
        button.buttonStyle(s -> s.baseTexture(IGuiTexture.EMPTY).hoverTexture(IGuiTexture.EMPTY).pressedTexture(IGuiTexture.EMPTY));
        button.layout(l -> l.paddingAll(0));
        if (client) {
            UIElement cross = new CrossElement();
            cross.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(0).top(0).width(10).height(10));
            button.addChild(cross);
        }
        return place(panel, button, panelWidth - 18, 8, 10, 10);
    }

    public static Button closeButton(UIElement panel, int panelWidth) {
        return closeButton(panel, panelWidth, true);
    }

    public static UIElement swatch(int color, int size) {
        return box(size, size, fill(0xFF000000 | (color & 0xFFFFFF)));
    }

    public static UIElement itemIcon(ItemStack stack, int size) {
        return box(size, size, new ItemStackTexture(stack));
    }
}
