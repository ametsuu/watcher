package com.example.watcher;

import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;

public class RenderWatcher extends RenderBiped<EntityWatcher> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(WatcherMod.ID, "textures/entity/watcher.png");

    public RenderWatcher(RenderManager manager) {
        super(manager, new ModelPlayer(0.0F, false), 0.5F);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityWatcher entity) {
        return TEXTURE;
    }
}
