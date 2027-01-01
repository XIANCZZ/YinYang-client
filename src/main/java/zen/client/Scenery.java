package zen.client;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The pictures behind the menus: four scenes that come with Zen, or your own from
 * config/zen/backgrounds. They are shown in turn, each fading into the next.
 */
public final class Scenery {
	public static final String[] NAMES = {"Slideshow", "Snow camp", "Autumn field", "Bamboo forest", "Sunset lake"};
	private static final String[] BUILT_IN = {"snow", "autumn", "bamboo", "lake"};
	private static final double SHOW = 14.0;
	private static final double FADE = 1.6;
	private static final int KEPT = 3;

	/** One picture on the graphics card. */
	record Picture(GpuTexture texture, GpuTextureView view, float aspect) {
		void close() {
			view.close();
			texture.close();
		}
	}

	/** What to draw now: two pictures, how far the second has faded in, and how close each is. */
	record Frame(Picture from, Picture to, float fade, float zoomFrom, float zoomTo) {
	}

	private static final Map<String, Picture> LOADED = new LinkedHashMap<>(8, 0.75F, true);
	private static final Set<String> BROKEN = new HashSet<>();
	private static final long STARTED = System.nanoTime();
	private static int skipped;
	private static List<String> own = List.of();
	private static long ownCheckedAt;

	private Scenery() {
	}

	public static Path folder() {
		return FabricLoader.getInstance().getConfigDir().resolve("zen").resolve("backgrounds");
	}

	/** Makes the folder for your own pictures, with a note saying what it is for. */
	public static Path makeFolder() {
		Path folder = folder();
		try {
			Files.createDirectories(folder);
			Path note = folder.resolve("put pictures here.txt");
			if (!Files.exists(note)) {
				Files.writeString(note, "Put .png or .jpg pictures in this folder and YinYang shows them behind its menus.\n");
			}
		} catch (IOException e) {
			System.err.println("[Zen] Could not make " + folder + ": " + e);
		}
		return folder;
	}

	/** Moves on to the next picture at once. */
	public static void next() {
		skipped++;
	}

	private static List<String> ownPictures() {
		long now = System.currentTimeMillis();
		if (now - ownCheckedAt < 3000) return own;
		ownCheckedAt = now;
		List<String> found = new ArrayList<>();
		if (Files.isDirectory(folder())) {
			try (Stream<Path> files = Files.list(folder())) {
				files.filter(file -> {
					String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
					return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg");
				}).sorted().forEach(file -> {
					String key = "file:" + file.getFileName();
					if (!BROKEN.contains(key)) found.add(key);
				});
			} catch (IOException e) {
				System.err.println("[Zen] Could not list your backgrounds: " + e);
			}
		}
		own = found;
		return own;
	}

	private static List<String> playlist() {
		if (ZenConfig.ownPictures()) {
			List<String> mine = ownPictures();
			if (!mine.isEmpty()) return mine;
		}
		int choice = ZenConfig.scene();
		if (choice > 0) return List.of(BUILT_IN[choice - 1]);
		return List.of(BUILT_IN);
	}

	/** The frame for this moment, or null when no picture can be read. */
	static Frame current() {
		List<String> list = playlist();
		double time = (System.nanoTime() - STARTED) / 1.0e9;
		if (list.size() == 1) {
			Picture only = picture(list.getFirst());
			float zoom = (float) (1.05 + 0.025 * Math.sin(time * 0.08));
			return only == null ? null : new Frame(only, only, 0, zoom, zoom);
		}
		double turn = time / SHOW + skipped;
		int index = (int) Math.floorMod((long) Math.floor(turn), (long) list.size());
		double phase = (turn - Math.floor(turn)) * SHOW;
		double fade = Math.clamp((phase - (SHOW - FADE)) / FADE, 0.0, 1.0);
		Picture from = picture(list.get(index));
		Picture to = fade > 0 ? picture(list.get((index + 1) % list.size())) : from;
		if (from == null) from = to;
		if (to == null) to = from;
		if (from == null) return null;
		float zoomFrom = (float) (1.03 + 0.0045 * (phase + FADE));
		float zoomTo = (float) (1.03 + 0.0045 * Math.max(0, phase - (SHOW - FADE)));
		return new Frame(from, to, (float) (fade * fade * (3 - 2 * fade)), zoomFrom, zoomTo);
	}

	private static Picture picture(String key) {
		Picture known = LOADED.get(key);
		if (known != null) return known;
		if (BROKEN.contains(key)) return null;
		try {
			Picture made = upload(read(key));
			LOADED.put(key, made);
			var oldest = LOADED.entrySet().iterator();
			while (LOADED.size() > KEPT && oldest.hasNext()) {
				Map.Entry<String, Picture> entry = oldest.next();
				entry.getValue().close();
				oldest.remove();
			}
			return made;
		} catch (IOException | RuntimeException e) {
			BROKEN.add(key);
			ownCheckedAt = 0;
			System.err.println("[Zen] Could not read the background " + key + ": " + e);
			return null;
		}
	}

	private static byte[] read(String key) throws IOException {
		if (key.startsWith("file:")) {
			Path file = folder().resolve(key.substring(5));
			if (Files.size(file) > 40_000_000) throw new IOException("the picture is larger than 40 MB");
			return Files.readAllBytes(file);
		}
		var resource = MinecraftClient.getInstance().getResourceManager()
				.getResource(Identifier.of("zen", "scenes/" + key + ".jpg"))
				.orElseThrow(() -> new IOException("missing from the jar"));
		try (InputStream in = resource.getInputStream()) {
			return in.readAllBytes();
		}
	}

	private static Picture upload(byte[] bytes) throws IOException {
		ByteBuffer encoded = MemoryUtil.memAlloc(bytes.length);
		ByteBuffer pixels = null;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			encoded.put(bytes).flip();
			IntBuffer width = stack.mallocInt(1);
			IntBuffer height = stack.mallocInt(1);
			IntBuffer channels = stack.mallocInt(1);
			if (!STBImage.stbi_info_from_memory(encoded, width, height, channels)) throw new IOException("not a picture");
			GpuDevice device = RenderSystem.getDevice();
			int most = device.getMaxTextureSize();
			if (width.get(0) > most || height.get(0) > most) throw new IOException("the picture is too large");
			pixels = STBImage.stbi_load_from_memory(encoded, width, height, channels, 4);
			if (pixels == null) throw new IOException(STBImage.stbi_failure_reason());
			int w = width.get(0);
			int h = height.get(0);
			// Usage bits: 1 copy target, 4 readable by shaders.
			GpuTexture texture = device.createTexture("zen scene", 1 | 4, TextureFormat.RGBA8, w, h, 1, 1);
			device.createCommandEncoder().writeToTexture(texture, pixels, NativeImage.Format.RGBA, 0, 0, 0, 0, w, h);
			return new Picture(texture, device.createTextureView(texture), w / (float) h);
		} finally {
			if (pixels != null) STBImage.stbi_image_free(pixels);
			MemoryUtil.memFree(encoded);
		}
	}
}
