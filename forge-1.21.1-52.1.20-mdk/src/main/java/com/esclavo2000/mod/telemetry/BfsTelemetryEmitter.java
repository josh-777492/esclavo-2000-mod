package com.esclavo2000.mod.telemetry;

import com.esclavo2000.mod.network.BridgeDispatch;
import com.esclavo2000.mod.network.BridgeDispatch.BfsNodePayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class BfsTelemetryEmitter {
    private BfsTelemetryEmitter() {}

    public static void emitExampleTrace(ServerPlayer player) {
        List<BfsNodePayload> sampleNodes = List.of(
            new BfsNodePayload(0, "ROOT:GATO", null),
            new BfsNodePayload(1, "MOVE_4_O", "ROOT:GATO"),
            new BfsNodePayload(2, "D2_C0", "MOVE_4_O")
        );
        BridgeDispatch.sendBfsTraceUpdate(
            player,
            "GATO",
            sampleNodes.size(),
            true,
            sampleNodes
        );
    }
}