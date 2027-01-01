package zen.client.mixin;

import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import zen.client.Feature;
import zen.client.ZenConfig;
import zen.client.Ui;

@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
	// The only int argument of drawBlockOutline is its ARGB color.
	@ModifyVariable(method = "drawBlockOutline", at = @At("HEAD"), argsOnly = true)
	private int zen$outlineColor(int color) {
		if (!ZenConfig.isOn(Feature.BLOCK_OUTLINE)) return color;
		return (Ui.accent() & 0xFFFFFF) | 0xB0000000;
	}
}
