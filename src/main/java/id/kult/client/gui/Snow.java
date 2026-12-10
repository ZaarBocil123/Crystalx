package id.kult.client.gui;

import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Efek salju turun sederhana. Tiap flake: x, y, kecepatan, ukuran, fase goyang. */
public class Snow {
    private final List<float[]> flakes = new ArrayList<>();
    private final Random random = new Random();
    private long last = System.currentTimeMillis();

    public void render(DrawContext ctx, int width, int height, int count, int color) {
        long now = System.currentTimeMillis();
        float dt = Math.min((now - last) / 1000f, 0.1f);
        last = now;

        while (flakes.size() < count) flakes.add(spawn(width, height, true));
        while (flakes.size() > count) flakes.remove(flakes.size() - 1);

        for (float[] f : flakes) {
            f[1] += f[2] * dt;
            f[0] += (float) Math.sin(now / 1000.0 + f[4]) * 12f * dt;
            if (f[0] < 0) f[0] += width;
            if (f[0] > width) f[0] -= width;
            if (f[1] > height) {
                float[] n = spawn(width, height, false);
                System.arraycopy(n, 0, f, 0, n.length);
            }
            int s = (int) f[3];
            ctx.fill((int) f[0], (int) f[1], (int) f[0] + s, (int) f[1] + s, color);
        }
    }

    private float[] spawn(int width, int height, boolean anywhere) {
        return new float[]{
                random.nextFloat() * width,
                anywhere ? random.nextFloat() * height : -4,
                15 + random.nextFloat() * 35,
                1 + random.nextInt(2),
                random.nextFloat() * 6.28f
        };
    }
}
