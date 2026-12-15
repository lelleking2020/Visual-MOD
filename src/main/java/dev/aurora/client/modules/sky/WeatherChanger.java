package dev.aurora.client.modules.sky;

import dev.aurora.client.module.Category;
import dev.aurora.client.module.Module;
import dev.aurora.client.setting.Settings;
import dev.aurora.client.util.Anim;

/** Client-side weather visuals (rain/snow, storm sky). Does not affect the server. */
public class WeatherChanger extends Module {
    public final Settings.Mode weather = add(new Settings.Mode("Weather", "Clear", "Clear", "Rain", "Thunder"));
    public final Settings.Number intensity = add(new Settings.Number("Intensity", 1.0, 0.1, 1.0, 0.05), () -> !weather.is("Clear"));
    public final Settings.Number transition = add(new Settings.Number("Transition Speed", 1.0, 0.1, 5.0, 0.1, "x"));

    private float rain = -1, thunder = -1;
    private final Anim.Timer timer = new Anim.Timer();

    public WeatherChanger() {
        super("Weather Changer", "Clear skies, rain or a storm, client-side", Category.SKY);
    }

    @Override
    protected void onEnable() { rain = -1; thunder = -1; }

    @Override
    public void onTick() {
        float dt = timer.tick();
        float targetRain = weather.is("Clear") ? 0f : intensity.f();
        float targetThunder = weather.is("Thunder") ? intensity.f() : 0f;
        if (rain < 0) { rain = targetRain; thunder = targetThunder; }
        rain = Anim.approach(rain, targetRain, 1.5f * transition.f(), dt);
        thunder = Anim.approach(thunder, targetThunder, 1.5f * transition.f(), dt);
    }

    public float rain() { return Math.max(0, rain); }
    public float thunder() { return Math.max(0, thunder); }
}
