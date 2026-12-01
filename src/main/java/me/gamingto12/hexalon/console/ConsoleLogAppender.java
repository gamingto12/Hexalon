package me.gamingto12.hexalon.console;

import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import org.apache.logging.log4j.core.Layout;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.layout.PatternLayout;

/** Log4j appender that hands every server log line to a sink after stripping color codes. */
final class ConsoleLogAppender extends AbstractAppender
{
    static final String APPENDER_NAME = "HexalonConsoleCapture";

    // Lines logged by the Discord stack itself (or by this package) are never forwarded:
    // forwarding them would make every send generate more lines to send.
    private static final List<String> EXCLUDED_LOGGER_PREFIXES = List.of(
            "discord4j.", "reactor.", "io.netty.",
            "me.gamingto12.hexalon.libs.", "me.gamingto12.hexalon.console");

    private static final Pattern ANSI_FORMATTING = Pattern.compile("\\x1B\\[[0-?]*[ -/]*[@-~]");
    private static final Pattern MINECRAFT_FORMATTING = Pattern.compile(
            "(?i)§(?:x(?:§[0-9a-f]){6}|[0-9a-fk-or])");
    private static final Layout<String> LAYOUT = PatternLayout.newBuilder()
            .withPattern("[%d{HH:mm:ss}] [%level] %msg")
            .build();

    private final Consumer<String> lineSink;

    ConsoleLogAppender(Consumer<String> lineSink)
    {
        super(APPENDER_NAME, null, LAYOUT, true, Property.EMPTY_ARRAY);
        this.lineSink = lineSink;
    }

    @Override
    public void append(LogEvent event)
    {
        String loggerName = event.getLoggerName();
        if (loggerName != null && EXCLUDED_LOGGER_PREFIXES.stream().anyMatch(loggerName::startsWith))
            return;

        String line = getLayout().toSerializable(event).toString().stripTrailing();
        line = ANSI_FORMATTING.matcher(line).replaceAll("");
        line = MINECRAFT_FORMATTING.matcher(line).replaceAll("");
        if (!line.isBlank())
            lineSink.accept(line);
    }
}