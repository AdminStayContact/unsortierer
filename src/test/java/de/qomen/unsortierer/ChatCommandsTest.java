package de.qomen.unsortierer;

import org.junit.jupiter.api.Test;
import static de.qomen.unsortierer.ChatCommands.Action.*;
import static de.qomen.unsortierer.ChatCommands.Movement.*;
import static org.junit.jupiter.api.Assertions.*;

class ChatCommandsTest {
    @Test
    void ordinaryDotMessagesStillReplyWithTheUpdatedSentence() {
        for (String text : new String[]{".", ".hallo", ".das ist ein normaler Satz", ". beliebiger Text"}) {
            var decision = new ChatCommands().receive("xqomenx", text, 0);
            assertEquals(SAY, decision.action());
            assertEquals("Jawohl, mein Meister, Ich Preise dich mein Gott Mein Herr Mein könig...", decision.reply());
        }
    }

    @Test
    void wilderGeistHasExactlyOnePermission() {
        assertEquals(SIT, new ChatCommands().receive("WilderGeist", ".sitz", 0).action());
        assertEquals(SIT, new ChatCommands().receive("WILDERGEIST", ".SITZ", 0).action());
        for (String text : new String[]{".", ".hallo", ".,", ".komm", ".gib", ".RR", ".Halt Stop",
                ".freeze", ".freze", ".frei", ".monte", ".sitz extra", ".sitz\n.gib"}) {
            var session = new ChatCommands();
            assertEquals(NONE, session.receive("WilderGeist", text, 0).action(), text);
            assertEquals(NORMAL, session.movement(0));
            assertFalse(session.monte());
        }
    }

    @Test
    void otherNamesAndDecoratedNamesHaveNoAccess() {
        for (String sender : new String[]{"Steve", "xqomenx2", "WilderGeist_", "[xqomenx]", ""}) {
            for (String text : new String[]{".sitz", ".freeze", ".monte", ".", ".gib", ".Halt Stop"}) {
                assertEquals(NONE, new ChatCommands().receive(sender, text, 0).action());
            }
        }
        assertEquals(NONE, new ChatCommands().receive(null, null, 0).action());
    }

    @Test
    void commandNamesAreCaseInsensitiveAndAllowSpaceAfterTheDot() {
        assertEquals(SIT, new ChatCommands().receive("XQOMENX", ".Sitz", 0).action());
        assertEquals(FREEZE, new ChatCommands().receive("xqomenx", ". Freze", 0).action());
        assertEquals(HALT_STOP, new ChatCommands().receive("xqomenx", ".HALT   STOP", 0).action());
        assertEquals(NONE, new ChatCommands().receive("xqomenx", " .gib", 0).action());
        assertEquals(NONE, new ChatCommands().receive("xqomenx", "hallo.", 0).action());
    }

    @Test
    void everyRequestedActionHasItsOwnRouting() {
        String[] commands = {".sitz", ".komm", ".gib", ".RR", ".Halt Stop", ".freeze", ".freze", ".frei", ".monte"};
        ChatCommands.Action[] actions = {SIT, CROUCH, GIVE, RICKROLL, HALT_STOP, FREEZE, FREEZE, FREE, MONTE};
        for (int i = 0; i < commands.length; i++) {
            assertEquals(actions[i], new ChatCommands().receive("xqomenx", commands[i], 0).action());
        }
    }

    @Test
    void commaHasTheExactSpecialReplyAndIsNotBlockedByAGenericReply() {
        var session = new ChatCommands();
        session.receive("xqomenx", ".hallo", 0);
        var reply = session.receive("xqomenx", ".,", 1);
        assertEquals(DENIAL, reply.action());
        assertEquals("nein mein meister hat es mir verboten", reply.reply());
    }

    @Test
    void eachMovementModeExpiresAfterExactlyOneMinute() {
        String[] commands = {".sitz", ".komm", ".freeze"};
        ChatCommands.Movement[] modes = {SITTING, CROUCHING, FROZEN};
        for (int i = 0; i < commands.length; i++) {
            var session = new ChatCommands();
            session.receive("xqomenx", commands[i], 10_000);
            assertEquals(modes[i], session.movement(69_999));
            assertEquals(1, session.remainingMillis(69_999));
            assertEquals(NORMAL, session.movement(70_000));
        }
    }

    @Test
    void movementModesReplaceEachOtherAndFreeReleasesThemImmediately() {
        var session = new ChatCommands();
        session.receive("xqomenx", ".sitz", 0);
        session.receive("xqomenx", ".komm", 10);
        assertEquals(CROUCHING, session.movement(11));
        session.receive("xqomenx", ".freeze", 20);
        assertEquals(FROZEN, session.movement(21));
        assertEquals(FREE, session.receive("xqomenx", ".frei", 22).action());
        assertEquals(NORMAL, session.movement(22));
    }

    @Test
    void monteIsIndefiniteAndTogglesOffAgain() {
        var session = new ChatCommands();
        session.receive("xqomenx", ".monte", 0);
        assertEquals("yo diggih Hallo", session.outgoing("Hallo", "Steve"));
        assertEquals("yo diggih " + ChatCommands.ACK, session.outgoing(ChatCommands.ACK, "Steve"));
        session.movement(9_000_000);
        assertTrue(session.monte());
        session.receive("xqomenx", ".monte", 9_000_001);
        assertEquals("Hallo", session.outgoing("Hallo", "Steve"));
    }

    @Test
    void monteDoesNotDamageCommandsOrTheOwnersControlMessages() {
        var session = new ChatCommands();
        session.receive("xqomenx", ".monte", 0);
        assertEquals("/sit", session.outgoing("/sit", "Steve"));
        assertEquals(".monte", session.outgoing(".monte", "xqomenx"));
        assertEquals(".frei", session.outgoing(".frei", "XQOMENX"));
        assertEquals(".sitz", session.outgoing(".sitz", "WilderGeist"));
        assertEquals("yo diggih .gib", session.outgoing(".gib", "WilderGeist"));
        assertEquals("yo diggih schon da", session.outgoing("yo diggih schon da", "Steve"));
        assertEquals("", session.outgoing("", "Steve"));
    }

    @Test
    void prefixedChatFitsMinecraftAndDoesNotSplitAnEmoji() {
        var session = new ChatCommands();
        session.receive("xqomenx", ".monte", 0);
        String text = session.outgoing("A".repeat(244) + "😀😀😀", "Steve");
        assertTrue(text.length() <= 256);
        assertFalse(Character.isHighSurrogate(text.charAt(text.length() - 1)));
    }

    @Test
    void cooldownsAreSeparateAndResetOnDisconnect() {
        var session = new ChatCommands();
        assertEquals(SAY, session.receive("xqomenx", ".hi", 0).action());
        assertEquals(NONE, session.receive("xqomenx", ".hi again", 4_999).action());
        assertEquals(SAY, session.receive("xqomenx", ".hi again", 5_000).action());
        assertEquals(RICKROLL, session.receive("xqomenx", ".RR", 5_001).action());
        assertEquals(NONE, session.receive("xqomenx", ".RR", 5_002).action());
        assertEquals(GIVE, session.receive("xqomenx", ".gib", 5_003).action());
        session.receive("xqomenx", ".monte", 5_004);
        session.receive("xqomenx", ".komm", 5_005);
        session.reset();
        assertFalse(session.monte());
        assertEquals(NORMAL, session.movement(5_006));
        assertEquals(RICKROLL, session.receive("xqomenx", ".RR", 5_006).action());
    }

    @Test
    void cordsHasItsOwnCooldownAndWorksWhileOtherEffectsAreActive() {
        var session = new ChatCommands();
        session.receive("xqomenx", ".freeze", 0);
        assertEquals(CORDS, session.receive("XQOMENX", ". CORDS", 1).action());
        assertEquals(FROZEN, session.movement(1));
        assertEquals(SAY, session.receive("xqomenx", ".hallo", 2).action());
        assertEquals(NONE, session.receive("xqomenx", ".cords", 5_000).action());
        assertEquals(CORDS, session.receive("xqomenx", ".cords", 5_001).action());
        session.reset();
        assertEquals(CORDS, session.receive("xqomenx", ".cords", 5_002).action());
    }

    @Test
    void coordinatesIncludeExactBlockCoordinatesAndTheirCurrentDimension() {
        assertEquals(ChatCommands.ACK + " Meine Koordinaten: X: -123, Y: 64, Z: 987 (Oberwelt)",
                ChatCommands.coordinatesReply(-123, 64, 987, "minecraft:overworld"));
        assertEquals(ChatCommands.ACK + " Meine Koordinaten: X: 0, Y: -42, Z: -1 (Nether)",
                ChatCommands.coordinatesReply(0, -42, -1, "minecraft:the_nether"));
        assertTrue(ChatCommands.coordinatesReply(1, 2, 3, "minecraft:the_end").endsWith("(End)"));
        assertTrue(ChatCommands.coordinatesReply(1, 2, 3, "example:moon").endsWith("(example:moon)"));
        var session = new ChatCommands();
        session.receive("xqomenx", ".monte", 0);
        String reply = ChatCommands.coordinatesReply(-123, 64, 987, "minecraft:overworld");
        assertEquals("yo diggih " + reply, session.outgoing(reply, "Steve"));
        assertEquals(".cords", session.outgoing(".cords", "xqomenx"));
    }

    @Test
    void reportedRrMemeHyphenSpellingTriggersTheMemeAndSharesItsCooldown() {
        var session = new ChatCommands();
        assertEquals(RICKROLL, session.receive("xqomenx", ".rr-meme", 0).action());
        assertEquals(NONE, session.receive("xqomenx", ".RR", 59_999).action());
        assertEquals(RICKROLL, session.receive("XQOMENX", ". RR-MEME", 60_000).action());
        assertEquals(NONE, new ChatCommands().receive("WilderGeist", ".rr-meme", 0).action());
        assertEquals(NONE, new ChatCommands().receive("Steve", ".rr-meme", 0).action());
        for (String command : new String[]{".cordinaten", ".Koordinaten"}) {
            assertEquals(CORDS, new ChatCommands().receive("xqomenx", command, 0).action());
            assertEquals(NONE, new ChatCommands().receive("WilderGeist", command, 0).action());
        }
    }
}
