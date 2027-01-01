package zen.client.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Feature;
import zen.client.ZenClient;
import zen.client.ZenConfig;

@Mixin(ClientWorld.class)
public class ClientWorldMixin {
	// ordinal = 1 is the second long argument: timeOfDay.
	@ModifyVariable(method = "setTime", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private long zen$fixedTime(long timeOfDay) {
		ZenClient.realTimeOfDay = timeOfDay;
		return ZenConfig.isOn(Feature.ALWAYS_DAY) ? ZenConfig.skyTicks() : timeOfDay;
	}

	@ModifyVariable(method = "setTime", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private boolean zen$stopClock(boolean shouldTickTimeOfDay) {
		return shouldTickTimeOfDay && !ZenConfig.isOn(Feature.ALWAYS_DAY);
	}

	@Inject(method = "addBlockBreakParticles", at = @At("HEAD"), cancellable = true)
	private void zen$noBreakParticles(BlockPos pos, BlockState state, CallbackInfo ci) {
		if (ZenConfig.isOn(Feature.NO_BREAK_PARTICLES)) ci.cancel();
	}
}
