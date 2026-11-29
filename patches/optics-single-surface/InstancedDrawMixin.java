package net.campstudio.renaissance.optics;
import com.artem.dryline.client.GeometryOptics;import com.mojang.blaze3d.platform.GlStateManager;import org.spongepowered.asm.mixin.Mixin;import org.spongepowered.asm.mixin.injection.*;import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(GlStateManager.class) public class InstancedDrawMixin {
 @Inject(method="_glUseProgram",at=@At("HEAD")) private static void program(int id,CallbackInfo ci){GeometryOptics.useProgram(id);}
 @Inject(method="_drawElements",at=@At("HEAD"),cancellable=true) private static void draw(int mode,int count,int type,long offset,CallbackInfo ci){if(GeometryOptics.drawElements(mode,count,type,offset))ci.cancel();}
}
