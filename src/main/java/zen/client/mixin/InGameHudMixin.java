package zen.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Feature;
import zen.client.ZenConfig;

@Mixin(InGameHud.class)
public class InGameHudMixin {
	@Inject(method = "renderOverlay", at = @At("HEAD"), cancellable = true)
	private void zen$noPumpkin(DrawContext context, Identifier texture, float opacity, CallbackInfo ci) {
		if (ZenConfig.isOn(Feature.NO_PUMPKIN) && texture.getPath().contains("pumpkinblur")) ci.cancel();
	}
}
