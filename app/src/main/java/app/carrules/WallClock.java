package app.carrules;

import app.carrules.core.Ports;
import java.time.LocalDateTime;

final class WallClock implements Ports.Clock {
    @Override
    public LocalDateTime now() {
        return LocalDateTime.now();
    }
}
