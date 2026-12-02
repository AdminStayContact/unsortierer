package de.qomen.unsortierer;

import de.qomen.unsortierer.update.UpdateInstaller;
import de.qomen.unsortierer.update.UpdateRelease;
import de.qomen.unsortierer.update.RestartCommand;
import de.qomen.unsortierer.update.ReconnectTicket;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class UpdateInstallerTest {
    @TempDir Path temp;
    private record Fixture(Path root, Path oldJar, Path staged, Path target, Path job, Properties data) { }
    private Fixture fixture() throws Exception {
        Path root = temp.resolve("Minecraft Profil mit Leerzeichen");
        Path mods = root.resolve("mods"), updates = root.resolve(".unsortierer-updates");
        Files.createDirectories(mods);
        Files.createDirectories(updates);
        Path old = mods.resolve("unsortierer-1.2.0+26.3.jar"), staged = updates.resolve("update-test.ready");
        Files.writeString(old, "old version");
        Files.writeString(staged, "new version");
        Properties data = new Properties();
        data.setProperty("gameDir", root.toRealPath().toString());
        data.setProperty("oldName", old.getFileName().toString());
        data.setProperty("stagedName", staged.getFileName().toString());
        data.setProperty("newName", "unsortierer-1.2.1+26.3.jar");
        data.setProperty("oldSha256", UpdateRelease.hash(old));
        data.setProperty("sha256", UpdateRelease.hash(staged));
        Path job = updates.resolve("job.properties");
        store(job, data);
        return new Fixture(root, old, staged, mods.resolve(data.getProperty("newName")), job, data);
    }
    private static void store(Path job, Properties data) throws Exception {
        try (var stream = Files.newOutputStream(job)) { data.store(stream, "test"); }
    }
    @Test
    void installsTheVerifiedFileAndRetainsABackupOutsideMods() throws Exception {
        Fixture f = fixture();
        UpdateInstaller.install(f.job());
        assertFalse(Files.exists(f.oldJar()));
        assertEquals("new version", Files.readString(f.target()));
        try (var backups = Files.list(f.root().resolve(".unsortierer-updates/backups"))) {
            var values = backups.toList();
            assertEquals(1, values.size());
            assertEquals("old version", Files.readString(values.getFirst()));
        }
        try (var mods = Files.list(f.root().resolve("mods"))) { assertEquals(1, mods.count()); }
    }
    @Test
    void changedFilesAndExistingTargetsLeaveTheInstalledModUntouched() throws Exception {
        Fixture f = fixture();
        Files.writeString(f.staged(), "tampered download");
        assertThrows(Exception.class, () -> UpdateInstaller.install(f.job()));
        assertEquals("old version", Files.readString(f.oldJar()));
        Files.writeString(f.staged(), "new version");
        Files.writeString(f.target(), "existing file");
        assertThrows(Exception.class, () -> UpdateInstaller.install(f.job()));
        assertEquals("old version", Files.readString(f.oldJar()));
        assertEquals("existing file", Files.readString(f.target()));
    }
    @Test
    void pathTraversalIsRejected() throws Exception {
        Fixture f = fixture();
        f.data().setProperty("oldName", "../other.jar");
        store(f.job(), f.data());
        assertThrows(Exception.class, () -> UpdateInstaller.install(f.job()));
        assertEquals("old version", Files.readString(f.oldJar()));
    }
    @Test
    void theSeparateInstallerActuallyWaitsForTheGameProcessToExit() throws Exception {
        Fixture f = fixture();
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String tests = Path.of(getClass().getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        Process fakeGame = new ProcessBuilder(java, "-cp", tests, SleepingProcess.class.getName()).start();
        Process helper = null;
        try {
            f.data().setProperty("pid", Long.toString(fakeGame.pid()));
            f.data().setProperty("processStarted", Long.toString(fakeGame.info().startInstant().orElseThrow().toEpochMilli()));
            store(f.job(), f.data());
            Path installer = Path.of("build/installer/installer.jar").toAbsolutePath();
            helper = new ProcessBuilder(java, "-jar", installer.toString(), f.job().toString())
                    .redirectErrorStream(true).redirectOutput(temp.resolve("installer.log").toFile()).start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (!Files.exists(Path.of(f.job() + ".ready")) && helper.isAlive() && System.nanoTime() < deadline) Thread.sleep(25);
            assertTrue(Files.exists(Path.of(f.job() + ".ready")), "helper must become ready");
            assertTrue(fakeGame.isAlive());
            assertTrue(Files.exists(f.oldJar()), "running game's mod must not be replaced");
            assertFalse(Files.exists(f.target()));
            fakeGame.destroy();
            assertTrue(fakeGame.waitFor(5, TimeUnit.SECONDS));
            assertTrue(helper.waitFor(15, TimeUnit.SECONDS));
            assertEquals(0, helper.exitValue(), Files.readString(temp.resolve("installer.log")));
            assertEquals("new version", Files.readString(f.target()));
            assertTrue(Files.exists(Path.of(f.job() + ".done")));
        } finally {
            fakeGame.destroyForcibly();
            if (helper != null) helper.destroyForcibly();
        }
    }
    public static final class SleepingProcess {
        public static void main(String[] args) throws Exception { Thread.sleep(30_000); }
    }

    @Test
    void waitsInstallsThenStartsANewJavaProcessAndCreatesASingleReconnectTicket() throws Exception {
        Fixture f=fixture();
        Path job=f.job().resolveSibling("job-restart-test.properties");
        String javaExecutable=Path.of(System.getProperty("java.home"),"bin","java").toString();
        String tests=Path.of(getClass().getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        Process fakeGame=new ProcessBuilder(javaExecutable,"-cp",tests,SleepingProcess.class.getName()).start();
        Process helper=null;
        try {
            f.data().setProperty("pid",Long.toString(fakeGame.pid()));
            f.data().setProperty("processStarted",Long.toString(fakeGame.info().startInstant().orElseThrow().toEpochMilli()));
            f.data().setProperty("restart","true"); f.data().setProperty("newVersion","1.2.1");
            f.data().setProperty("serverAddress","example.org:25566"); f.data().setProperty("serverName","Test Server");
            store(job,f.data());
            Files.writeString(Path.of(job+".restart"),"restart");
            Path marker=temp.resolve("restarted.txt");
            var command=new RestartCommand(f.root(),List.of(javaExecutable,"-cp",tests,RelaunchProbe.class.getName(),
                    f.target().toString(),marker.toString(),"credential-only-in-memory"));
            helper=new ProcessBuilder(javaExecutable,"-jar",Path.of("build/installer/installer.jar").toAbsolutePath().toString(),job.toString())
                    .redirectErrorStream(true).redirectOutput(temp.resolve("restart-helper.log").toFile()).start();
            try(var pipe=helper.getOutputStream()) {command.writeTo(pipe);}
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
            while(!Files.exists(Path.of(job+".ready")) && helper.isAlive() && System.nanoTime()<deadline) Thread.sleep(25);
            assertTrue(Files.exists(Path.of(job+".ready")));
            assertFalse(Files.exists(marker)); assertTrue(Files.exists(f.oldJar()));
            fakeGame.destroy(); assertTrue(fakeGame.waitFor(5,TimeUnit.SECONDS));
            assertTrue(helper.waitFor(15,TimeUnit.SECONDS)); assertEquals(0,helper.exitValue());
            deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
            while(!Files.exists(marker) && System.nanoTime()<deadline) Thread.sleep(25);
            assertEquals("new version|credential accepted",Files.readString(marker));
            assertTrue(Files.exists(Path.of(job+".launched")));
            assertFalse(Files.readString(job).contains("credential-only-in-memory"));
            assertEquals("example.org:25566",ReconnectTicket.consume(f.root(),"1.2.1",System.currentTimeMillis()).orElseThrow().address());
            assertTrue(ReconnectTicket.consume(f.root(),"1.2.1",System.currentTimeMillis()).isEmpty());
        } finally {fakeGame.destroyForcibly(); if(helper!=null)helper.destroyForcibly();}
    }
    public static final class RelaunchProbe {
        public static void main(String[] args) throws Exception {
            if(!args[2].equals("credential-only-in-memory")) throw new AssertionError("argument lost");
            Files.writeString(Path.of(args[1]),Files.readString(Path.of(args[0]))+"|credential accepted");
        }
    }
}
