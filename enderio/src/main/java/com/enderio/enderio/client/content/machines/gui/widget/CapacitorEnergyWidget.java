package com.enderio.enderio.client.content.machines.gui.widget;

import net.minecraft.client.renderer.RenderPipelines;
import com.enderio.enderio.content.machines.MachinesLang;
import com.enderio.enderio.foundation.io.energy.IMachineEnergyStorage;
import com.enderio.enderio.init.EIOItems;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.enderio.core.common.transfer.IEnergyStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class CapacitorEnergyWidget extends EnergyWidget {
    public static final ItemStack CAPACITOR = new ItemStack(EIOItems.BASIC_CAPACITOR.get());
    private final Supplier<Boolean> cap;

    public CapacitorEnergyWidget(int x, int y, int width, int height, Supplier<IEnergyStorage> storageSupplier, Supplier<Boolean> cap) {
        super(x, y, width, height, storageSupplier);
        this.cap = cap;
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (!cap.get()) {
            renderCapacitor(guiGraphics);

            if (isHoveredOrFocused()) {
                renderCapacitorTooltip(guiGraphics, mouseX, mouseY);
            }
            return;
        }
        super.extractWidgetRenderState(guiGraphics, mouseX, mouseY, partialTick);
    }

    public void renderCapacitorTooltip(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        List<Component> list = new ArrayList<>();
        list.add(MachinesLang.NOCAP_TITLE.withStyle(ChatFormatting.DARK_AQUA));
        String[] split = MachinesLang.NOCAP_DESC.getString().split("\n");
        for (String s :split) {
            list.add(Component.literal(s.stripLeading().stripTrailing()));
        }

        PoseStack pose = guiGraphics.pose();
        pose.pushMatrix();
        pose.translate(0,0,1);
        guiGraphics.setComponentTooltipForNextFrame(minecraft.font, list, mouseX, mouseY);
        pose.popMatrix();
    }

    public void renderCapacitor(GuiGraphicsExtractor guiGraphics) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        
        long tick = level.getGameTime() % 90;

        int heightModifier = (int) Math.round(Math.sin(level.getGameTime() * 0.05) * 12);
        guiGraphics.fakeItem(CAPACITOR, x - 4, y + height/2 - 8 + heightModifier);

        //noinspection IntegerDivisionInFloatingPointContext
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, WIDGETS, x, y + height/2 + 6, 160 + tick / 10 * 9, 128, width, height, 256, 256);
        RenderSystem.setShaderColor(1,1,1, 100/255f);
        RenderSystem.enableBlend();
        guiGraphics.fakeItem(CAPACITOR, x - 4, y + height/2 + 25);
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1,1,1, 1);

    }
}
