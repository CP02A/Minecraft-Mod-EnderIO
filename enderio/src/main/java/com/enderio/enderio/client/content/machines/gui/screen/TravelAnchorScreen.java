package com.enderio.enderio.client.content.machines.gui.screen;

import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import com.enderio.core.client.gui.widgets.ToggleIconButton;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.EnderIOAPI;
import com.enderio.enderio.client.content.machines.gui.screen.base.MachineScreen;
import com.enderio.enderio.content.travel.travel_anchor.TravelAnchorMenu;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public class TravelAnchorScreen extends MachineScreen<TravelAnchorMenu> {

    private static final Identifier TRAVEL_ANCHOR_BG = EnderIO.rl("textures/gui/screen/travel_anchor.png");
    private static final int WIDTH = 176;
    private static final int HEIGHT = 184;

    private EditBox nameInput;

    private static final Identifier VISIBILITY_BTNS = EnderIOAPI
            .rl("textures/gui/icons/visibility_buttons.png");

    private static final Identifier VISIBLE_BUTTON = EnderIO.rl("screen/travel_anchor/visible");
    private static final Identifier NOT_VISIBLE_BUTTON = EnderIO.rl("screen/travel_anchor/not_visible");

    public TravelAnchorScreen(TravelAnchorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        super.init();

        nameInput = new EditBox(this.font, leftPos + 25, topPos + 14, 87, 18, Component.literal("name"));
        nameInput.setCanLoseFocus(true);
        nameInput.setTextColor(0xFFFFFFFF);
        nameInput.setTextColorUneditable(0xFFFFFFFF);
        nameInput.setBordered(false);
        nameInput.setMaxLength(50);
        nameInput.setResponder(menu::setName);
        nameInput.setValue(menu.getName());
        this.addRenderableWidget(nameInput);
        nameInput.setEditable(true);

        addRenderableWidget(ToggleIconButton.of(leftPos + 150, topPos + 10, 16, 16, VISIBLE_BUTTON, NOT_VISIBLE_BUTTON,
                EIOCommonLang.VISIBLE, EIOCommonLang.NOT_VISIBLE, menu::isVisible, menu::setVisible));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, TRAVEL_ANCHOR_BG, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
    }

    @Override
    public boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
        if (nameInput.isFocused()) {
            if (nameInput.keyPressed(new KeyEvent(keyCode, scanCode, modifiers)) || nameInput.canConsumeInput()) {
                return true;
            }
        }

        return super.onKeyPressed(keyCode, scanCode, modifiers);
    }
}
