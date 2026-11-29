package com.artem.dryline.client.mixin;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Adjusts only vanilla block-light lookup, not skylight, propagation or camera exposure. */
@Mixin(LightTexture.class)
public abstract class VanillaBlockLightMixin {
    @Redirect(method="updateLightTexture", at=@At(value="INVOKE", target="Lnet/minecraft/client/renderer/LightTexture;getBrightness(Lnet/minecraft/world/level/dimension/DimensionType;I)F", ordinal=1), require=1)
    private float renaissance$nearLight(DimensionType dimension, int level) {
        float vanilla=LightTexture.getBrightness(dimension,level);
        // QA switch is process-local and absent from normal launcher arguments.
        if(Boolean.getBoolean("renaissance.light.qa.disable"))return vanilla;
        float near=Math.max(0,Math.min(1,(level-6)/8.0f));
        near=near*near*(3-2*near);
        double t=(System.nanoTime()%100_000_000_000L)*1.0e-9;
        float shimmer=(float)(.065*Math.sin(t*25.0)+.025*Math.sin(t*59.0));
        return vanilla*(1+.50f*near)*(1+shimmer*near);
    }
}
