package dev.aurora.client.modules.settings;

import dev.aurora.client.AuroraClient;
import dev.aurora.client.config.ConfigManager;
import dev.aurora.client.gui.Notifications;
import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.setting.Settings;

/** Save / load complete visual presets. */
public class Profiles extends Module {
    public final Settings.Label current = add(new Settings.Label("Active", () -> AuroraClient.config().active()));
    public final Settings.Mode selected = add(new Settings.Mode("Profile", "default", "default"));
    public final Settings.Action load = add(new Settings.Action("Load Selected", this::loadSelected));
    public final Settings.Action delete = add(new Settings.Action("Delete Selected", this::deleteSelected));
    public final Settings.Text newName = add(new Settings.Text("New Profile Name", "my-preset", 24));
    public final Settings.Action saveAs = add(new Settings.Action("Save Current As New", this::saveAs));
    public final Settings.Action saveNow = add(new Settings.Action("Save Active Profile", this::saveNow));

    public Profiles() {
        super("Profiles", "Save and load visual presets", Category.SETTINGS, false, true);
    }

    public void refresh() {
        if (AuroraClient.config() != null) selected.setModes(AuroraClient.config().list());
    }

    private void loadSelected() {
        String name = selected.get();
        // remember the selection; load() overwrites this module's own settings too
        if (AuroraClient.config().load(name)) {
            Notifications.push("Profiles", "Loaded " + name, true);
        } else {
            Notifications.push("Profiles", "Could not load " + name, false);
        }
        refresh();
        selected.set(name);
    }

    private void deleteSelected() {
        String name = selected.get();
        if (AuroraClient.config().delete(name)) Notifications.push("Profiles", "Deleted " + name, true);
        else Notifications.push("Profiles", "Can't delete the active profile", false);
        refresh();
    }

    private void saveAs() {
        String name = ConfigManager.sanitize(newName.get());
        if (AuroraClient.config().save(name)) Notifications.push("Profiles", "Saved " + name, true);
        refresh();
        selected.set(name);
    }

    private void saveNow() {
        String n = AuroraClient.config().active();
        if (AuroraClient.config().save(n)) Notifications.push("Profiles", "Saved " + n, true);
    }

    @Override
    protected void onLoaded() { refresh(); }
}
