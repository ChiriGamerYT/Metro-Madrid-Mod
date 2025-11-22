package com.chiridev.metro.util;

import net.minecraft.commands.CommandSourceStack;

import java.lang.reflect.Method;
import java.util.function.Predicate;

public final class PermissionUtil {

    private static final Method PERMISSIONS_METHOD;
    private static final boolean HAS_PERMISSION_API;

    static {
        Method found = null;
        boolean available = false;
        try {
            Class<?> perms = Class.forName("me.lucko.fabric.api.permissions.v0.Permissions");
            found = perms.getMethod("check", CommandSourceStack.class, String.class, int.class);
            available = true;
        } catch (Throwable ignored) {
        }
        PERMISSIONS_METHOD = found;
        HAS_PERMISSION_API = available;
    }

    private PermissionUtil() {
    }

    public static boolean check(CommandSourceStack source, String permission, int fallbackLevel) {
        if (source == null) return false;
        if (HAS_PERMISSION_API && PERMISSIONS_METHOD != null) {
            try {
                return (boolean) PERMISSIONS_METHOD.invoke(null, source, permission, fallbackLevel);
            } catch (Throwable ignored) {
            }
        }
        return source.hasPermission(fallbackLevel);
    }

    public static Predicate<CommandSourceStack> require(String permission, int fallbackLevel) {
        return source -> check(source, permission, fallbackLevel);
    }
}
