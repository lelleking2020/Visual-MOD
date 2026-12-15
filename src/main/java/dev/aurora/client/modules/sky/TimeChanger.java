package dev.aurora.client.modules.sky;

import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.setting.Settings;

import java.time.LocalTime;

/** Client-side time of day: changes the sky, sun, moon, stars and lighting you see. Server time is untouched. */
public class TimeChanger extends Module {
    public final Settings.Mode mode = add(new Settings.Mode("Mode", "Fixed", "Fixed", "Animated Cycle", "Real Time"));
    public final Settings.Mode preset = add(new Settings.Mode("Preset", "Custom", "Custom", "Sunrise", "Noon", "Sunset", "Midnight"), () -> mode.is("Fixed"));
    public final Settings.Number time = add(new Settings.Number("Time", 6000, 0, 23999, 50, "t"), () -> mode.is("Fixed") && preset.is("Custom"));
    public final Settings.Number cycleMinutes = add(new Settings.Number("Day Length", 4, 0.5, 60, 0.5, " min"), () -> mode.is("Animated Cycle"));
    public final Settings.Bool keepMoonPhase = add(new Settings.Bool("Keep Moon Phase", true));

    public TimeChanger() {
        super("Time Changer", "Pick any time of day, animate it, or sync to your clock", Category.SKY);
    }

    public long timeOfDay(long serverTime) {
        long t = switch (mode.get()) {
            case "Animated Cycle" -> (long) ((System.currentTimeMillis() % (long) (cycleMinutes.get() * 60_000)) / (cycleMinutes.get() * 60_000) * 24000);
            case "Real Time" -> {
                LocalTime now = LocalTime.now();
                // Minecraft tick 0 = 06:00
                yield (((now.getHour() + 18) % 24) * 1000L) + (now.getMinute() * 1000L / 60) + (now.getSecond() * 1000L / 3600);
            }
            default -> switch (preset.get()) {
                case "Sunrise" -> 23200L;
                case "Noon" -> 6000L;
                case "Sunset" -> 12600L;
                case "Midnight" -> 18000L;
                default -> time.i();
            };
        };
        long day = keepMoonPhase.on() ? Math.floorDiv(serverTime, 24000L) * 24000L : 0L;
        return day + t;
    }
}
