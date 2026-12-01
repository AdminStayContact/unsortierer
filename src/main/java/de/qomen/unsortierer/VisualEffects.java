package de.qomen.unsortierer;

/** Time-bounded visual state only; no operating-system or inventory access. */
public final class VisualEffects {
    public static final long MATRIX_MILLIS = 18_000;
    private boolean matrix, master, pumpkin, trip;
    private long matrixStart, masterUntil, pumpkinUntil, matrixSeed, tripUntil;
    private boolean updating;
    public void startMatrix(long now, long seed, boolean updating) {
        matrix = true;
        matrixStart = now;
        matrixSeed = seed;
        this.updating = updating;
    }
    public void startMaster(long now) { master = true; masterUntil = now + 20_000; }
    public void startPumpkin(long now) { pumpkin = true; pumpkinUntil = now + 60_000; }
    public void startTrip(long now) { trip = true; tripUntil = now + 60_000; }
    public boolean trip(long now) { if (trip && now - tripUntil >= 0) trip = false; return trip; }
    public boolean matrix(long now) {
        if (matrix && now - matrixStart >= MATRIX_MILLIS) matrix = false;
        return matrix;
    }
    public boolean master(long now) { if (master && now - masterUntil >= 0) master = false; return master; }
    public boolean pumpkin(long now) { if (pumpkin && now - pumpkinUntil >= 0) pumpkin = false; return pumpkin; }
    public long elapsed(long now) { return Math.max(0, now - matrixStart); }
    public long seed() { return matrixSeed; }
    public boolean updating() { return updating; }
    public void stop() { matrix = false; master = false; pumpkin = false; trip = false; }
}
