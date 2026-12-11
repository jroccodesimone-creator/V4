package dev.blessings;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Sends the Blessings icon resource pack to players. The pack zip is bundled inside this plugin's jar.
 *
 * resource-pack.mode:
 *   url        - send resource-pack.url (SHA-1 may be left blank: the bundled pack's SHA-1 is used)
 *   self-host  - serve the bundled pack from a built-in web server (needs an open port)
 *   off        - don't send a pack
 */
public final class PackManager {
    private static final String RESOURCE = "pack/Blessings-ResourcePack.zip";

    private final BlessingsPlugin plugin;
    private byte[] bundled;
    private String bundledSha1 = "";
    private PackHost host;

    public PackManager(BlessingsPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        try (InputStream in = plugin.getResource(RESOURCE)) {
            if (in == null) {
                plugin.getLogger().warning("The bundled resource pack is missing from the jar.");
            } else {
                bundled = in.readAllBytes();
                StringBuilder sb = new StringBuilder();
                for (byte b : MessageDigest.getInstance("SHA-1").digest(bundled)) {
                    sb.append(String.format("%02x", b));
                }
                bundledSha1 = sb.toString();
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Could not read the bundled resource pack: " + e);
        }

        FileConfiguration cfg = plugin.getConfig();
        String mode = cfg.getString("resource-pack.mode", "url").toLowerCase(Locale.ROOT);
        if (mode.equals("self-host")) startHost(cfg);
        plugin.getLogger().info("Resource pack mode: " + mode
                + (bundledSha1.isEmpty() ? "" : " (bundled pack SHA-1 " + bundledSha1 + ")"));
    }

    private void startHost(FileConfiguration cfg) {
        if (bundled == null) return;
        String address = cfg.getString("resource-pack.self-host.public-address", "").trim();
        int port = cfg.getInt("resource-pack.self-host.port", 8165);
        if (address.isEmpty()) {
            plugin.getLogger().warning("resource-pack.mode is self-host but resource-pack.self-host.public-address "
                    + "is empty. Set it to your server's public IP or domain.");
            return;
        }
        try {
            host = PackHost.start(port, address, bundled, plugin.getLogger());
        } catch (Throwable t) {
            plugin.getLogger().warning("Could not start the built-in resource pack server on port " + port
                    + " (is the port free and open?): " + t);
        }
    }

    public void disable() {
        if (host != null) {
            try {
                host.stop();
            } catch (Throwable ignored) {
                // shutting down anyway
            }
            host = null;
        }
    }

    /** Sends the pack to a player according to the configured mode. */
    public void sendTo(Player p) {
        FileConfiguration cfg = plugin.getConfig();
        String mode = cfg.getString("resource-pack.mode", "url").toLowerCase(Locale.ROOT);
        String url = "";
        String sha1 = "";

        if (mode.equals("off")) {
            return;
        } else if (mode.equals("self-host")) {
            if (host == null) return;
            url = host.url();
            sha1 = bundledSha1;
        } else {
            url = cfg.getString("resource-pack.url", "").trim();
            sha1 = cfg.getString("resource-pack.sha1", "").trim();
            if (sha1.isEmpty()) sha1 = bundledSha1;
        }

        if (url.isEmpty() || sha1.isEmpty()) return;
        p.setResourcePack(url, sha1, cfg.getBoolean("resource-pack.force", false));
    }
}
