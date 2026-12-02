package me.gamingto12.hexalon.console;

import java.time.Duration;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;

import me.gamingto12.api.HexalonApi;
import me.gamingto12.api.event.DiscordReadyEvent;
import me.gamingto12.api.event.DiscordShutdownEvent;
import me.gamingto12.api.event.Subscribe;

/** Mirrors the server console into the {@code console} Discord channel while the bot is online. */
public final class ConsoleBridge
{
    private static final String CHANNEL = "console";
    private static final Duration SEND_TIMEOUT = Duration.ofSeconds(10);

    private final HexalonApi api;
    private ConsoleLogAppender appender;
    private ConsoleLogForwarder forwarder;

    public ConsoleBridge(HexalonApi api)
    {
        this.api = api;
    }

    @Subscribe
    public void onReady(DiscordReadyEvent event)
    {
        start();
    }

    @Subscribe
    public void onShutdown(DiscordShutdownEvent event)
    {
        stop();
    }

    /** Re-reads the channel configuration, e.g. after {@code /hexalon reload}. */
    public synchronized void restart()
    {
        stop();
        if (api.isConnected())
            start();
    }

    public synchronized void start()
    {
        if (appender != null || api.channels().id(CHANNEL).isEmpty())
            return;

        forwarder = new ConsoleLogForwarder(this::send);
        appender = new ConsoleLogAppender(forwarder::offer);
        forwarder.start();
        appender.start();

        LoggerContext context = (LoggerContext) LogManager.getContext(false);
        Configuration configuration = context.getConfiguration();
        for (LoggerConfig loggerConfig : configuration.getLoggers().values())
        {
            if (!loggerConfig.isAdditive())
                loggerConfig.addAppender(appender, null, null);
        }
        configuration.getRootLogger().addAppender(appender, null, null);
        context.updateLoggers();
    }

    public synchronized void stop()
    {
        if (appender == null)
            return;

        LoggerContext context = (LoggerContext) LogManager.getContext(false);
        Configuration configuration = context.getConfiguration();
        for (LoggerConfig loggerConfig : configuration.getLoggers().values())
            loggerConfig.removeAppender(ConsoleLogAppender.APPENDER_NAME);
        configuration.getRootLogger().removeAppender(ConsoleLogAppender.APPENDER_NAME);
        context.updateLoggers();

        appender.stop();
        forwarder.stop();
        appender = null;
        forwarder = null;
    }

    // Runs on the forwarder's own thread, so blocking here is fine and keeps batches in order.
    private void send(String content)
    {
        api.channels().send(CHANNEL, content).block(SEND_TIMEOUT);
    }
}