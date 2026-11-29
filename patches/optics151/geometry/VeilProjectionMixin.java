package net.campstudio.renaissance.optics;
import net.minecraft.client.renderer.ShaderInstance;import org.spongepowered.asm.mixin.Mixin;
/** Post-apply plugin connects Veil's merged recompile method, without changing Veil's jar. */
@Mixin(value=ShaderInstance.class,priority=800) public class VeilProjectionMixin{}
