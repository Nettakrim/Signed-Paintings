package com.nettakrim.signed_paintings.rendering;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;

public class NativeImageTextureProvider extends ExternalTextureProvider {
    public NativeImageTextureProvider(@NonNull Identifier identifier, @NonNull NativeImage nativeImage) {
        super(TextureResources.from2dImage(identifier::toString, nativeImage));
    }

    @Override
    public void releaseTexture(@NonNull TextureHandle texture) {
        ((TextureResources)texture).close();
    }
}
