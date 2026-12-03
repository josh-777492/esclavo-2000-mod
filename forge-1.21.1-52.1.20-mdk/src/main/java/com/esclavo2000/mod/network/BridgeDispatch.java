package com.esclavo2000.mod.network;

import com.esclavo2000.mod.EsclavoMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;

public final class BridgeDispatch {
    public record BfsNodePayload(int depth, String label, String parent) {}

    private BridgeDispatch() {}

    public static void sendFeedAttempt(ServerPlayer player, double foodValue, String itemId) {
        String worldId = player.serverLevel().dimension().location().toString();
        EsclavoMod.getBridge().sendEvent(
            "FEED_ATTEMPT",
            worldId,
            Map.of(
                "food_value", foodValue,
                "item_id", itemId
            )
        );
    }

    public static void sendShoulderToggle(ServerPlayer player, boolean onShoulder, String keyPressed) {
        String worldId = player.serverLevel().dimension().location().toString();
        EsclavoMod.getBridge().sendEvent(
            "SHOULDER_TOGGLE",
            worldId,
            Map.of(
                "on_shoulder", onShoulder,
                "key", keyPressed
            )
        );
    }

    public static void sendBfsTraceUpdate(
        ServerPlayer player,
        String context,
        int exploredCount,
        boolean active,
        List<BfsNodePayload> nodes
    ) {
        String worldId = player.serverLevel().dimension().location().toString();
        JsonObject root = new JsonObject();
        root.addProperty("event", "BFS_TRACE_UPDATE");
        root.addProperty("world_id", worldId);

        JsonObject data = new JsonObject();
        data.addProperty("context", context); // MINING | CRAFTING | GATO | TIMBIRICHE
        data.addProperty("explored_count", exploredCount);
        data.addProperty("active", active);

        JsonArray arr = new JsonArray();
        for (BfsNodePayload node : nodes) {
            JsonObject obj = new JsonObject();
            obj.addProperty("depth", node.depth());
            obj.addProperty("label", node.label());
            if (node.parent() != null) {
                obj.addProperty("parent", node.parent());
            } else {
                obj.add("parent", JsonNull.INSTANCE);
            }
            arr.add(obj);
        }
        data.add("nodes", arr);
        root.add("data", data);

        EsclavoMod.getBridge().sendRawJson(root.toString());
    }
}