package com.nettakrim.signed_paintings.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nettakrim.signed_paintings.SignedPaintingsClient;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// TODO: 26.4 fix dragging sliders
@Mixin(EditBox.class)
public class EditBoxMixin {
    @Shadow
    private int cursorPos;

    @Shadow
    private int highlightPos;

    @WrapOperation(method = "keyPressed", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/EditBox;insertText(Ljava/lang/String;)V", ordinal = 0))
    private void multiLinePaste(EditBox instance, String input, Operation<Void> original) {
        if (instance instanceof AbstractSignEditScreen.SignLineEditBox) {
            SignedPaintingsClient.currentSignEdit.screen.signedPaintings$paste(input, cursorPos, highlightPos, true);
        } else {
            original.call(instance, input);
        }
    }
}
