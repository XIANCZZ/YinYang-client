package zen.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.PostEffectProcessor;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import zen.client.mixin.PostEffectPassAccessor;
import zen.client.mixin.PostEffectProcessorAccessor;

import java.util.Map;

/** Feeds a post effect's first pass new numbers every frame: a matrix and two floats. */
final class Uniforms {
	private static final int SIZE = 80;

	private Uniforms() {
	}

	/** Returns the buffer now in use, to be handed back on the next call. */
	static GpuBuffer write(PostEffectProcessor effect, String block, GpuBuffer mine, Matrix4f matrix, float a, float b) {
		Map<String, GpuBuffer> uniforms = ((PostEffectPassAccessor) ((PostEffectProcessorAccessor) effect).zen$passes().get(0))
				.zen$uniforms();
		GpuBuffer current = uniforms.get(block);
		if (current != mine || mine == null) {
			// The game's own buffer cannot be written to, so one that can takes its place.
			mine = RenderSystem.getDevice().createBuffer(() -> "YinYang " + block,
					GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SIZE);
			GpuBuffer old = uniforms.put(block, mine);
			if (old != null) old.close();
		}
		try (MemoryStack stack = MemoryStack.stackPush()) {
			RenderSystem.getDevice().createCommandEncoder().writeToBuffer(mine.slice(),
					Std140Builder.onStack(stack, SIZE).putMat4f(matrix).putFloat(a).putFloat(b).align(16).get());
		}
		return mine;
	}
}
