package com.mb.emotcraft;

import com.mb.emotcraft.EmoteCacheManager.EmoteEntry;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Optional reflection-based integration with CrafOps-Compat (crafops_fix) emote folders.
 * Safely degrades to no-op when CrafOps-Compat is not installed.
 */
public final class CrafOpsCompatHelper {

    public enum ItemKind {
        BACK,
        FOLDER,
        EMOTE
    }

    public static final class ListItem {
        public final ItemKind kind;
        public final String folderName;
        public final String folderPath;
        public final int folderEmoteCount;
        public final EmoteEntry emote;

        private ListItem(ItemKind kind, String folderName, String folderPath, int folderEmoteCount, EmoteEntry emote) {
            this.kind = kind;
            this.folderName = folderName;
            this.folderPath = folderPath;
            this.folderEmoteCount = folderEmoteCount;
            this.emote = emote;
        }

        public static ListItem back(String parentPath) {
            return new ListItem(ItemKind.BACK, "..", parentPath, 0, null);
        }

        public static ListItem folder(String name, String fullPath, int count) {
            return new ListItem(ItemKind.FOLDER, name, fullPath, count, null);
        }

        public static ListItem emote(EmoteEntry entry) {
            return new ListItem(ItemKind.EMOTE, null, null, 0, entry);
        }
    }

    private static boolean initialized = false;
    private static Method folderOfMethod = null;
    private static Method configGetMethod = null;

    private CrafOpsCompatHelper() {}

    private static void initIfNeeded() {
        if (initialized) {
            return;
        }
        initialized = true;
        try {
            Class<?> registryClass = Class.forName("net.ppekkungz.crafops_fix.client.emote.FolderRegistry");
            folderOfMethod = registryClass.getMethod("folderOf", UUID.class);
        } catch (Throwable ignored) {
            folderOfMethod = null;
        }
        try {
            Class<?> cfgClass = Class.forName("net.ppekkungz.crafops_fix.config.CraftOpsConfig");
            configGetMethod = cfgClass.getMethod("get");
        } catch (Throwable ignored) {
            configGetMethod = null;
        }
    }

    public static boolean isFolderSupportActive() {
        initIfNeeded();
        if (folderOfMethod == null) {
            return false;
        }
        if (configGetMethod != null) {
            try {
                Object cfg = configGetMethod.invoke(null);
                if (cfg != null) {
                    Field emoteField = cfg.getClass().getField("emote");
                    Object emoteSection = emoteField.get(cfg);
                    if (emoteSection != null) {
                        Field enabledField = emoteSection.getClass().getField("foldersEnabled");
                        return enabledField.getBoolean(emoteSection);
                    }
                }
            } catch (Throwable ignored) {
                // Fall back to true if FolderRegistry is present
            }
        }
        return true;
    }

    public static String getFolderOf(UUID uuid) {
        if (uuid == null || !isFolderSupportActive()) {
            return "";
        }
        try {
            Object res = folderOfMethod.invoke(null, uuid);
            if (res instanceof String s) {
                String normalized = s.replace('\\', '/').trim();
                while (normalized.startsWith("/")) normalized = normalized.substring(1);
                while (normalized.endsWith("/")) normalized = normalized.substring(0, normalized.length() - 1);
                return normalized;
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    public static String getParentFolder(String folderPath) {
        if (folderPath == null || folderPath.isEmpty()) {
            return "";
        }
        int idx = folderPath.lastIndexOf('/');
        return idx > 0 ? folderPath.substring(0, idx) : "";
    }

    public static List<ListItem> buildDisplayItems(List<EmoteEntry> filteredEntries, String currentFolder, String query) {
        boolean searching = query != null && !query.isBlank();
        if (searching || !isFolderSupportActive()) {
            List<ListItem> items = new ArrayList<>(filteredEntries.size());
            for (EmoteEntry entry : filteredEntries) {
                items.add(ListItem.emote(entry));
            }
            return items;
        }

        String activeFolder = currentFolder == null ? "" : currentFolder;
        Map<String, Integer> childFolderCounts = new LinkedHashMap<>();
        List<EmoteEntry> directEmotes = new ArrayList<>();

        for (EmoteEntry entry : filteredEntries) {
            String folder = getFolderOf(entry.holder.getUuid());
            if (folder.equals(activeFolder)) {
                directEmotes.add(entry);
            } else if (activeFolder.isEmpty() && !folder.isEmpty()) {
                int slash = folder.indexOf('/');
                String childName = slash >= 0 ? folder.substring(0, slash) : folder;
                childFolderCounts.merge(childName, 1, Integer::sum);
            } else if (!activeFolder.isEmpty() && folder.startsWith(activeFolder + "/")) {
                String rest = folder.substring(activeFolder.length() + 1);
                int slash = rest.indexOf('/');
                String childName = slash >= 0 ? rest.substring(0, slash) : rest;
                childFolderCounts.merge(childName, 1, Integer::sum);
            }
        }

        List<ListItem> result = new ArrayList<>();
        if (!activeFolder.isEmpty()) {
            result.add(ListItem.back(getParentFolder(activeFolder)));
        }

        List<String> sortedFolders = new ArrayList<>(childFolderCounts.keySet());
        sortedFolders.sort(Comparator.comparing(s -> s.toLowerCase(Locale.ROOT)));
        for (String name : sortedFolders) {
            String fullPath = activeFolder.isEmpty() ? name : (activeFolder + "/" + name);
            result.add(ListItem.folder(name, fullPath, childFolderCounts.get(name)));
        }

        for (EmoteEntry entry : directEmotes) {
            result.add(ListItem.emote(entry));
        }
        return result;
    }
}
