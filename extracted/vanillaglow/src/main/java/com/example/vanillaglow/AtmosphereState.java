package com.example.vanillaglow;

/** Pure logic, no Minecraft imports: values glide toward a target so nothing "pops". */
public final class AtmosphereState {
    public float fogStart = 1f, fogEnd = 1f;      // multipliers on vanilla fog
    public float r = 1f, g = 1f, b = 1f;          // subtle color tint
    public float particleDensity = 0f;            // 0..1

    public record Target(float fogStart, float fogEnd, float r, float g, float b, float density) {}

    /** Call once per tick. speed ~0.02 = slow, smooth transition between biomes/weather. */
    public void approach(Target t, float speed) {
        fogStart += (t.fogStart() - fogStart) * speed;
        fogEnd   += (t.fogEnd()   - fogEnd)   * speed;
        r += (t.r() - r) * speed;
        g += (t.g() - g) * speed;
        b += (t.b() - b) * speed;
        particleDensity += (t.density() - particleDensity) * speed;
    }
}
