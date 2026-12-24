package com.nettakrim.signed_paintings.rendering;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.NonNull;

import java.io.IOException;

public class NativeImageTextureProvider extends TextureProvider2d {
    private final NativeImage nativeImage;

    public NativeImageTextureProvider(@NonNull NativeImage nativeImage) {
        super();
        this.nativeImage = nativeImage;
    }

    @Override
    public @NonNull TextureContents prepareState(@NonNull ResourceManager resourceManager, @NonNull Identifier identifier) throws IOException {
        return new TextureContents(nativeImage, null);
    }
}
