package net.campstudio.renaissance.optics;
import com.artem.dryline.client.GeometryOptics;import com.mojang.blaze3d.shaders.*;import org.spongepowered.asm.mixin.Mixin;import org.spongepowered.asm.mixin.injection.*;import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ProgramManager.class) public class ProgramLinkMixin{
 @Inject(method="linkShader",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/platform/GlStateManager;glLinkProgram(I)V")) private static void before(Shader shader,CallbackInfo ci){GeometryOptics.beforeLink(shader);}
 @Inject(method="linkShader",at=@At("RETURN")) private static void after(Shader shader,CallbackInfo ci){GeometryOptics.afterLink(shader);}
}
