package com.enderio.enderio.client.content.filters.redstone;

import net.minecraft.client.input.CharacterEvent;
import com.enderio.enderio.client.foundation.widgets.DyeColorPickerWidget;
import com.enderio.enderio.content.conduits.ConduitLang;
import com.enderio.enderio.content.filters.FiltersLang;
import com.enderio.enderio.content.filters.redstone.RedstoneCountFilterMenu;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class RedstoneCountFilterScreen extends RedstoneFilterScreen<RedstoneCountFilterMenu> {

    public RedstoneCountFilterScreen(RedstoneCountFilterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(new DyeColorPickerWidget(this.leftPos + 15, this.topPos + CONTENT_TOP,
                getMenu().getFilter()::getChannel, getMenu()::setChannel, ConduitLang.REDSTONE_CHANNEL));

        EditBox widget = new EditBox(this.font, this.leftPos + 60, this.topPos + CONTENT_TOP, 60, 20,
                Component.literal("" + getMenu().getFilter().getMaxCount())) {
            @Override
            public boolean charTyped(CharacterEvent event) {
                return Character.isDigit(event.codepoint()) && super.charTyped(event);
            }
        };
        widget.setValue("" + getMenu().getFilter().getMaxCount());
        addRenderableWidget(widget);
        addRenderableWidget(Button.builder(FiltersLang.GUI_CONFIRM, button -> getMenu().setCount(widget.getValue()))
                .pos(this.leftPos + 60, this.topPos + CONTENT_TOP + 21)
                .size(60, 20)
                .build());
    }
}
