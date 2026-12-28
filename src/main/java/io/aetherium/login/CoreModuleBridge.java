package io.aetherium.login;

import org.bukkit.Bukkit;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;

final class CoreModuleBridge {
    private static final AtomicReference<String> STATE = new AtomicReference<>("no disponible (modo independiente)");
    private CoreModuleBridge() {}

    static String status() { return STATE.get(); }

    static void tryRegister(AetheriumLoginPlugin plugin) {
        try {
            ClassLoader loader = plugin.getClass().getClassLoader();
            Class<?> moduleType = Class.forName("io.aetherium.api.AetheriumModule", false, loader);
            Class<?> descriptorType = Class.forName("io.aetherium.api.ModuleDescriptor", false, loader);
            Class<?> platformType = Class.forName("io.aetherium.api.ModulePlatform", false, loader);
            Class<?> registryType = Class.forName("io.aetherium.api.ModuleRegistry", false, loader);
            Object platform = Enum.valueOf((Class) platformType, "PAPER");
            Constructor<?> descriptorConstructor = descriptorType.getConstructor(
                    String.class, String.class, platformType, String.class, List.class);
            Object descriptor = descriptorConstructor.newInstance(
                    "aetherium:login-security", plugin.getDescription().getVersion(),
                    platform, "^0.4.0", List.of());
            Object module = Proxy.newProxyInstance(loader, new Class<?>[]{moduleType}, (proxy, method, args) -> {
                if (method.getName().equals("descriptor")) return descriptor;
                if (method.getName().equals("toString")) return "AetheriumLoginSecurityModule";
                return null;
            });
            Object registration = Bukkit.getServicesManager().getRegistration(registryType);
            if (registration == null) {
                STATE.set("CORE no encontrado; modo independiente");
                return;
            }
            Object registry = registration.getClass().getMethod("getProvider").invoke(registration);
            Method register = registryType.getMethod("register", moduleType);
            register.invoke(registry, module);
            STATE.set("registrado en AETHERIUM-CORE");
        } catch (ClassNotFoundException exception) {
            STATE.set("API de CORE no disponible; modo independiente");
        } catch (Exception exception) {
            plugin.getLogger().warning("AETHERIUM-CORE integration unavailable: " + exception.getMessage());
            STATE.set("no conectado (modo independiente)");
        }
    }
}
