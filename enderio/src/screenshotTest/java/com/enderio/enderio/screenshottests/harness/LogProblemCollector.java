package com.enderio.enderio.screenshottests.harness;

import com.enderio.enderio.screenshottests.check.LogScanner;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import java.util.ArrayList;
import java.util.List;

/**
 * Log4j appender that records model / texture loading problems while the game runs (see {@link LogScanner}).
 * Minecraft logs through Log4j on every loader, so this works the same on NeoForge and Fabric. Install it as early as
 * possible (mod construction), before the first resource reload bakes the models.
 */
public final class LogProblemCollector extends AbstractAppender {

    private final LogScanner scanner;
    private final List<String> problems = new ArrayList<>();

    private LogProblemCollector(LogScanner scanner) {
        super("EnderIOScreenshotTestsLogCollector", null, null, true, Property.EMPTY_ARRAY);
        this.scanner = scanner;
    }

    public static LogProblemCollector install(LogScanner scanner) {
        var collector = new LogProblemCollector(scanner);
        collector.start();
        var context = (LoggerContext) LogManager.getContext(false);
        context.getConfiguration().getRootLogger().addAppender(collector, Level.WARN, null);
        context.updateLoggers();
        return collector;
    }

    @Override
    public void append(LogEvent event) {
        String message = event.getMessage().getFormattedMessage();
        if (event.getThrown() != null) {
            message += "\n" + event.getThrown();
        }

        if (scanner.isProblem(message)) {
            synchronized (problems) {
                problems.add("[" + event.getLoggerName() + "] " + message);
            }
        }
    }

    public List<String> problems() {
        synchronized (problems) {
            return List.copyOf(problems);
        }
    }
}
