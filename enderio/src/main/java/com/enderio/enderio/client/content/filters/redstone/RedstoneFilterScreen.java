package com.enderio.enderio.client.content.filters.redstone;

import com.enderio.core.client.gui.screen.EIOScreen;
import com.enderio.core.client.gui.widgets.IconButton;
import com.enderio.enderio.EnderIO;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.joml.Vector2i;

/**
 * The common layout of the redstone filter screens, matching the other filter screens: the filter's name as the title,
 * the "Inventory" label and the back button in the frame the background has for it. Redstone filters are only
 * configured from the hand, so going back closes the screen (like the other filters opened from the hand).
 */
public abstract class RedstoneFilterScreen<T extends AbstractContainerMenu> extends EIOScreen<T> {

    private static final Vector2i BG_SIZE = new Vector2i(183, 201);
    private static final Identifier BG_TEXTURE = EnderIO.rl("textures/gui/40/item_filter.png");
    private static final Identifier BACK_SPRITE = EnderIO.rl("icon/back");

    /** Top of the widgets below the title. */
    protected static final int CONTENT_TOP = 30;

    protected RedstoneFilterScreen(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, true, BG_SIZE);

        this.titleLabelX = 28;
        this.titleLabelY = 14;
        this.inventoryLabelX = 14;
        this.inventoryLabelY = 108;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(new IconButton(getGuiLeft() + 3, getGuiTop() + 3, 16, 16, BACK_SPRITE, null, this::onClose));
    }

    @Override
    public Identifier getBackgroundImage() {
        return BG_TEXTURE;
    }

    @Override
    protected Vector2i getBackgroundImageSize() {
        return BG_SIZE;
    }
}
