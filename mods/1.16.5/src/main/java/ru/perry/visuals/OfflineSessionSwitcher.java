package ru.perry.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Session;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Replaces the client Session in-place with a valid offline Session (1.16.5). */
public final class OfflineSessionSwitcher {
    private OfflineSessionSwitcher() {}

    public static boolean apply(String nickname) {
        if (nickname == null || !nickname.matches("[A-Za-z0-9_]{3,16}")) return false;
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + nickname).getBytes(StandardCharsets.UTF_8));
            Session session = new Session(nickname, uuid.toString().replace("-", ""), "0", "legacy");
            ((ru.perry.visuals.mixin.MinecraftClientSessionAccessor) mc).perry$setSession(session);
            return nickname.equals(mc.getSession().getUsername());
        } catch (Throwable t) {
            t.printStackTrace();
            return false;
        }
    }
}
