package zen.client.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.Pool;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zen.client.Feature;
import zen.client.MotionBlur;
import zen.client.Waypoints;
import zen.client.ZenClient;
import zen.client.ZenConfig;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Shadow
	@Final
	private Pool pool;

	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void zen$zoom(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
		// changingFov is false for the held item, which should not zoom.
		if (!changingFov) return;
		float zoom = ZenClient.smoothZoom();
		if (zoom > 1.001F) cir.setReturnValue(cir.getReturnValueF() / zoom);
		Waypoints.fov = cir.getReturnValueF();
	}

	@Inject(method = "renderWorld", at = @At("HEAD"))
	private void zen$still(RenderTickCounter tickCounter, CallbackInfo ci) {
		Waypoints.shake.identity();
		Waypoints.shakeDone = false;
	}

	@Inject(method = "renderHand", at = @At("HEAD"))
	private void zen$worldDone(float tickProgress, boolean sleeping, Matrix4f positionMatrix, CallbackInfo ci) {
		Waypoints.shakeDone = true;
	}

	@Inject(method = "tiltViewWhenHurt", at = @At("RETURN"))
	private void zen$tilt(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
		if (!Waypoints.shakeDone) Waypoints.shake.set(matrices.peek().getPositionMatrix());
	}

	@Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
	private void zen$noBob(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
		if (ZenConfig.isOn(Feature.NO_VIEW_BOB)) ci.cancel();
	}

	@Inject(method = "showFloatingItem", at = @At("HEAD"), cancellable = true)
	private void zen$noTotemFlash(ItemStack item, CallbackInfo ci) {
		if (ZenConfig.isOn(Feature.NO_TOTEM_ANIMATION) && item.isOf(Items.TOTEM_OF_UNDYING)) ci.cancel();
	}

	@Inject(method = "bobView", at = @At("RETURN"))
	private void zen$bob(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
		if (!Waypoints.shakeDone) Waypoints.shake.set(matrices.peek().getPositionMatrix());
	}

	@Inject(method = "renderWorld", at = @At("TAIL"))
	private void zen$motionBlur(RenderTickCounter tickCounter, CallbackInfo ci) {
		MotionBlur.render(pool);
	}

	@Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
	private void zen$noHurtCam(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
		if (ZenConfig.isOn(Feature.NO_HURT_CAM)) ci.cancel();
	}
}
