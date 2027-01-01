package zen.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.ClickCounter;
import zen.client.Feature;
import zen.client.ZenClient;
import zen.client.ZenConfig;

@Mixin(Mouse.class)
public class MouseMixin {
	@Inject(method = "onMouseButton", at = @At("HEAD"))
	private void zen$countClick(long window, MouseInput input, int action, CallbackInfo ci) {
		if (action != GLFW.GLFW_PRESS || MinecraftClient.getInstance().currentScreen != null) return;
		if (input.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) ClickCounter.LEFT.click();
		if (input.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) ClickCounter.RIGHT.click();
	}

	@Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
	private void zen$scrollZoom(long window, double horizontal, double vertical, CallbackInfo ci) {
		if (vertical == 0 || MinecraftClient.getInstance().currentScreen != null) return;
		if (!ZenConfig.isOn(Feature.ZOOM) || !ZenConfig.isOn(Feature.SCROLL_ZOOM)) return;
		if (!ZenClient.zooming()) return;

		float factor = vertical > 0 ? 1.25F : 0.8F;
		ZenClient.zoomLevel = Math.clamp(ZenClient.zoomLevel * factor, 1.5F, 30.0F);
		ci.cancel(); // keep the hotbar slot from changing
	}
}
