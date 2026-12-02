package dev.battlepedia;

import dev.battlepedia.data.CatalogEntry;
import dev.battlepedia.data.CatalogStore;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

/** Remembers artifact names found in the seven Artifact Bag chest pages. */
final class ArtifactBagTracker {
    private static final Set<String> OWNED = new LinkedHashSet<>();
    private static boolean loaded;

    private ArtifactBagTracker() {}

    static synchronized void load() {
        if (loaded) return;
        loaded = true;
        Properties properties = new Properties();
        try (var reader = Files.newBufferedReader(CatalogStore.dir().resolve("artifact-bag.properties"))) {
            properties.load(reader);
            String value = properties.getProperty("owned", "");
            for (String name : value.split("\\n")) {
                if (!name.isBlank()) OWNED.add(normal(name));
            }
        } catch (IOException ignored) {}
    }

    /** Called every client tick; it only reads the 54 container slots and never clicks them. */
    static synchronized void scan(MinecraftClient client) {
        if (!(client.currentScreen instanceof HandledScreen<?> screen)
                || !"Artifact Bag".equalsIgnoreCase(screen.getTitle().getString())) return;
        load();

        Set<String> known = CatalogStore.INSTANCE.snapshot().entries().stream()
                .filter(entry -> "Artifacts".equals(entry.category))
                .map(entry -> normal(entry.baseName()))
                .collect(Collectors.toSet());
        boolean changed = false;
        var slots = screen.getScreenHandler().slots;
        int limit = Math.min(54, slots.size());
        for (int i = 0; i < limit; i++) {
            ItemStack stack = slots.get(i).getStack();
            if (stack.isEmpty()) continue;
            String name = normal(stack.getName().getString());
            if (known.contains(name) && OWNED.add(name)) changed = true;
        }
        if (changed) save();
    }

    static synchronized boolean owns(CatalogEntry entry) {
        load();
        return OWNED.contains(normal(entry.baseName()));
    }

    static synchronized int ownedCount() {
        load();
        return OWNED.size();
    }

    private static String normal(String value) {
        return value == null ? "" : value.replaceAll("(?i)§[0-9a-fk-or]", "")
                .replaceFirst("(?i)^(mythic|legendary|epic|rare|uncommon|common)\\s+", "")
                .trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static void save() {
        Properties properties = new Properties();
        properties.setProperty("owned", String.join("\\n", OWNED));
        try {
            Files.createDirectories(CatalogStore.dir());
            try (var writer = Files.newBufferedWriter(CatalogStore.dir().resolve("artifact-bag.properties"))) {
                properties.store(writer, "BattlePedia Artifact Bag ownership");
            }
        } catch (IOException ignored) {}
    }
}
