package zen.client.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.ObjectAllocator;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.CameraBlur;
import zen.client.CustomSky;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import zen.client.Feature;
import zen.client.ZenConfig;
import zen.client.Ui;

@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
	@Shadow
	@Final
	private DefaultFramebufferSet framebufferSet;

	@Inject(method = "renderSky", at = @At("TAIL"))
	private void zen$sky(FrameGraphBuilder builder, Camera camera, GpuBufferSlice fog, CallbackInfo ci) {
		CustomSky.add(builder, camera, framebufferSet);
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void zen$camera(ObjectAllocator allocator, RenderTickCounter tickCounter, boolean outline, Camera camera,
							Matrix4f view, Matrix4f projection, Matrix4f frustum, GpuBufferSlice fog, Vector4f fogColor,
							boolean sky, CallbackInfo ci) {
		CameraBlur.capture(view, projection, ((CameraAccessor) camera).zen$pos());
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void zen$cameraBlur(ObjectAllocator allocator, RenderTickCounter tickCounter, boolean outline, Camera camera,
								Matrix4f view, Matrix4f projection, Matrix4f frustum, GpuBufferSlice fog, Vector4f fogColor,
								boolean sky, CallbackInfo ci) {
		CameraBlur.render(allocator);
	}

	// The only int argument of drawBlockOutline is its ARGB color.
	@ModifyVariable(method = "drawBlockOutline", at = @At("HEAD"), argsOnly = true)
	private int zen$outlineColor(int color) {
		if (!ZenConfig.isOn(Feature.BLOCK_OUTLINE)) return color;
		return (Ui.accent() & 0xFFFFFF) | 0xB0000000;
	}
}
