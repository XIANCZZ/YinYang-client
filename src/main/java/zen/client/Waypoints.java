package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Saved spots: which world they belong to, adding them and drawing their markers. */
public final class Waypoints {
	public static final String DEATH = "Death";
	private static final int DEATH_COLOR = 0xFFFF6B7A;
	private static final int[] COLORS = {0xFF5CD2FF, 0xFFFFD27A, 0xFF6EF0C4, 0xFFB794FF, 0xFFFF8FB1, 0xFFF4F6FB};

	/** The vertical field of view the last frame was drawn with, zoom included. */
	public static float fov = 70.0F;
	/**
	 * How this frame's world picture is tipped by walking and by being hit. Without it, anything
	 * pinned over a mob on the HUD wobbles while you walk.
	 */
	public static final org.joml.Matrix4f shake = new org.joml.Matrix4f();
	/** Set once the world is drawn; the hand reuses the same steps with other numbers. */
	public static boolean shakeDone;

	private Waypoints() {
	}

	/** Names the world or server, so each one keeps its own spots. Null outside a world. */
	private static String worldKey() {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null) return null;
		if (client.getServer() != null) return "world:" + client.getServer().getSaveProperties().getLevelName();
		if (client.getCurrentServerEntry() != null) {
			return "server:" + client.getCurrentServerEntry().address.toLowerCase(Locale.ROOT);
		}
		return "server:unknown";
	}

	private static String dimension() {
		return MinecraftClient.getInstance().world.getRegistryKey().getValue().getPath();
	}

	/** Every spot of this world, in any dimension. */
	public static List<Waypoint> all() {
		String key = worldKey();
		return key == null ? new ArrayList<>() : ZenConfig.waypoints(key);
	}

	public static boolean here(Waypoint point) {
		return point.dimension.equals(dimension());
	}

	/** Saves the player's position. A second spot with the same name gets a number. */
	public static void add(String name) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || worldKey() == null) return;
		List<Waypoint> list = all();
		String unique = name;
		for (int number = 2; find(list, unique) != null; number++) unique = name + " " + number;
		list.add(new Waypoint(unique, client.player.getX(), client.player.getY(), client.player.getZ(),
				dimension(), COLORS[list.size() % COLORS.length]));
		ZenConfig.save();
		ZenHud.notice(unique + " saved");
	}

	/** Keeps one spot for the latest death, replacing the older one. */
	public static void markDeath(double x, double y, double z) {
		if (!ZenConfig.isOn(Feature.WAYPOINTS) || worldKey() == null) return;
		List<Waypoint> list = all();
		list.removeIf(point -> point.name.equals(DEATH));
		list.add(new Waypoint(DEATH, x, y, z, dimension(), DEATH_COLOR));
		ZenConfig.save();
	}

	private static Waypoint find(List<Waypoint> list, String name) {
		for (Waypoint point : list) {
			if (point.name.equals(name)) return point;
		}
		return null;
	}

	public static double distance(Waypoint point) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null) return 0;
		double dx = point.x - client.player.getX();
		double dy = point.y - client.player.getY();
		double dz = point.z - client.player.getZ();
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Draws a marker over every shown spot that is in front of the camera. */
	static void renderMarkers(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ZenConfig.isOn(Feature.WAYPOINTS) || client.world == null) return;
		Projection view = Projection.of(context);
		int width = context.getScaledWindowWidth();
		int height = context.getScaledWindowHeight();

		for (Waypoint point : all()) {
			if (!point.shown || !here(point)) continue;
			Projection.Point at = view.project(point.x, point.y + 1.0, point.z);
			if (at == null) continue;
			double x = at.x();
			double y = at.y();
			if (x < 8 || x > width - 8 || y < 8 || y > height - 20 || ZenHud.overSelf(x, y, width, height)) continue;

			Ui.rrect(context, x - 5, y - 5, 10, 10, 5, Ui.withAlpha(0x000000, 0.55F));
			Ui.rrect(context, x - 3.5, y - 3.5, 7, 7, 3.5, point.color);
			String label = point.name + " \u00B7 " + Math.round(distance(point)) + "m";
			double labelWidth = Ui.width(label, true, 0.75F) + 10;
			Ui.rrect(context, x - labelWidth / 2, y + 7, labelWidth, 11, 5.5, Ui.withAlpha(0x0A0D18, 0.72F));
			Ui.drawCentered(context, label, x, y + 8.8, Ui.TEXT, true, 0.75F);
		}
	}

	/** Coloured ticks on the compass strip, pointing at each spot. */
	static void renderCompassMarks(DrawContext context, float heading, double centerX, double y, double pixelsPerDegree) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ZenConfig.isOn(Feature.WAYPOINTS) || client.player == null) return;
		for (Waypoint point : all()) {
			if (!point.shown || !here(point)) continue;
			// Compass bearing: 0 is north (negative z), 90 is east.
			float bearing = (float) Math.toDegrees(Math.atan2(point.x - client.player.getX(), client.player.getZ() - point.z));
			float diff = MathHelper.wrapDegrees(bearing - heading);
			if (Math.abs(diff) >= 84) continue;
			Ui.rrect(context, centerX + diff * pixelsPerDegree - 2.5, y - 1.5, 5, 5, 2.5, point.color);
		}
	}
}
