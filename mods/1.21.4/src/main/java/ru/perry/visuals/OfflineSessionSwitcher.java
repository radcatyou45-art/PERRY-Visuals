package ru.perry.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;

import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/** Replaces the client Session in-place with a valid offline Session. */
public final class OfflineSessionSwitcher {
    private OfflineSessionSwitcher() {}

    public static boolean apply(String nickname) {
        if (nickname == null || !nickname.matches("[A-Za-z0-9_]{3,16}")) return false;
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + nickname).getBytes(StandardCharsets.UTF_8));
            Session session = null;
            try {
                session = new Session(nickname, uuid, "0", Optional.empty(), Optional.empty(),
                    Session.AccountType.LEGACY);
            } catch (Throwable ignored) {
                // Fallback for minor mapping differences between 1.21.x builds.
                for (Constructor<?> c : Session.class.getDeclaredConstructors()) {
                    Class<?>[] p = c.getParameterTypes();
                    Object[] a = new Object[p.length];
                    int strings = 0;
                    boolean valid = true;
                    for (int i = 0; i < p.length; i++) {
                        if (p[i] == String.class) {
                            a[i] = strings == 0 ? nickname : (strings == 1 ? uuid.toString() : "0");
                            strings++;
                        } else if (p[i] == UUID.class) {
                            a[i] = uuid;
                        } else if (p[i] == Optional.class) {
                            a[i] = Optional.empty();
                        } else if (p[i].isEnum()) {
                            Object picked = null;
                            for (Object e : p[i].getEnumConstants()) {
                                if (e.toString().equalsIgnoreCase("LEGACY") || e.toString().equalsIgnoreCase("OFFLINE")) {
                                    picked = e; break;
                                }
                            }
                            if (picked == null && p[i].getEnumConstants().length > 0) picked = p[i].getEnumConstants()[0];
                            a[i] = picked;
                        } else if (p[i] == boolean.class || p[i] == Boolean.class) {
                            a[i] = Boolean.FALSE;
                        } else if (p[i] == int.class || p[i] == Integer.class) {
                            a[i] = Integer.valueOf(0);
                        } else { valid = false; break; }
                    }
                    if (valid) {
                        try {
                            c.setAccessible(true);
                            session = (Session) c.newInstance(a);
                            break;
                        } catch (Throwable ignored2) {}
                    }
                }
            }
            if (session == null) return false;
            ((ru.perry.visuals.mixin.MinecraftClientSessionAccessor) mc).perry$setSession(session);
            return nickname.equals(mc.getSession().getUsername());
        } catch (Throwable t) {
            t.printStackTrace();
            return false;
        }
    }
}
