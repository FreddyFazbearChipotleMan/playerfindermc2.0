package com.example.playerfinder;

import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

public class PlayerListScreen extends Screen {
    private int page;

    public PlayerListScreen() {
        super(Component.literal("Find a player"));
    }

    @Override
    protected void init() {
        List<PlayerInfo> others = minecraft.player.connection.getOnlinePlayers().stream()
                .filter(i -> !i.getProfile().id().equals(minecraft.player.getUUID()))
                .sorted((a, b) -> a.getProfile().name().compareToIgnoreCase(b.getProfile().name()))
                .toList();

        int perPage = Math.max(1, (height - 80) / 22) * 2;
        int pages = Math.max(1, (others.size() + perPage - 1) / perPage);
        page %= pages;

        for (int i = page * perPage; i < Math.min(others.size(), (page + 1) * perPage); i++) {
            var profile = others.get(i).getProfile();
            int n = i - page * perPage;
            addRenderableWidget(Button.builder(Component.literal(profile.name()), b -> {
                PlayerFinderClient.track(profile.id(), profile.name());
                onClose();
            }).bounds(width / 2 - 154 + (n % 2) * 158, 30 + (n / 2) * 22, 150, 20).build());
        }

        addRenderableWidget(Button.builder(Component.literal("Stop tracking"), b -> {
            PlayerFinderClient.stop();
            onClose();
        }).bounds(width / 2 - 154, height - 30, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Next page (" + (page + 1) + "/" + pages + ")"), b -> {
            page++;
            rebuildWidgets();
        }).bounds(width / 2 + 4, height - 30, 150, 20).build());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (minecraft.options.keyPlayerList.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
