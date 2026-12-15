package dev.aurora.client.modules.iface;

import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.setting.Settings;

public class NotificationSettings extends Module {
    public final Settings.Bool moduleToggles = add(new Settings.Bool("Module Toggles", true));
    public final Settings.Mode position = add(new Settings.Mode("Position", "Bottom Right", "Bottom Right", "Top Right", "Top Center"));
    public final Settings.Number duration = add(new Settings.Number("Duration", 2.0, 0.5, 6.0, 0.1, "s"));
    public final Settings.Bool progressBar = add(new Settings.Bool("Progress Bar", true));

    public NotificationSettings() {
        super("Notifications", "Animated toast notifications", Category.INTERFACE, true, true);
    }
}
