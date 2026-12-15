package dev.aurora.client.modules.settings;

import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.spotify.SpotifyService;

/**
 * Spotify login. Create a free app at developer.spotify.com/dashboard, add the redirect URI
 * http://127.0.0.1:8888/callback, enable "Web API", and paste the Client ID here.
 */
public class SpotifyAccount extends Module {
    public final Settings.Label status = add(new Settings.Label("Status", () -> SpotifyService.get().status()));
    public final Settings.Text clientId = add(new Settings.Text("Client ID", "", 64));
    public final Settings.Label redirect = add(new Settings.Label("Redirect URI", () -> SpotifyService.REDIRECT_URI));
    public final Settings.Action connect = add(new Settings.Action("Connect Spotify", () -> SpotifyService.get().connect(clientId.get())));
    public final Settings.Action disconnect = add(new Settings.Action("Disconnect", () -> SpotifyService.get().disconnect()));
    public final Settings.Number pollSeconds = add(new Settings.Number("Refresh Every", 1.5, 1, 10, 0.5, "s"));

    public SpotifyAccount() {
        super("Spotify Account", "Connect your Spotify account for the HUD", Category.SETTINGS, false, true);
    }
}
