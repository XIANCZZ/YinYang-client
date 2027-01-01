package zen.client.mixin;

import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zen.client.Feature;
import zen.client.ZenConfig;

@Mixin(World.class)
public class WorldMixin {
	@Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
	private void zen$clearWeather(float tickProgress, CallbackInfoReturnable<Float> cir) {
		// Client side only, so a singleplayer server still has real weather.
		if (((World) (Object) this).isClient() && ZenConfig.isOn(Feature.CLEAR_WEATHER)) {
			cir.setReturnValue(0.0F);
		}
	}
}
