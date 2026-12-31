package app.carrules;

import android.content.Context;
import app.carrules.core.DoorTracker;
import app.carrules.core.Ports;
import app.carrules.core.Windows;

/** Live vehicle state for the rule engine. Gear, doors and lock, read through {@link CarLink}. */
final class VehicleSignals implements Ports.Signals {
    private final CarLink link;

    VehicleSignals(Context context) {
        this.link = CarLink.get(context);
    }

    @Override
    public boolean available() {
        return link.present();
    }

    @Override
    public Boolean isParked() {
        return link.gearState().parked();
    }

    @Override
    public Boolean doorOpen(String door) {
        return link.doors().isOpen(DoorTracker.Door.from(door));
    }

    @Override
    public Boolean windowOpen(String window) {
        return link.windows().isOpen(Windows.Window.from(window));
    }

    @Override
    public Boolean passengerSeated() {
        return link.passengerSeated();
    }

    @Override
    public Boolean seatOccupied(String seat) {
        return link.seatOccupied(seat);
    }

    @Override
    public Boolean chargeAutoUnlock() {
        return link.chargeAutoUnlock();
    }

    @Override
    public Integer driverProfile() {
        return link.driverProfile();
    }

    @Override
    public Integer subProfile() {
        return link.subProfile();
    }

    @Override
    public Float temperature(String where) {
        return link.temperature(where);
    }

    @Override
    public Float speed() {
        return link.speed();
    }

    @Override
    public Boolean sentryOn() {
        return link.sentryOn();
    }

    @Override
    public Boolean sunshadeOpen() {
        return link.sunshadeOpen();
    }

    @Override
    public Boolean locked() {
        return link.doors().isLocked();
    }
}
