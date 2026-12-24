package com.nettakrim.signed_paintings.mixin;

import com.nettakrim.signed_paintings.*;
import com.nettakrim.signed_paintings.access.SignBlockEntityAccessor;
import com.nettakrim.signed_paintings.rendering.*;
import com.nettakrim.signed_paintings.util.ImageManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SignBlockEntity.class)
public abstract class SignBlockEntityMixin extends BlockEntity implements SignBlockEntityAccessor {
    @Shadow
    private SignText frontText;
    @Shadow
    private SignText backText;

    @Unique
    protected SignSideInfo frontInfo;

    @Unique
    protected SignSideInfo backInfo;

    @Unique
    protected SignBlockEntity entity;

    @Override
    public PaintingInfo signedPaintings$getFrontPaintingInfo() {
        return frontInfo.paintingInfo;
    }

    @Override
    public PaintingInfo signedPaintings$getBackPaintingInfo() {
        return backInfo.paintingInfo;
    }

    @Override
    public SignSideInfo signedPaintings$getSideInfo(boolean front) {
        return front ? frontInfo : backInfo;
    }

    @Override
    public boolean signedPaintings$hasSignSideInfo(SignSideInfo info) {
        return frontInfo == info || backInfo == info;
    }

    @Override
    public boolean signedPaintings$shouldHide() {
        return isValidPaintingInfo(frontInfo.paintingInfo) || isValidPaintingInfo(backInfo.paintingInfo);
    }

    @Override
    public void signedPaintings$tryRegisterRefreshOnLoadCallback() {
        if (frontInfo.paintingInfo != null) {
            frontInfo.paintingInfo.registerRefreshSectionCallback();
        }

        if (backInfo.paintingInfo != null) {
            backInfo.paintingInfo.registerRefreshSectionCallback();
        }
    }

    @Unique
    private boolean isValidPaintingInfo(PaintingInfo paintingInfo) {
        if (paintingInfo == null || !paintingInfo.isReady()) return false;
        return ImageManager.hasImage(paintingInfo.getImageIdentifier());
    }

    @Override
    public void signedPaintings$reloadIfNeeded() {
        if (frontInfo.paintingInfo != null && frontInfo.paintingInfo.needsReload()) {
            frontInfo = new SignSideInfo(frontText, null);
            frontInfo.loadPainting(true, entity, false);
        }
        if (backInfo.paintingInfo != null && backInfo.paintingInfo.needsReload()) {
            backInfo = new SignSideInfo(backText, null);
            backInfo.loadPainting(false, entity, false);
        }
    }

    public SignBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {super(type, pos, state);}

    @Inject(at = @At("TAIL"), method = "<init>(Lnet/minecraft/world/level/block/entity/BlockEntityType;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V")
    private void onInit(BlockEntityType<?> blockEntityType, BlockPos blockPos, BlockState blockState, CallbackInfo ci) {
        frontInfo = new SignSideInfo(frontText, null);
        backInfo = new SignSideInfo(backText, null);
        entity = (SignBlockEntity)(Object)this;
    }

    @Inject(at = @At("TAIL"), method = "setText")
    private void onSetText(SignText text, SignTextSlot slot, CallbackInfo ci) {
        boolean front = slot == SignTextSlot.FRONT;
        frontInfo.text = frontText;
        backInfo.text = backText;
        SignSideInfo info = (front ? frontInfo : backInfo);
        boolean valid = info.paintingInfo != null;
        if (valid) {
            valid = info.updateText();
        }

        if (!valid) {
            if (SignedPaintingsClient.currentSignEdit != null) {
                // litematica sets text before ui is loaded
                // TODO: fix properly? initialising widgets at this point mostly works, but the sign info doesnt load properly
                if (!SignedPaintingsClient.currentSignEdit.screen.signedPaintings$uiIsReady()) {
                    Minecraft.getInstance().schedule(() -> Minecraft.getInstance().setScreenAndShow(null));
                    return;
                }

                SignedPaintingsClient.currentSignEdit.screen.signedPaintings$setVisibility(false);
            }
            info.loadPainting(front, entity, true);
        }
    }

    @Inject(at = @At("TAIL"), method = "loadAdditional")
    private void onNBTRead(ValueInput input, CallbackInfo ci) {
        frontInfo.text = frontText;
        backInfo.text = backText;
        SignedPaintingsClient.info("nbt read "+ frontText.getMessages(false).getFirst().toString()+" at "+getBlockPos(), false);
        frontInfo.loadPainting(true, entity, false);
        backInfo.loadPainting(false, entity, false);
    }
}
