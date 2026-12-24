package com.ultramega.stepcrafter.common.mixin;

import com.ultramega.stepcrafter.common.stepcrafter.preview.StepCraftingPreviewScreen;
import com.ultramega.stepcrafter.common.support.MaintainableClientTooltipComponent;
import com.ultramega.stepcrafter.common.support.MaintainableResourceHint;
import com.ultramega.stepcrafter.common.support.MaintainingResource;
import com.ultramega.stepcrafter.common.support.ResourceMinMaxAmount;

import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.repository.ResourceRepository;
import com.refinedmods.refinedstorage.common.Platform;
import com.refinedmods.refinedstorage.common.api.grid.view.GridResource;
import com.refinedmods.refinedstorage.common.autocrafting.preview.AutocraftingRequest;
import com.refinedmods.refinedstorage.common.grid.AbstractGridContainerMenu;
import com.refinedmods.refinedstorage.common.grid.AutocraftableResourceHint;
import com.refinedmods.refinedstorage.common.grid.screen.AbstractGridScreen;
import com.refinedmods.refinedstorage.common.support.stretching.AbstractStretchingScreen;
import com.refinedmods.refinedstorage.common.support.widget.TextMarquee;

import java.util.List;
import javax.annotation.Nullable;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static com.ultramega.stepcrafter.common.StepCrafterIdentifierUtil.createStepCrafterTranslation;

@Mixin(AbstractGridScreen.class)
public abstract class MixinAbstractGridScreen<T extends AbstractGridContainerMenu> extends AbstractStretchingScreen<T> {
    // Same approach as the "Craft" text: only the hovered slot scrolls, so it needs its own state
    @Unique
    private final TextMarquee stepcrafter$scrollingStockText = stepcrafter$createStockTextMarquee();
    @Unique
    private final TextMarquee stepcrafter$stockText = stepcrafter$createStockTextMarquee();

    @Shadow(remap = false)
    private int currentGridSlotIndex;
    @Shadow(remap = false)
    @Final
    private TextMarquee scrollingCraftText;
    @Shadow(remap = false)
    @Final
    private TextMarquee craftText;

    protected MixinAbstractGridScreen(final T menu,
                                      final Inventory playerInventory,
                                      final TextMarquee title) {
        super(menu, playerInventory, title);
    }

    // Refined Storage still has the unused pre-2.0.10 overloads of renderResourceWithAmount and renderAmount, which are matched first without a descriptor.
    // The descriptors contain Minecraft classes, so these injections have to be remapped
    @Inject(
        method = "renderResourceWithAmount(Lnet/minecraft/client/gui/GuiGraphics;IILcom/refinedmods/refinedstorage/common/api/grid/view/GridResource;FZ)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void renderResourceWithAmount(final GuiGraphics graphics,
                                          final int slotX,
                                          final int slotY,
                                          final GridResource resource,
                                          final float partialTicks,
                                          final boolean hovering,
                                          final CallbackInfo ci) {
        if (!this.stepcrafter$getMaintainingResources(this.getMenu().getRepository(), resource).isEmpty()) {
            if (!resource.isAutocraftable(this.getMenu().getRepository())) {
                AbstractGridScreen.renderSlotBackground(
                    graphics,
                    slotX,
                    slotY,
                    false,
                    MaintainableResourceHint.MAINTAINABLE.getColor()
                );
            } else {
                stepcrafter$renderHalfSlotBackground(
                    graphics,
                    slotX,
                    slotY,
                    true,
                    AutocraftableResourceHint.AUTOCRAFTABLE.getColor()
                );
                stepcrafter$renderHalfSlotBackground(
                    graphics,
                    slotX,
                    slotY,
                    false,
                    MaintainableResourceHint.MAINTAINABLE.getColor()
                );
            }

            resource.render(graphics, slotX, slotY);
            this.renderAmount(graphics, slotX, slotY, resource, partialTicks, hovering);
            ci.cancel();
        }
    }

    @Inject(method = "mouseClicked(DDI)Z", at = @At("HEAD"), cancellable = true)
    private void stepcrafter$mouseClicked(final double mouseX,
                                          final double mouseY,
                                          final int clickedButton,
                                          final CallbackInfoReturnable<Boolean> cir) {
        if (!Screen.hasAltDown()) {
            return;
        }

        final GridResource resource = this.getCurrentGridResource();
        if (resource == null) {
            return;
        }

        if (!this.stepcrafter$getMaintainingResources(this.getMenu().getRepository(), resource).isEmpty()) {
            this.stepcrafter$tryStartRequesting(resource);
        }

        cir.setReturnValue(true);
    }

    @Inject(
        method = "renderAmount(Lnet/minecraft/client/gui/GuiGraphics;IILcom/refinedmods/refinedstorage/common/api/grid/view/GridResource;FZ)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void stepcrafter$renderStockText(final GuiGraphics graphics,
                                             final int slotX,
                                             final int slotY,
                                             final GridResource resource,
                                             final float partialTicks,
                                             final boolean hovering,
                                             final CallbackInfo ci) {
        // If the resource is also Autocraftable the "Craft" text will be currently replaced
        final ResourceRepository<GridResource> repository = this.getMenu().getRepository();
        if (resource.getAmount(repository) != 0) {
            return;
        }
        final List<ResourceMinMaxAmount> resources = this.stepcrafter$getMaintainingResources(repository, resource);
        if (resources.isEmpty()) {
            return;
        }
        final TextMarquee text;
        if (resources.stream().anyMatch(ResourceMinMaxAmount::isMaintained)) {
            text = hovering ? this.stepcrafter$scrollingStockText : this.stepcrafter$stockText;
        } else {
            text = hovering ? this.scrollingCraftText : this.craftText;
        }
        text.updateStateAndRender(graphics, slotX, slotY, this.font, hovering, partialTicks);
        ci.cancel();
    }

    @Inject(method = "renderRows", at = @At("TAIL"), remap = false)
    private void stepcrafter$resetStockText(final GuiGraphics graphics,
                                            final int x,
                                            final int y,
                                            final int topHeight,
                                            final int rows,
                                            final int mouseX,
                                            final int mouseY,
                                            final float partialTicks,
                                            final CallbackInfo ci) {
        if (this.currentGridSlotIndex == -1) {
            this.stepcrafter$scrollingStockText.resetState();
        }
    }

    @Inject(
        method = "renderHoveredResourceTooltip",
        at = @At(
            value = "INVOKE",
            target = "Lcom/refinedmods/refinedstorage/common/Platform;renderTooltip(Lnet/minecraft/client/gui/GuiGraphics;Ljava/util/List;II)V"
        )
    )
    private void renderHoveredResourceTooltip(final GuiGraphics graphics,
                                              final int mouseX,
                                              final int mouseY,
                                              final GridResource resource,
                                              final CallbackInfo ci,
                                              @Local(name = "processedLines") final List<ClientTooltipComponent> processedLines,
                                              @Local(name = "amount") final long amount) {
        int insertIndex = processedLines.size();
        if (amount > 0) {
            final List<ClientTooltipComponent> hints = resource.getExtractionHints(this.getMenu().getCarried(), this.getMenu().getRepository());
            if (!hints.isEmpty() && processedLines.size() >= hints.size()) {
                insertIndex = processedLines.size() - hints.size();
            }
        }

        if (!this.stepcrafter$getMaintainingResources(this.getMenu().getRepository(), resource).isEmpty()) {
            processedLines.add(insertIndex, MaintainableClientTooltipComponent.altClickToStepCraft());
        }

        for (final ResourceMinMaxAmount maintainingResource : this.stepcrafter$getMaintainingResources(this.getMenu().getRepository(), resource)) {
            if (maintainingResource.isMaintained()) {
                processedLines.add(MaintainableClientTooltipComponent.maintaining(maintainingResource.minAmount(), maintainingResource.maxAmount()));
            }
        }
    }

    @Unique
    private List<ResourceMinMaxAmount> stepcrafter$getMaintainingResources(final ResourceRepository<GridResource> repository, final GridResource resource) {
        if (repository instanceof MaintainingResource maintainingResource && resource instanceof AbstractGridResourceInvoker<?> resourceInvoker) {
            return maintainingResource.stepcrafter$getMaintainingResources(resourceInvoker.stepcrafter$getResource());
        }
        return List.of();
    }

    @Unique
    private static TextMarquee stepcrafter$createStockTextMarquee() {
        return new TextMarquee(
            createStepCrafterTranslation("gui", "grid.stock"),
            16,
            0xFFFFFFFF,
            true,
            (Minecraft.getInstance().isEnforceUnicode() || Platform.INSTANCE.getConfig().getGrid().isLargeFont())
                ? TextMarquee.Style.NORMAL_SLOT
                : TextMarquee.Style.SMALL_SLOT
        );
    }

    @Unique
    private static void stepcrafter$renderHalfSlotBackground(final GuiGraphics graphics,
                                                             final int slotX,
                                                             final int slotY,
                                                             final boolean left,
                                                             final int color) {
        graphics.fill(
            slotX + (left ? 0 : 8),
            slotY,
            slotX + (left ? 8 : 16),
            slotY + 16,
            color
        );
    }

    @Unique
    private boolean stepcrafter$tryStartRequesting(final GridResource resource) {
        final ResourceAmount request = resource.getAutocraftingRequest();
        if (request == null) {
            return false;
        }
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return false;
        }
        final Inventory inventory = minecraft.player.getInventory();
        minecraft.setScreen(new StepCraftingPreviewScreen(
            this,
            inventory,
            AutocraftingRequest.of(request)
        ));
        return true;
    }

    @Shadow(remap = false)
    protected abstract void renderAmount(GuiGraphics graphics, int slotX, int slotY, GridResource resource, float partialTicks, boolean hovering);

    @Shadow(remap = false)
    @Nullable
    public abstract GridResource getCurrentGridResource();
}
