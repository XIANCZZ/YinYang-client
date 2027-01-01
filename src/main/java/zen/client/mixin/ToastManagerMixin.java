package zen.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.ZenHud;

/** Moves the game's pop ups below the keystrokes. */
@Mixin(ToastManager.class)
public class ToastManagerMixin {
	@Inject(method = "draw(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("HEAD"))
	private void zen$lower(DrawContext context, CallbackInfo ci) {
		context.getMatrices().pushMatrix();
		context.getMatrices().translate(0.0F, ZenHud.toastShift(context.getScaledWindowWidth()));
	}

	@Inject(method = "draw(Lnet/minecraft/client/gui/DrawContext;)V", at = @At("RETURN"))
	private void zen$restore(DrawContext context, CallbackInfo ci) {
		context.getMatrices().popMatrix();
	}
}
