package zen.client;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/*
 * Cape cloth from Velo Client, https://github.com/velo345/velo-client.
 * Copyright (c) 2026 Velo Client Contributors. MIT License, in full in assets/zen/licenses/velo-client.txt.
 */

/** A sheet of points hung from the shoulders, swinging with gravity, wind and your own movement. */
final class ClothCape {
	static final int COLS = 9;
	static final int ROWS = 15;
	static final float WIDTH = 0.625F;
	static final float LENGTH = 1.0F;
	static final float BACK = 0.134375F;
	private static final float STEP = 0.008333334F;
	private static final float STIFFNESS = 0.6F;
	private static final float DAMPING = 0.9F;
	private static final float WIND = 0.5F;
	private static final int ITERATIONS = 4;
	private static final float TURN_INERTIA = 0.25F;
	private static final float REL_DAMP = 8.0F;
	private static final float VERTICAL_FOLLOW = 0.65F;
	private final float[] px = new float[135];
	private final float[] py = new float[135];
	private final float[] pz = new float[135];
	private final float[] ox = new float[135];
	private final float[] oy = new float[135];
	private final float[] oz = new float[135];
	private final float[] nx = new float[135];
	private final float[] ny = new float[135];
	private final float[] nz = new float[135];
	private final float[] fx = new float[135];
	private final float[] fy = new float[135];
	private final float[] fz = new float[135];
	private long lastFrameNanos;
	private final Vector3f scratchGravity = new Vector3f();
	private final Vector3f scratchWind = new Vector3f();
	private final float dx = 0.078125F;
	private final float dy = 0.071428575F;
	private final float diag = (float)Math.sqrt(0.011205557F);
	private final int seed;
	private final Matrix3f worldFromBody = new Matrix3f();
	private final Matrix3f bodyFromWorld = new Matrix3f();
	private double ax;
	private double ay;
	private double az;
	private boolean framed;
	private long lastNanos;
	private float time;
	private float lastStep = 0.008333334F;
	private final float[] rowSin1 = new float[15];
	private final float[] rowCos1 = new float[15];
	private final float[] rowSin2 = new float[15];
	private final float[] rowCos2 = new float[15];
	private final float[] colSin1 = new float[9];
	private final float[] colCos1 = new float[9];
	private final float[] colSin2 = new float[9];
	private final float[] colCos2 = new float[9];
	private static final int[] LA;
	private static final int[] LB;
	private static final float[] LREST;
	private static final float[] LSTIFF;
	private static final float[] LWA;
	private static final float[] LWB;

	ClothCape(int seed) {
		this.seed = seed;
		rest();
	}

	private void rest() {
		for (int r = 0; r < 15; r++) {
			for (int c = 0; c < 9; c++) {
				int i = r * 9 + c;
				px[i] = ox[i] = -0.3125F + c * 0.078125F;
				py[i] = oy[i] = r * 0.071428575F * 0.99F;
				pz[i] = oz[i] = 0.134375F + r * 0.071428575F * 0.12F;
			}
		}

		normals();
	}

	void frame(Matrix3f turned, double originX, double originY, double originZ) {
		long now = System.nanoTime();
		double jump = (originX - ax) * (originX - ax) + (originY - ay) * (originY - ay) + (originZ - az) * (originZ - az);
		if (framed && (jump > 16.0 || now - lastNanos > 1000000000L)) {
			framed = false;
		}

		Matrix3f newBodyFromWorld = new Matrix3f(turned).invert();
		if (framed) {
			Vector3f v = new Vector3f();
			float tx = (float)(ax - originX);
			float ty = (float)(ay - originY);
			float tz = (float)(az - originZ);
			Matrix3f m = new Matrix3f(newBodyFromWorld).mul(worldFromBody);
			Quaternionf turn = m.getNormalizedRotation(new Quaternionf());
			new Quaternionf().slerp(turn, 0.25F).get(m);
			Vector3f t = newBodyFromWorld.transform(new Vector3f(tx, ty, tz));
			Vector3f follow = newBodyFromWorld.transform(new Vector3f(0.0F, (float)(originY - ay) * 0.65F, 0.0F));
			float frameDt = lastFrameNanos == 0L ? 0.0F : (float)(now - lastFrameNanos) / 1.0E9F;

			for (int i = 9; i < px.length; i++) {
				float bx = px[i];
				float by = py[i];
				float bz = pz[i];
				m.transform(v.set(px[i], py[i], pz[i])).add(t);
				px[i] = v.x;
				py[i] = v.y;
				pz[i] = v.z;
				m.transform(v.set(ox[i], oy[i], oz[i])).add(t);
				ox[i] = v.x;
				oy[i] = v.y;
				oz[i] = v.z;
				px[i] = px[i] + follow.x;
				py[i] = py[i] + follow.y;
				pz[i] = pz[i] + follow.z;
				ox[i] = ox[i] + follow.x;
				oy[i] = oy[i] + follow.y;
				oz[i] = oz[i] + follow.z;
				if (frameDt > 5.0E-4F && frameDt < 0.25F) {
					fx[i] = (bx - px[i]) / frameDt;
					fy[i] = (by - py[i]) / frameDt;
					fz[i] = (bz - pz[i]) / frameDt;
				}
			}
		} else {
			rest();
			lastNanos = now;
		}

		lastFrameNanos = now;
		worldFromBody.set(turned);
		bodyFromWorld.set(newBodyFromWorld);
		ax = originX;
		ay = originY;
		az = originZ;
		framed = true;
	}

	/** Moves the cloth on to now. {@code legBack} is how far the legs swing back, in radians. */
	void simulate(float legBack) {
		long now = System.nanoTime();
		float elapsed = Math.min(0.1F, (float)(now - lastNanos) / 1.0E9F);
		if (elapsed < 0.0015F) return;
		lastNanos = now;
		int steps = Math.max(1, Math.min(10, Math.round(elapsed / STEP)));
		float h = elapsed / steps;
		float air = 0.5F + WIND;
		float bend = 0.4F + 0.5F * STIFFNESS;
		float drag = 0.5F + 1.4F * (1.0F - DAMPING);
		Vector3f gravity = bodyFromWorld.transform(scratchGravity.set(0.0F, -9.8F, 0.0F));
		Vector3f wind = bodyFromWorld.transform(windAt(time + elapsed, scratchWind));

		for (int s = 0; s < steps; s++) {
			time += h;
			integrate(h, gravity, wind, air, drag);

			for (int it = 0; it < ITERATIONS; it++) {
				constrain(bend);
				collide(legBack);
			}
		}

		normals();
	}

	private Vector3f windAt(float t, Vector3f out) {
		float k = seed * 0.37F;
		float heading = t * 0.07F + k;
		float gust = 0.55F + 0.45F * (float)(Math.sin(t * 0.9F + k) * Math.sin(t * 0.37F + 2.0F * k));
		float strength = 0.5F * gust * gust;
		return out.set((float)Math.cos(heading) * strength, 0.15F * (float)Math.sin(t * 1.7F + k), (float)Math.sin(heading) * strength);
	}

	private void integrate(float h, Vector3f gravity, Vector3f wind, float air, float drag) {
		float h2 = h * h;

		for (int r = 0; r < 15; r++) {
			double a1 = time * 9.0F - r * 0.7F + seed;
			double a2 = time * 14.0F - r * 1.1F;
			rowSin1[r] = (float)Math.sin(a1);
			rowCos1[r] = (float)Math.cos(a1);
			rowSin2[r] = (float)Math.sin(a2);
			rowCos2[r] = (float)Math.cos(a2);
		}

		for (int c = 0; c < 9; c++) {
			colSin1[c] = (float)Math.sin(c * 0.35F);
			colCos1[c] = (float)Math.cos(c * 0.35F);
			colSin2[c] = (float)Math.sin(-c * 0.6F);
			colCos2[c] = (float)Math.cos(-c * 0.6F);
		}

		float carry = Math.min(2.0F, h / lastStep) * 0.992F;
		float prevStep = lastStep;
		lastStep = h;

		for (int r = 1; r < 15; r++) {
			float hem = r / 14.0F;

			for (int c = 0; c < 9; c++) {
				int i = r * 9 + c;
				float vx = (px[i] - ox[i]) / prevStep;
				float vy = (py[i] - oy[i]) / prevStep;
				float vz = (pz[i] - oz[i]) / prevStep;
				float rx = vx - wind.x;
				float ry = (vy - wind.y) * 0.5F;
				float rz = vz - wind.z;
				float speed = (float)Math.sqrt(rx * rx + ry * ry + rz * rz);
				float n = rx * nx[i] + ry * ny[i] + rz * nz[i];
				float k = air * (0.42F * Math.min(Math.abs(n), 6.0F) + 0.05F);
				float axx = gravity.x - k * n * nx[i] - drag * rx - 8.0F * (vx - fx[i]);
				float ayy = gravity.y - k * n * ny[i] - drag * ry - 8.0F * (vy - fy[i]);
				float azz = gravity.z - k * n * nz[i] - drag * rz - 8.0F * (vz - fz[i]);
				float wave = rowSin1[r] * colCos1[c]
					+ rowCos1[r] * colSin1[c]
					+ 0.4F * (rowSin2[r] * colCos2[c] + rowCos2[r] * colSin2[c]);
				float flutter = air * Math.min(speed, 7.0F) * hem * hem * 0.35F * wave;
				axx += flutter * nx[i];
				ayy += flutter * ny[i];
				azz += flutter * nz[i];
				float x = px[i];
				float y = py[i];
				float z = pz[i];
				px[i] = px[i] + ((px[i] - ox[i]) * carry + axx * h2);
				py[i] = py[i] + ((py[i] - oy[i]) * carry + ayy * h2);
				pz[i] = pz[i] + ((pz[i] - oz[i]) * carry + azz * h2);
				ox[i] = x;
				oy[i] = y;
				oz[i] = z;
			}
		}

		for (int c = 0; c < 9; c++) {
			px[c] = ox[c] = -0.3125F + c * 0.078125F;
			py[c] = oy[c] = 0.0F;
			pz[c] = oz[c] = 0.134375F;
		}
	}

	private void constrain(float bend) {
		int k = 0;

		for (int n = LA.length; k < n; k++) {
			int a = LA[k];
			int b = LB[k];
			float ex = px[b] - px[a];
			float ey = py[b] - py[a];
			float ez = pz[b] - pz[a];
			float d2 = ex * ex + ey * ey + ez * ez;
			if (!(d2 < 1.0E-12F)) {
				float d = (float)Math.sqrt(d2);
				float stiff = LSTIFF[k];
				float diff = (stiff != stiff ? bend : stiff) * (d - LREST[k]) / d;
				float wa = LWA[k] * diff;
				float wb = LWB[k] * diff;
				px[a] += ex * wa;
				py[a] += ey * wa;
				pz[a] += ez * wa;
				px[b] -= ex * wb;
				py[b] -= ey * wb;
				pz[b] -= ez * wb;
			}
		}
	}

	/**
	 * Keeps the cloth behind the body. Unlike the original it is only ever pushed back, never through
	 * to the front, so a sudden sneak or turn cannot leave the cape hidden inside you.
	 */
	private void collide(float legBack) {
		float lean = (float)Math.sin(Math.max(0.0F, legBack));
		float halfW = 0.34F;

		for (int i = 9; i < px.length; i++) {
			float y = py[i];
			if (y < 0.0F || y > 1.5F || Math.abs(px[i]) >= halfW) continue;
			float back = y <= 0.75F ? BACK : BACK + lean * (y - 0.75F);
			if (pz[i] >= back) continue;
			pz[i] = back;
			ox[i] += (px[i] - ox[i]) * 0.3F;
			oy[i] += (py[i] - oy[i]) * 0.3F;
			oz[i] += (pz[i] - oz[i]) * 0.3F;
		}
	}

	private void normals() {
		for (int r = 0; r < 15; r++) {
			for (int c = 0; c < 9; c++) {
				int i = r * 9 + c;
				int l = r * 9 + Math.max(0, c - 1);
				int rr = r * 9 + Math.min(8, c + 1);
				int u = Math.max(0, r - 1) * 9 + c;
				int d = Math.min(14, r + 1) * 9 + c;
				float ux = px[rr] - px[l];
				float uy = py[rr] - py[l];
				float uz = pz[rr] - pz[l];
				float vx = px[d] - px[u];
				float vy = py[d] - py[u];
				float vz = pz[d] - pz[u];
				float cx = uy * vz - uz * vy;
				float cy = uz * vx - ux * vz;
				float cz = ux * vy - uy * vx;
				float len = (float)Math.sqrt(cx * cx + cy * cy + cz * cz);
				if (len < 1.0E-7F) {
					nx[i] = 0.0F;
					ny[i] = 0.0F;
					nz[i] = 1.0F;
				} else {
					nx[i] = cx / len;
					ny[i] = cy / len;
					nz[i] = cz / len;
				}
			}
		}
	}

	/** A point of the cloth at a place across (0 to 1) and down (0 to 1), in its own space. */
	Vector3f point(double across, double down, Vector3f out) {
		return sample(px, py, pz, across, down, out);
	}

	/** Which way the cloth faces at that place. */
	Vector3f normal(double across, double down, Vector3f out) {
		return sample(nx, ny, nz, across, down, out);
	}

	private static Vector3f sample(float[] x, float[] y, float[] z, double across, double down, Vector3f out) {
		double gx = Math.clamp(across, 0.0, 1.0) * (COLS - 1);
		double gy = Math.clamp(down, 0.0, 1.0) * (ROWS - 1);
		int c = Math.min((int)gx, COLS - 2);
		int r = Math.min((int)gy, ROWS - 2);
		float fx = (float)(gx - c);
		float fy = (float)(gy - r);
		int i = r * COLS + c;
		return out.set(bilinear(x, i, fx, fy), bilinear(y, i, fx, fy), bilinear(z, i, fx, fy));
	}

	private static float bilinear(float[] v, int i, float fx, float fy) {
		float top = v[i] + (v[i + 1] - v[i]) * fx;
		float bottom = v[i + COLS] + (v[i + COLS + 1] - v[i + COLS]) * fx;
		return top + (bottom - top) * fy;
	}

	static {
		float sx = 0.078125F;
		float sy = 0.071428575F;
		float sd = (float)Math.sqrt(sx * sx + sy * sy);
		List<float[]> links = new ArrayList<>();

		for (int r = 0; r < 15; r++) {
			for (int c = 0; c < 9; c++) {
				int i = r * 9 + c;
				if (c + 1 < 9) {
					links.add(new float[]{i, i + 1, sx, 1.0F});
				}

				if (r + 1 < 15) {
					links.add(new float[]{i, i + 9, sy, 1.0F});
					if (c + 1 < 9) {
						links.add(new float[]{i, i + 9 + 1, sd, 0.6F});
						links.add(new float[]{i + 1, i + 9, sd, 0.6F});
					}
				}

				if (c + 2 < 9) {
					links.add(new float[]{i, i + 2, 2.0F * sx, Float.NaN});
				}

				if (r + 2 < 15) {
					links.add(new float[]{i, i + 18, 2.0F * sy, Float.NaN});
				}
			}
		}

		links.removeIf(lx -> lx[0] < 9.0F && lx[1] < 9.0F);
		int n = links.size();
		LA = new int[n];
		LB = new int[n];
		LREST = new float[n];
		LSTIFF = new float[n];
		LWA = new float[n];
		LWB = new float[n];

		for (int k = 0; k < n; k++) {
			float[] l = links.get(k);
			int a = (int)l[0];
			int b = (int)l[1];
			boolean pinA = a < 9;
			boolean pinB = b < 9;
			LA[k] = a;
			LB[k] = b;
			LREST[k] = l[2];
			LSTIFF[k] = l[3];
			LWA[k] = pinA ? 0.0F : (pinB ? 1.0F : 0.5F);
			LWB[k] = pinB ? 0.0F : (pinA ? 1.0F : 0.5F);
		}
	}
}
