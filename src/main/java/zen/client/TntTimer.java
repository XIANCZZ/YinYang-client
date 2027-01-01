package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.util.math.Vec3d;

/** The seconds left over each lit TNT you can see. */
final class TntTimer {
	private static final double RANGE = 40.0;

	private TntTimer() {
	}

	static void render(DrawContext context, float tickProgress) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ZenConfig.isOn(Feature.TNT_TIMER) || client.world == null || client.player == null) return;
		Projection view = null;
		for (Entity entity : client.world.getEntities()) {
			if (!(entity instanceof TntEntity tnt) || tnt.squaredDistanceTo(client.player) > RANGE * RANGE
					|| !client.player.canSee(tnt)) continue;
			if (view == null) view = Projection.of(context);
			Vec3d at = tnt.getLerpedPos(tickProgress);
			Projection.Point point = view.project(at.x, at.y + 1.35, at.z);
			if (point == null) continue;

			double seconds = Math.max(0, tnt.getFuse() - tickProgress) / 20.0;
			String label = String.format(java.util.Locale.ROOT, "%.1fs", seconds);
			int color = seconds < 1.0 ? Ui.BAD : seconds < 2.0 ? Ui.WARN : Ui.TEXT;
			double width = Ui.width(label, true, 0.9F) + 12;
			Ui.rrect(context, point.x() - width / 2, point.y() - 13, width, 13, 6.5, 0xC00C0B0F);
			Ui.drawCentered(context, label, point.x(), point.y() - 10.4, color, true, 0.9F);
		}
	}
}
