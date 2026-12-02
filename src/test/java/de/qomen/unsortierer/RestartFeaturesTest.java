package de.qomen.unsortierer;

import de.qomen.unsortierer.update.RestartCommand;
import de.qomen.unsortierer.update.ReconnectTicket;
import de.qomen.unsortierer.update.UpdateInstaller;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class RestartFeaturesTest {
    @TempDir Path temp;
    @Test
    void fabricRestartPreservesRuntimeAndGameArgumentsWithoutStaleLauncherOrQuickplay() throws Exception {
        Path javaExecutable = Path.of(System.getProperty("java.home"), "bin", "java").toRealPath();
        var plan = RestartCommand.fabric(javaExecutable, temp, List.of("-Xmx2G", "-Dmodrinth.internal.ipc.port=1234"),
                "library with spaces.jar", List.of(temp.resolve("fabric.jar")),
                new String[]{"--username","Tester","--accessToken","private-test-token","--quickPlayMultiplayer","old.example","--gameDir",temp.toString()});
        assertTrue(plan.command().contains("-Xmx2G"));
        assertTrue(plan.command().contains("net.fabricmc.loader.impl.launch.knot.KnotClient"));
        assertFalse(plan.command().contains("-Dmodrinth.internal.ipc.port=1234"));
        assertFalse(plan.command().contains("old.example"));
        assertTrue(plan.command().contains("private-test-token"));
        assertFalse(plan.toString().contains("private-test-token"));
        ByteArrayOutputStream pipe = new ByteArrayOutputStream();
        plan.writeTo(pipe);
        var decoded = UpdateInstaller.readLaunch(new ByteArrayInputStream(pipe.toByteArray()));
        assertEquals(plan.command(), decoded.command());
        assertFalse(decoded.toString().contains("private-test-token"));
        assertThrows(Exception.class, () -> UpdateInstaller.readLaunch(new ByteArrayInputStream(new byte[4])));
    }
    @Test
    void reconnectTicketRequiresMatchingInstalledVersionExpiresAndIsConsumedOnce() throws Exception {
        Path directory = temp.resolve(".unsortierer-updates");
        Files.createDirectories(directory);
        Path ticket = directory.resolve("reconnect.properties");
        Properties data = new Properties();
        data.setProperty("job","job-test.properties"); data.setProperty("version","1.3.1");
        data.setProperty("created","1000"); data.setProperty("address","[::1]:25565"); data.setProperty("name","Test");
        Files.writeString(directory.resolve("job-test.properties.done"),"installed");
        try (var output=Files.newOutputStream(ticket)) {data.store(output,"test");}
        assertEquals("[::1]:25565",ReconnectTicket.consume(temp,"1.3.1",2000).orElseThrow().address());
        assertTrue(ReconnectTicket.consume(temp,"1.3.1",2001).isEmpty());
        try (var output=Files.newOutputStream(ticket)) {data.store(output,"test");}
        assertTrue(ReconnectTicket.consume(temp,"1.3.2",2000).isEmpty());
        try (var output=Files.newOutputStream(ticket)) {data.store(output,"test");}
        assertTrue(ReconnectTicket.consume(temp,"1.3.1",601001).isEmpty());
        data.setProperty("job","../elsewhere");
        try (var output=Files.newOutputStream(ticket)) {data.store(output,"test");}
        assertTrue(ReconnectTicket.consume(temp,"1.3.1",2000).isEmpty());
    }
    @Test
    void packagedRickrollGifReallyDecodesAndLoopsWithOriginalFrameTiming() throws Exception {
        try (var input=getClass().getResourceAsStream("/assets/unsortierer/rr_meme.gif")) {
            assertNotNull(input);
            var gif=GifFrames.decode(input);
            assertTrue(gif.frames().size()>1);
            assertTrue(gif.duration()>0);
            assertEquals(0,gif.frameAt(0));
            assertEquals(0,gif.frameAt(gif.duration()));
            assertEquals(gif.frames().size()-1,gif.frameAt(gif.duration()-1));
            for(var frame:gif.frames()) assertEquals(gif.width()*gif.height(),frame.argb().length);
            assertFalse(java.util.Arrays.equals(gif.frames().getFirst().argb(),gif.frames().getLast().argb()));
            System.out.println("RR GIF: "+gif.width()+"x"+gif.height()+", "+gif.frames().size()+" frames, "+gif.duration()+"ms loop");
        }
        assertEquals(ChatCommands.Action.RICKROLL,new ChatCommands().receive("xqomenx",".RR meme",0).action());
        assertEquals(ChatCommands.Action.RICKROLL,new ChatCommands().receive("xqomenx",".RRmeme",0).action());
        assertEquals(ChatCommands.Action.NONE,new ChatCommands().receive("WilderGeist",".RR meme",0).action());
        for(int beat=0;beat<334;beat++) for(var note:MemeMelody.beat(beat)) {
            assertTrue(note.pitch()>=0 && note.pitch()<=24);
            assertTrue(MemeMelody.pitch(note.pitch())>=.5F && MemeMelody.pitch(note.pitch())<=2F);
        }
    }
}
