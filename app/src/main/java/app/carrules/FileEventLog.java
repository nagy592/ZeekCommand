package app.carrules;

import app.carrules.core.Ports;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** A small rolling text log shown on the Log screen. */
final class FileEventLog implements Ports.EventLog {
    private static final int KEEP_LINES = 300;
    private static final long TRIM_ABOVE_BYTES = 120000L;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final File file;

    FileEventLog(File file) {
        this.file = file;
    }

    @Override
    public synchronized void log(String message) {
        String line = LocalDateTime.now().format(STAMP) + "  " + message.replace('\n', ' ');
        try (Writer w = new OutputStreamWriter(new FileOutputStream(file, true), StandardCharsets.UTF_8)) {
            w.write(line);
            w.write("\n");
        } catch (IOException ignored) {
            return;
        }
        if (file.length() > TRIM_ABOVE_BYTES) trim();
    }

    synchronized String readAll() {
        if (!file.exists()) return "";
        try {
            List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
            StringBuilder sb = new StringBuilder();
            for (int i = lines.size() - 1; i >= 0; i--) {
                sb.append(lines.get(i)).append('\n');
            }
            return sb.toString();
        } catch (IOException e) {
            return "Could not read the log: " + e.getMessage();
        }
    }

    synchronized void clear() {
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }

    private void trim() {
        try {
            List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
            int from = Math.max(0, lines.size() - KEEP_LINES);
            Files.write(file.toPath(), lines.subList(from, lines.size()), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // Trimming is best effort.
        }
    }
}
