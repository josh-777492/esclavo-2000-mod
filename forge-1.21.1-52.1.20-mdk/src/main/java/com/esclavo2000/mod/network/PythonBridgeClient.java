package com.esclavo2000.mod.network;

import com.esclavo2000.mod.EsclavoMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

public class PythonBridgeClient {
    private static final String DASHBOARD_EVENT_URL = "http://127.0.0.1:8765/evento";
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(350))
            .build();

    private final String host;
    private final int port;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ConcurrentLinkedQueue<JsonObject> incomingQueue = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<String> outgoingQueue = new ConcurrentLinkedQueue<>();

    private Thread ioThread;

    public PythonBridgeClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void start() {
        if (running.getAndSet(true)) {
            return;
        }
        ioThread = new Thread(this::connectionLoop, "Esclavo2000-PythonBridge");
        ioThread.setDaemon(true);
        ioThread.start();
    }

    public void stop() {
        running.set(false);
        if (ioThread != null) {
            ioThread.interrupt();
        }
    }

    public void sendEvent(String eventName, String worldId, Map<String, Object> fields) {
        JsonObject root = new JsonObject();
        root.addProperty("event", eventName);
        if (worldId != null && !worldId.isBlank()) {
            root.addProperty("world_id", worldId);
        }

        JsonObject data = new JsonObject();
        if (fields != null) {
            for (Map.Entry<String, Object> entry : fields.entrySet()) {
                Object val = entry.getValue();
                if (val instanceof Number num) {
                    data.addProperty(entry.getKey(), num);
                } else if (val instanceof Boolean bool) {
                    data.addProperty(entry.getKey(), bool);
                } else if (val != null) {
                    data.addProperty(entry.getKey(), val.toString());
                }
            }
        }
        root.add("data", data);
        String jsonStr = root.toString();
        outgoingQueue.offer(jsonStr);
        forwardToDashboard(root);
    }

    public void sendRawJson(String rawJson) {
        if (rawJson != null && !rawJson.isBlank()) {
            outgoingQueue.offer(rawJson);
            try {
                JsonElement el = JsonParser.parseString(rawJson);
                if (el.isJsonObject()) {
                    forwardToDashboard(el.getAsJsonObject());
                }
            } catch (Exception ignored) {
                JsonObject fallback = new JsonObject();
                fallback.addProperty("tipo", "MUNDO");
                fallback.addProperty("detalle", rawJson);
                forwardToDashboard(fallback);
            }
        }
    }

    private static void forwardToDashboard(JsonObject source) {
        try {
            JsonObject payload = new JsonObject();
            JsonObject dataObj = source.has("data") && source.get("data").isJsonObject()
                    ? source.getAsJsonObject("data")
                    : source;

            String tipo = firstNonBlank(
                    getString(source, "tipo"),
                    getString(source, "event"),
                    getString(dataObj, "context"),
                    getString(dataObj, "action"),
                    "MUNDO"
            );

            String actor = firstNonBlank(
                    getString(dataObj, "bot_name"),
                    getString(source, "actor"),
                    "Esclavo 2000"
            );

            String detalle = firstNonBlank(
                    getString(dataObj, "detalle"),
                    getString(dataObj, "mensaje"),
                    getString(dataObj, "message"),
                    buildSummaryFromNodes(dataObj),
                    tipo
            );

            String jugadaBot = firstNonBlank(
                    getString(dataObj, "jugada_bot"),
                    getString(dataObj, "bot_move"),
                    getString(dataObj, "decision"),
                    ""
            );

            payload.addProperty("tipo", tipo);
            payload.addProperty("actor", actor);
            payload.addProperty("detalle", detalle);
            payload.addProperty("jugada_bot", jugadaBot);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(DASHBOARD_EVENT_URL))
                    .timeout(Duration.ofMillis(500))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(payload.toString(), StandardCharsets.UTF_8))
                    .build();

            HTTP_CLIENT.sendAsync(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
        }
    }

    private static String buildSummaryFromNodes(JsonObject obj) {
        if (obj.has("nodes") && obj.get("nodes").isJsonArray()) {
            List<String> items = new ArrayList<>();
            for (JsonElement e : obj.getAsJsonArray("nodes")) {
                items.add(e.getAsString());
            }
            if (!items.isEmpty()) {
                return String.join(" | ", items);
            }
        }
        return "";
    }

    private static String getString(JsonObject obj, String key) {
        if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
            return obj.get(key).getAsString();
        }
        return "";
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return "";
    }

    public JsonObject pollIncoming() {
        return incomingQueue.poll();
    }

    private void connectionLoop() {
        while (running.get()) {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, port), 2000);
                socket.setSoTimeout(250);

                try (
                    BufferedReader reader = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)
                    );
                    BufferedWriter writer = new BufferedWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
                    )
                ) {
                    while (running.get() && socket.isConnected() && !socket.isClosed()) {
                        String outboundLine;
                        while ((outboundLine = outgoingQueue.poll()) != null) {
                            writer.write(outboundLine);
                            writer.newLine();
                        }
                        writer.flush();

                        try {
                            String inboundLine = reader.readLine();
                            if (inboundLine == null) {
                                break;
                            }
                            if (!inboundLine.isBlank()) {
                                JsonObject parsed = JsonParser.parseString(inboundLine).getAsJsonObject();
                                incomingQueue.offer(parsed);
                            }
                        } catch (java.net.SocketTimeoutException ignored) {
                            // Permite vaciar outgoingQueue y revisar estado de conexión
                        }

                        Thread.sleep(25);
                    }
                }
            } catch (IOException e) {
                EsclavoMod.LOGGER.debug("Esperando servidor Python en {}:{} ({})", host, port, e.getMessage());
                sleepQuietly(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}