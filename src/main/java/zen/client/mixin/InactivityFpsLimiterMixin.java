package zen.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zen.client.Feature;
import zen.client.ZenConfig;

/** Lower frame rates where nobody needs high ones. The game's own limit still applies if it is lower. */
@Mixin(InactivityFpsLimiter.class)
public class InactivityFpsLimiterMixin {
	@Inject(method = "update", at = @At("RETURN"), cancellable = true)
	private void zen$calm(CallbackInfoReturnable<Integer> cir) {
		MinecraftClient client = MinecraftClient.getInstance();
		int limit = cir.getReturnValueI();
		if (ZenConfig.isOn(Feature.MENU_FPS) && client.world == null) limit = Math.min(limit, 60);
		if (ZenConfig.isOn(Feature.BACKGROUND_FPS) && !client.isWindowFocused()) limit = Math.min(limit, 30);
		cir.setReturnValue(limit);
	}
}
