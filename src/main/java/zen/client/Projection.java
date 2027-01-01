package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zen.client.mixin.CameraAccessor;

/** Turns a spot in the world into a spot on the screen, for markers and health bars. */
record Projection(Vec3d eye, double fx, double fy, double fz, double rx, double rz, double ux, double uy, double uz,
				  int width, int height, double focal) {
	/** A spot on screen, and how far in front of the camera it is. */
	record Point(double x, double y, double depth) {
	}

	static Projection of(DrawContext context) {
		Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();
		double yaw = Math.toRadians(camera.getYaw());
		double pitch = Math.toRadians(camera.getPitch());
		// Which way the camera looks, its right hand side and its top.
		double fx = -Math.sin(yaw) * Math.cos(pitch);
		double fy = -Math.sin(pitch);
		double fz = Math.cos(yaw) * Math.cos(pitch);
		double rx = -Math.cos(yaw);
		double rz = -Math.sin(yaw);
		int width = context.getScaledWindowWidth();
		int height = context.getScaledWindowHeight();
		double focal = height / 2.0 / Math.tan(Math.toRadians(Waypoints.fov) / 2.0);
		return new Projection(((CameraAccessor) camera).zen$pos(), fx, fy, fz, rx, rz,
				-rz * fy, rz * fx - rx * fz, rx * fy, width, height, focal);
	}

	/** Null when the spot is behind the camera. */
	Point project(double x, double y, double z) {
		double dx = x - eye.x;
		double dy = y - eye.y;
		double dz = z - eye.z;
		// Where it is as the camera sees it, then tipped the same way the world picture is.
		Vector3f seen = Waypoints.shake.transformPosition(new Vector3f((float) (dx * rx + dz * rz),
				(float) (dx * ux + dy * uy + dz * uz), (float) -(dx * fx + dy * fy + dz * fz)));
		double depth = -seen.z;
		if (depth <= 0.1) return null;
		return new Point(width / 2.0 + seen.x / depth * focal, height / 2.0 - seen.y / depth * focal, depth);
	}
}
