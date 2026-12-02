package de.qomen.unsortierer;

import java.util.ArrayList;
import java.util.List;

/** Original note-block meme jingle; this is not a transcription of the Rick Astley song. */
public final class MemeMelody {
    public record Note(int instrument, int pitch, float volume) { }
    private static final int[] MELODY = {12, 19, 15, 22, -1, 19, 10, 15, 17, -1, 12, 24, 22, 17, 15, -1,
            10, 17, 14, 21, -1, 14, 19, 10, 15, 22, -1, 19, 17, 14, 12, -1};
    private MemeMelody() { }
    public static List<Note> beat(long beat) {
        List<Note> notes = new ArrayList<>();
        int step = Math.floorMod(beat, MELODY.length);
        if (MELODY[step] >= 0) notes.add(new Note(0, MELODY[step], .8F));
        if (step % 4 == 0) notes.add(new Note(1, step < 16 ? 0 : 5, .6F));
        if (step % 4 == 2) notes.add(new Note(2, 12, .45F));
        return List.copyOf(notes);
    }
    public static float pitch(int note) { return (float) Math.pow(2, (note - 12) / 12D); }
}
