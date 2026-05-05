package tech.rapolastv.mySuperPlugin;

import com.sun.net.httpserver.HttpServer;
import org.apache.commons.lang3.RandomStringUtils;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public final class Main extends JavaPlugin {

    private HttpServer server;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        startWebServer();
        getLogger().info("MySuperPlugin has been enabled.");
    }

    @Override
    public void onDisable() {
        stopWebServer();
        getLogger().info("MySuperPlugin has been disabled.");
    }

    private String getParam(String query, String key) {
        if (query == null) return null;

        for (String param : query.split("&")) {
            String[] pair = param.split("=");
            if (pair.length == 2 && pair[0].equals(key)) {
                return pair[1];
            }
        }
        return null;
    }

    private void startWebServer() {
        try {
            String ip = getConfig().getString("web-ip");
            int port = getConfig().getInt("port");
            String key = RandomStringUtils.random(20, "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789");
            getLogger().info("MySuperPlugin Key: " + key);

            server = HttpServer.create(new InetSocketAddress(port), 0);

            // Root endpoint
            server.createContext("/", exchange -> {
                String response = "Use /custom-music-api";

                exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
                exchange.sendResponseHeaders(200, response.getBytes(StandardCharsets.UTF_8).length);

                OutputStream os = exchange.getResponseBody();
                os.write(response.getBytes(StandardCharsets.UTF_8));
                os.close();
            });

            server.createContext("/cmrp", exchange -> {
                var inputStream = getResource("pack.zip");

                if (inputStream == null) {
                    String response = "Resource pack not found";
                    exchange.sendResponseHeaders(404, response.length());
                    exchange.getResponseBody().write(response.getBytes(StandardCharsets.UTF_8));
                    exchange.getResponseBody().close();
                    return;
                }

                byte[] packBytes = inputStream.readAllBytes();

                exchange.getResponseHeaders().set("Content-Type", "application/zip");
                exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"pack.zip\"");
                exchange.sendResponseHeaders(200, packBytes.length);

                OutputStream os = exchange.getResponseBody();
                os.write(packBytes);
                os.close();
            });

            server.createContext("/custom-music-api", exchange -> {
                try {
                    String query = exchange.getRequestURI().getQuery();

                    String localkey = getParam(query, "key");
                    String username = getParam(query, "username");

                    String response;

                    if (!key.equals(localkey)) {
                        response = "{\"error\":\"Incorrect key\",\"ok\":false}";
                    } else if (username == null || username.isEmpty()) {
                        response = "{\"error\":\"Username is missing\",\"ok\":false}";
                    } else {
                        Player user = Bukkit.getPlayer(username);

                        if (user == null) {
                            response = "{\"error\":\"User does not exist or is offline\",\"ok\":false}";
                        } else {
                            user.setResourcePack("http://" + ip + ":" + port + "/cmrp");
                            response = "{\"msg\":\"Success\",\"ok\":true}";
                        }
                    }

                    byte[] bytes = response.getBytes(StandardCharsets.UTF_8);

                    exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                    exchange.sendResponseHeaders(200, bytes.length);
                    exchange.getResponseBody().write(bytes);
                    exchange.getResponseBody().close();

                } catch (Exception e) {
                    e.printStackTrace();
                }
            });

            server.start();

            getLogger().info("Web server is running on port " + port);

        } catch (Exception e) {
            getLogger().severe("Failed to start web server: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void stopWebServer() {
        if (server != null) {
            server.stop(0);
            getLogger().info("Web server has been stopped.");
        }
    }
}