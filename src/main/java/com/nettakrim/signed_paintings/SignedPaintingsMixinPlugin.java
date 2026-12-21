package com.nettakrim.signed_paintings;

import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;

public class SignedPaintingsMixinPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.contains("mixin.compat.sodium.")) {
            return FabricLoader.getInstance().isModLoaded("sodium");
        }

        return true;
    }
}
