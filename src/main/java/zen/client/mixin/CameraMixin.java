package zen.client.mixin;

import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Freelook;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	// Turn the camera just before it is pushed back into third person.
	@Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;clipToSpace(F)F"))
	private void zen$freelook(CallbackInfo ci) {
		if (Freelook.active()) setRotation(Freelook.yaw(), Freelook.pitch());
	}

	// First person has no third person step, so the turn is applied at the end.
	@Inject(method = "update", at = @At("TAIL"))
	private void zen$freelookFirstPerson(CallbackInfo ci) {
		if (Freelook.active() && Freelook.firstPerson()) setRotation(Freelook.yaw(), Freelook.pitch());
	}
}
