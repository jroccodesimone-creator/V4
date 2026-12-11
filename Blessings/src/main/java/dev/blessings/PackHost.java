package dev.blessings;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

/**
 * Tiny built-in web server that hands the bundled resource pack to players, so no outside hosting is needed.
 * Kept in its own class so that a Java runtime without the jdk.httpserver module only breaks this option.
 */
final class PackHost {
    private static final String PATH = "/Blessings-ResourcePack.zip";

    private final HttpServer server;
    private final String url;

    private PackHost(HttpServer server, String url) {
        this.server = server;
        this.url = url;
    }

    static PackHost start(int port, String address, byte[] data, Logger log) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext(PATH, exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("Content-Type", "application/zip");
                exchange.sendResponseHeaders(200, data.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(data);
                }
            }
        });
        server.setExecutor(Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "Blessings-PackHost");
            t.setDaemon(true);
            return t;
        }));
        server.start();
        String url = "http://" + address + ":" + port + PATH;
        log.info("Built-in resource pack server is listening on port " + port + " -> " + url);
        return new PackHost(server, url);
    }

    String url() {
        return url;
    }

    void stop() {
        server.stop(0);
    }
}
