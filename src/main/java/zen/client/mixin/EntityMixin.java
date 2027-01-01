package zen.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Freelook;
import zen.client.ZenClient;
import zen.client.ZenConfig;

@Mixin(Entity.class)
public class EntityMixin {
	// Zoomed in, the same swipe would fly across the view, so the turn is slowed to match.
	@ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private double zen$steadyX(double delta) {
		return zen$steady(delta);
	}

	@ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private double zen$steadyY(double delta) {
		return zen$steady(delta);
	}

	@Unique
	private double zen$steady(double delta) {
		if ((Object) this != MinecraftClient.getInstance().player || !ZenConfig.zoomSteady()) return delta;
		float zoom = ZenClient.currentZoom();
		return zoom > 1.05F ? delta / zoom : delta;
	}

	@Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
	private void zen$freelook(double cursorDeltaX, double cursorDeltaY, CallbackInfo ci) {
		if (Freelook.active() && (Object) this == MinecraftClient.getInstance().player) {
			Freelook.turn(cursorDeltaX, cursorDeltaY);
			ci.cancel();
		}
	}
}
