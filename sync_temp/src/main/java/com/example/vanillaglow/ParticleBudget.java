package com.example.vanillaglow;

/** Hard caps = the main reason FPS stays stable. Tune these first if FPS drops. */
public final class ParticleBudget {
    public static final int MAX_SPAWN_PER_TICK = 4;
    public static final int MAX_ALIVE = 120;
    public static final double MAX_DISTANCE = 24.0;

    private int spawnedThisTick;

    public void startTick() { spawnedThisTick = 0; }

    public boolean canSpawn(int alive, double distToCamera) {
        return spawnedThisTick < MAX_SPAWN_PER_TICK
            && alive < MAX_ALIVE
            && distToCamera <= MAX_DISTANCE;
    }

    public void onSpawn() { spawnedThisTick++; }
}
