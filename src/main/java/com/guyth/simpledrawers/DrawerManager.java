package com.guyth.simpledrawers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class DrawerManager {
    private final SimpleDrawersPlugin plugin;
    private final Map<String, DrawerData> drawers = new HashMap<>();
    private final File dataFile;
    private final NamespacedKey drawerItemKey;
    private final NamespacedKey upgradeItemKey;

    public DrawerManager(SimpleDrawersPlugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "drawers.yml");
        this.drawerItemKey = new NamespacedKey(plugin, "is_drawer");
        this.upgradeItemKey = new NamespacedKey(plugin, "is_upgrade");
    }

    public NamespacedKey getDrawerItemKey() { return drawerItemKey; }
    public NamespacedKey getUpgradeItemKey() { return upgradeItemKey; }

    public String toLocKey(Location loc) {
        return loc.getWorld().getName() + ";" + loc.getBlockX() + ";" + loc.getBlockY() + ";" + loc.getBlockZ();
    }

    public Location fromLocKey(String key) {
        String[] parts = key.split(";");
        if (parts.length != 4) return null;
        World w = Bukkit.getWorld(parts[0]);
        if (w == null) return null;
        return new Location(w, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
    }

    public DrawerData getDrawer(Location loc) {
        return drawers.get(toLocKey(loc));
    }

    public void createDrawer(Location loc, int tier) {
        String key = toLocKey(loc);
        DrawerData data = new DrawerData(key, null, 0, tier, null);
        drawers.put(key, data);
        updateDisplay(loc, data);
        saveAll();
    }

    public void removeDrawer(Location loc) {
        String key = toLocKey(loc);
        DrawerData data = drawers.remove(key);
        if (data != null && data.getDisplayEntityId() != null) {
            Entity entity = Bukkit.getEntity(data.getDisplayEntityId());
            if (entity != null) entity.remove();
        }
        saveAll();
    }

    public int getMaxCapacity(int tier) {
        return plugin.getConfig().getInt("tiers." + tier + ".capacity", 2048);
    }

    public int getMaxTier() {
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("tiers");
        if (sec == null) return 1;
        return sec.getKeys(false).stream().mapToInt(Integer::parseInt).max().orElse(1);
    }

    public ItemStack createDrawerItem(int tier) {
        ItemStack item = new ItemStack(Material.BARREL);
        ItemMeta meta = item.getItemMeta();
        String rawName = plugin.getConfig().getString("tiers." + tier + ".name", "&fStorage Drawer");
        meta.displayName(LegacyComponentSerializer.legacyAmpersand().deserialize(rawName));
        meta.lore(List.of(
                LegacyComponentSerializer.legacyAmpersand().deserialize("&7ความจุสูงสุด: &e" + getMaxCapacity(tier) + " &7ชิ้น"),
                LegacyComponentSerializer.legacyAmpersand().deserialize("&7คลิกขวาเพื่อเก็บของ / คลิกซ้ายเพื่อหยิบของ")
        ));
        meta.getPersistentDataContainer().set(drawerItemKey, PersistentDataType.INTEGER, tier);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createUpgradeItem() {
        ItemStack item = new ItemStack(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(LegacyComponentSerializer.legacyAmpersand().deserialize("&6Drawer Capacity Upgrade"));
        meta.lore(List.of(
                LegacyComponentSerializer.legacyAmpersand().deserialize("&7ถือแล้วคลิกขวาที่กล่อง Drawer เพื่ออัปเกรดระดับ")
        ));
        meta.getPersistentDataContainer().set(upgradeItemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public void updateDisplay(Location blockLoc, DrawerData data) {
        Block block = blockLoc.getBlock();
        BlockFace facing = BlockFace.NORTH;
        if (block.getBlockData() instanceof Directional dir) {
            facing = dir.getFacing();
        }
        if (facing == BlockFace.UP || facing == BlockFace.DOWN) {
            facing = BlockFace.NORTH;
        }

        TextDisplay display = null;
        if (data.getDisplayEntityId() != null) {
            Entity existing = Bukkit.getEntity(data.getDisplayEntityId());
            if (existing instanceof TextDisplay td) {
                display = td;
            }
        }

        Location spawnLoc = blockLoc.clone().add(0.5, 0.5, 0.5).add(facing.getDirection().multiply(0.52));
        float yaw = switch (facing) {
            case SOUTH -> 0f;
            case WEST -> 90f;
            case NORTH -> 180f;
            case EAST -> -90f;
            default -> 0f;
        };
        spawnLoc.setYaw(yaw);
        spawnLoc.setPitch(0f);

        if (display == null) {
            display = (TextDisplay) blockLoc.getWorld().spawnEntity(spawnLoc, EntityType.TEXT_DISPLAY);
            display.setBillboard(Display.Billboard.FIXED);
            display.setAlignment(TextDisplay.TextAlignment.CENTER);
            display.setShadowed(true);
            display.setTransformation(new Transformation(
                    new Vector3f(0f, -0.15f, 0f),
                    new AxisAngle4f(0f, 0f, 0f, 1f),
                    new Vector3f(0.45f, 0.45f, 0.45f),
                    new AxisAngle4f(0f, 0f, 0f, 1f)
            ));
            data.setDisplayEntityId(display.getUniqueId());
        } else {
            display.teleport(spawnLoc);
        }

        String itemName = (data.getItemTemplate() == null || data.getAmount() <= 0)
                ? "&7(ว่างเปล่า)"
                : "&e" + data.getItemTemplate().getType().name();
        String text = itemName + "\n&f" + data.getAmount() + " &7/ &a" + getMaxCapacity(data.getTier()) + "\n&8[Tier " + data.getTier() + "]";
        display.text(LegacyComponentSerializer.legacyAmpersand().deserialize(text));
    }

    public void saveAll() {
        YamlConfiguration config = new YamlConfiguration();
        for (Map.Entry<String, DrawerData> entry : drawers.entrySet()) {
            String key = entry.getKey();
            DrawerData data = entry.getValue();
            config.set("drawers." + key + ".item", data.getItemTemplate());
            config.set("drawers." + key + ".amount", data.getAmount());
            config.set("drawers." + key + ".tier", data.getTier());
            if (data.getDisplayEntityId() != null) {
                config.set("drawers." + key + ".displayId", data.getDisplayEntityId().toString());
            }
        }
        try {
            config.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save drawers.yml: " + e.getMessage());
        }
    }

    public void loadAll() {
        drawers.clear();
        if (!dataFile.exists()) return;
        YamlConfiguration config = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection sec = config.getConfigurationSection("drawers");
        if (sec == null) return;

        for (String key : sec.getKeys(false)) {
            ItemStack item = sec.getItemStack(key + ".item");
            int amount = sec.getInt(key + ".amount", 0);
            int tier = sec.getInt(key + ".tier", 1);
            String uuidStr = sec.getString(key + ".displayId");
            UUID uuid = uuidStr != null ? UUID.fromString(uuidStr) : null;

            DrawerData data = new DrawerData(key, item, amount, tier, uuid);
            drawers.put(key, data);

            Location loc = fromLocKey(key);
            if (loc != null && loc.isChunkLoaded()) {
                updateDisplay(loc, data);
            }
        }
    }
}
