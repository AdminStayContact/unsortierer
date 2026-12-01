package de.qomen.unsortierer.client;

/** Render-only marker; never changes the entity's helmet or other equipment. */
public interface TripState {
    boolean unsortierer$isMob();
    void unsortierer$setMob(boolean mob);
}
