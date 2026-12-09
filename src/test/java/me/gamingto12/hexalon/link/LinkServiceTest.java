package me.gamingto12.hexalon.link;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import discord4j.common.util.Snowflake;
import me.gamingto12.api.event.AccountLinkedEvent;
import me.gamingto12.api.event.AccountUnlinkedEvent;
import me.gamingto12.api.event.EventBus;
import me.gamingto12.api.event.HexalonEvent;

import static org.junit.jupiter.api.Assertions.*;

class LinkServiceTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("test");

    /** Records every event instead of dispatching it. */
    private static final class RecordingBus implements EventBus
    {
        final List<HexalonEvent> fired = new ArrayList<>();

        @Override public void subscribe(Plugin owner, Object listener) { }
        @Override public void unsubscribe(Object listener) { }
        @Override public void unsubscribeAll(Plugin owner) { }

        @Override
        public <T extends HexalonEvent> T call(T event)
        {
            fired.add(event);
            return event;
        }
    }

    private static LinkService service(Path file, RecordingBus bus) throws IOException
    {
        LinkService service = new LinkService(file, LOGGER, bus, () -> 10);
        service.load();
        return service;
    }

    private static Path tempFile() throws IOException
    {
        Path directory = Files.createTempDirectory("hexalon-links");
        directory.toFile().deleteOnExit();
        return directory.resolve("links.txt");
    }

    @Test
    void codeLinksTheAccountsAndFiresAnEvent() throws IOException
    {
        RecordingBus bus = new RecordingBus();
        LinkService service = service(tempFile(), bus);
        UUID player = UUID.randomUUID();
        Snowflake user = Snowflake.of(1234L);

        String code = service.createCode(player);
        assertEquals(6, code.length());

        LinkService.Completion completion = service.complete(code, user, "dylan");
        assertEquals(LinkService.Result.LINKED, completion.result());
        assertEquals(player, service.uuid(user).orElseThrow());
        assertEquals(user, service.discordId(player).orElseThrow());
        assertTrue(service.isLinked(player));
        assertTrue(bus.fired.get(0) instanceof AccountLinkedEvent);
        service.close();
    }

    @Test
    void codeWorksOnlyOnceAndIgnoresCaseAndDashes() throws IOException
    {
        LinkService service = service(tempFile(), new RecordingBus());
        String code = service.createCode(UUID.randomUUID());
        String typed = (code.substring(0, 3) + "-" + code.substring(3)).toLowerCase();

        assertEquals(LinkService.Result.LINKED, service.complete(typed, Snowflake.of(1L), "a").result());
        assertEquals(LinkService.Result.INVALID_CODE, service.complete(code, Snowflake.of(2L), "b").result());
        service.close();
    }

    @Test
    void newCodeReplacesTheOldOne() throws IOException
    {
        LinkService service = service(tempFile(), new RecordingBus());
        UUID player = UUID.randomUUID();
        String first = service.createCode(player);
        String second = service.createCode(player);

        assertNotEquals(first, second);
        assertEquals(LinkService.Result.INVALID_CODE, service.complete(first, Snowflake.of(1L), "a").result());
        assertEquals(LinkService.Result.LINKED, service.complete(second, Snowflake.of(1L), "a").result());
        service.close();
    }

    @Test
    void aDiscordUserCannotLinkTwoAccounts() throws IOException
    {
        LinkService service = service(tempFile(), new RecordingBus());
        Snowflake user = Snowflake.of(7L);
        service.complete(service.createCode(UUID.randomUUID()), user, "a");

        String other = service.createCode(UUID.randomUUID());
        assertEquals(LinkService.Result.DISCORD_ALREADY_LINKED, service.complete(other, user, "a").result());
        service.close();
    }

    @Test
    void repeatedWrongCodesLockTheUserOut() throws IOException
    {
        LinkService service = service(tempFile(), new RecordingBus());
        Snowflake guesser = Snowflake.of(99L);
        String real = service.createCode(UUID.randomUUID());

        for (int i = 0; i < 5; i++)
            assertEquals(LinkService.Result.INVALID_CODE, service.complete("ZZZZZZ", guesser, "g").result());

        // Even the right code is refused now.
        assertEquals(LinkService.Result.LOCKED_OUT, service.complete(real, guesser, "g").result());
        // Other users are not affected.
        assertEquals(LinkService.Result.LINKED, service.complete(real, Snowflake.of(100L), "h").result());
        service.close();
    }

    @Test
    void unlinkingFromEitherSideRemovesTheLink() throws IOException
    {
        RecordingBus bus = new RecordingBus();
        LinkService service = service(tempFile(), bus);
        UUID player = UUID.randomUUID();
        Snowflake user = Snowflake.of(5L);
        service.complete(service.createCode(player), user, "a");

        assertTrue(service.unlink(user));
        assertFalse(service.isLinked(player));
        assertFalse(service.unlink(player));
        assertInstanceOf(AccountUnlinkedEvent.class, bus.fired.getLast());
        service.close();
    }

    @Test
    void linksSurviveARestart() throws IOException
    {
        Path file = tempFile();
        LinkService first = service(file, new RecordingBus());
        UUID player = UUID.randomUUID();
        Snowflake user = Snowflake.of(42L);
        first.complete(first.createCode(player), user, "Dylan Name");
        first.close(); // waits for the write

        LinkService second = service(file, new RecordingBus());
        assertEquals(player, second.uuid(user).orElseThrow());
        assertEquals("Dylan Name", second.byMinecraft(player).orElseThrow().discordName());
        second.close();
    }
}
