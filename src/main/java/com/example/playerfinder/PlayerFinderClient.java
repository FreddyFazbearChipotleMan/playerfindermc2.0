package com.example.playerfinder;

import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

public class PlayerFinderClient implements ClientModInitializer {
    private static UUID target;
    private static String targetName;
    private static PlayerFinder.Position serverPos;
    private static int ticks;

    static void track(UUID id, String name) {
        target = id;
        targetName = name;
        serverPos = null;
        ticks = 0;
    }

    static void stop() {
        target = null;
        serverPos = null;
    }

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(PlayerFinder.Position.TYPE, (payload, context) -> {
            if (payload.id().equals(target)) serverPos = payload;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> stop());

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null) return;
            while (mc.options.keyPlayerList.consumeClick()) {
                if (mc.gui.screen() == null) mc.gui.setScreen(new PlayerListScreen());
            }
            // Ask the server twice a second, if it has the mod
            if (target != null && ticks++ % 10 == 0
                    && ClientPlayNetworking.canSend(PlayerFinder.Request.TYPE)) {
                ClientPlayNetworking.send(new PlayerFinder.Request(target));
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("playerfinder", "arrow"),
                (graphics, delta) -> draw(graphics));
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (target == null || mc.player == null || mc.level == null) return;

        int cx = graphics.guiWidth() / 2;
        if (mc.player.connection.getPlayerInfo(target) == null) {
            graphics.centeredText(mc.font, targetName + " is offline", cx, 20, 0xFFAAAAAA);
            return;
        }

        double x, z, y;
        String note = "";
        Player near = mc.level.players().stream()
                .filter(p -> p.getUUID().equals(target)).findFirst().orElse(null);

        if (near != null) {
            x = near.getX(); y = near.getY(); z = near.getZ();
            // Remember this spot in case they move out of range
            serverPos = new PlayerFinder.Position(target, x, y, z,
                    mc.level.dimension().identifier().toString());
        } else if (serverPos != null) {
            if (!serverPos.dimension().equals(mc.level.dimension().identifier().toString())) {
                graphics.centeredText(mc.font, targetName + " was last in " + serverPos.dimension(), cx, 20, 0xFFFFAA00);
                return;
            }
            if (!ClientPlayNetworking.canSend(PlayerFinder.Request.TYPE)) note = "  [last seen]";
            x = serverPos.x(); y = serverPos.y(); z = serverPos.z();
        } else {
            graphics.centeredText(mc.font, targetName + ": out of range", cx, 20, 0xFFAAAAAA);
            return;
        }

        double dx = x - mc.player.getX();
        double dz = z - mc.player.getZ();
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float turn = Mth.wrapDegrees(yaw - mc.player.getYRot());

        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(cx, 28);
        pose.rotate((float) Math.toRadians(turn));
        for (int i = 0; i < 9; i++) graphics.fill(-i, -12 + i, i + 1, -11 + i, 0xFF55FF55); // head
        graphics.fill(-3, -3, 4, 12, 0xFF55FF55); // shaft
        pose.popMatrix();

        int dist = (int) Math.sqrt(dx * dx + dz * dz);
        int height = (int) (y - mc.player.getY());
        String label = targetName + "  " + dist + "m  (" + (height >= 0 ? "+" : "") + height + " height)" + note;
        graphics.centeredText(mc.font, label, cx, 44, 0xFFFFFFFF);

        // Locator bar: the middle is straight ahead, the ends are 90 degrees or more
        graphics.fill(cx - 91, 58, cx + 92, 61, 0x80000000);
        graphics.fill(cx, 56, cx + 1, 63, 0xFFFFFFFF);
        int marker = cx + (int) Mth.clamp(turn, -90f, 90f);
        graphics.fill(marker - 2, 56, marker + 3, 63, note.isEmpty() ? 0xFF55FF55 : 0xFFFFAA00);
    }
}
