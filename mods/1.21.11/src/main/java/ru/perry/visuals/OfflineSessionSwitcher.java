package ru.perry.visuals;

import net.minecraft.client.MinecraftClient;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

public final class OfflineSessionSwitcher {
    private OfflineSessionSwitcher() {}

    public static boolean apply(String nickname) {
        if (nickname == null || !nickname.matches("[A-Za-z0-9_]{3,16}")) return false;
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            Class<?> sessionClass = Class.forName("net.minecraft.client.session.Session");
            String uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + nickname).getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
            Object session = null;
            for (Constructor<?> c : sessionClass.getDeclaredConstructors()) {
                Class<?>[] p = c.getParameterTypes();
                Object[] a = new Object[p.length];
                int strings = 0;
                boolean valid = true;
                for (int i = 0; i < p.length; i++) {
                    if (p[i] == String.class) {
                        a[i] = strings == 0 ? nickname : (strings == 1 ? uuid : "");
                        strings++;
                    } else if (p[i] == Optional.class) {
                        a[i] = Optional.empty();
                    } else if (p[i].isEnum()) {
                        Object found = null;
                        for (Object e : p[i].getEnumConstants()) {
                            String n = e.toString();
                            if (n.equalsIgnoreCase("MOJANG") || n.equalsIgnoreCase("MSA") || n.equalsIgnoreCase("LEGACY")) { found = e; break; }
                        }
                        if (found == null && p[i].getEnumConstants().length > 0) found = p[i].getEnumConstants()[0];
                        a[i] = found;
                    } else if (p[i] == boolean.class || p[i] == Boolean.class) {
                        a[i] = false;
                    } else if (p[i] == int.class || p[i] == Integer.class) {
                        a[i] = 0;
                    } else {
                        valid = false; break;
                    }
                }
                if (valid && strings >= 2) {
                    c.setAccessible(true);
                    try { session = c.newInstance(a); break; } catch (Throwable ignored) {}
                }
            }
            if (session == null) return false;
            ((ru.perry.visuals.mixin.MinecraftClientSessionAccessor) mc).perry$setSession((net.minecraft.client.session.Session) session);
            return true;
        } catch (Throwable t) {
            t.printStackTrace();
            return false;
        }
    }
}
