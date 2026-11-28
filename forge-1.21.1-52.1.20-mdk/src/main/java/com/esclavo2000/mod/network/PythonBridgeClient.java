package com.esclavo2000.mod.network;

import com.esclavo2000.mod.EsclavoMod;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

public class PythonBridgeClient {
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
        outgoingQueue.offer(root.toString());
    }

    public void sendRawJson(String rawJson) {
        if (rawJson != null && !rawJson.isBlank()) {
            outgoingQueue.offer(rawJson);
        }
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