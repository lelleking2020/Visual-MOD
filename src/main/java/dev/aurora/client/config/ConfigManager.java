package dev.aurora.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aurora.client.AuroraClient;
import dev.aurora.client.module.Module;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Saves every module to config/aurora/profiles/&lt;name&gt;.json. */
public class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path root = FabricLoader.getInstance().getConfigDir().resolve("aurora");
    private final Path profiles = root.resolve("profiles");
    private final Path activeFile = root.resolve("active.txt");
    private String active = "default";

    public Path root() { return root; }
    public String active() { return active; }

    public void loadActive() {
        try {
            Files.createDirectories(profiles);
            if (Files.exists(activeFile)) {
                String n = Files.readString(activeFile, StandardCharsets.UTF_8).trim();
                if (!n.isEmpty()) active = sanitize(n);
            }
        } catch (IOException e) {
            AuroraClient.LOGGER.warn("Could not read active profile", e);
        }
        if (Files.exists(file(active))) load(active); else save(active);
    }

    public void saveActive() { save(active); }

    public boolean save(String name) {
        name = sanitize(name);
        JsonObject root = new JsonObject();
        for (Module m : AuroraClient.modules().all()) root.add(m.getName(), m.save());
        try {
            Files.createDirectories(profiles);
            Files.writeString(file(name), GSON.toJson(root), StandardCharsets.UTF_8);
            active = name;
            Files.writeString(activeFile, name, StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            AuroraClient.LOGGER.error("Could not save profile {}", name, e);
            return false;
        }
    }

    public boolean load(String name) {
        name = sanitize(name);
        Path f = file(name);
        if (!Files.exists(f)) return false;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Module m : AuroraClient.modules().all()) {
                if (root.has(m.getName()) && root.get(m.getName()).isJsonObject()) m.load(root.getAsJsonObject(m.getName()));
            }
            active = name;
            Files.writeString(activeFile, name, StandardCharsets.UTF_8);
            return true;
        } catch (Exception e) {
            AuroraClient.LOGGER.error("Could not load profile {}", name, e);
            return false;
        }
    }

    public boolean delete(String name) {
        name = sanitize(name);
        if (name.equals(active)) return false;
        try { return Files.deleteIfExists(file(name)); } catch (IOException e) { return false; }
    }

    public List<String> list() {
        List<String> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(profiles)) {
            s.filter(p -> p.toString().endsWith(".json"))
             .forEach(p -> { String n = p.getFileName().toString(); out.add(n.substring(0, n.length() - 5)); });
        } catch (IOException ignored) {}
        out.sort(String::compareToIgnoreCase);
        if (out.isEmpty()) out.add(active);
        return out;
    }

    private Path file(String name) { return profiles.resolve(name + ".json"); }

    public static String sanitize(String name) {
        String s = name.trim().replaceAll("[^A-Za-z0-9 _-]", "");
        return s.isEmpty() ? "default" : s;
    }
}
