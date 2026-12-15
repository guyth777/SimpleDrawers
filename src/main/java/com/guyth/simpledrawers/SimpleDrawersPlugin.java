package com.guyth.simpledrawers;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class SimpleDrawersPlugin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private final Map<String, DrawerData> drawers = new HashMap<>();
    private File dataFile;
    private NamespacedKey drawerItemKey;
    private NamespacedKey upgradeItemKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.dataFile = new File(getDataFolder(), "drawers.yml");
        this.drawerItemKey = new NamespacedKey(this, "is_drawer");
        this.upgradeItemKey = new NamespacedKey(this, "is_upgrade");

        loadAll();

        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("drawer") != null) {
            getCommand("drawer").setExecutor(this);
            getCommand("drawer").setTabCompleter(this);
        }
        getLogger().info("SimpleDrawers enabled successfully!");
    }

    @Override
    public void onDisable() {
        saveAll();
    }

    public static class DrawerData {
        private final String locationKey;
        private ItemStack itemTemplate;
        private int amount;
        private int tier;
        private UUID displayEntityId;

        public DrawerData(String locationKey, ItemStack itemTemplate, int amount, int tier, UUID displayEntityId) {
            this.locationKey = locationKey;
            this.itemTemplate = itemTemplate;
            this.amount = amount;
            this.tier = tier;
            this.displayEntityId = displayEntityId;
        }
    }

    private String toLocKey(Location loc) {
        return loc.getWorld().getName() + ";" + loc.getBlockX() + ";" + loc.getBlockY() + ";" + loc.getBlockZ();
    }

    private Location fromLocKey(String key) {
        String[] parts = key.split(";");
        if (parts.length != 4) return null;
        World w = Bukkit.getWorld(parts[0]);
        if (w == null) return null;
        return new Location(w, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
    }

    private int getMaxCapacity(int tier) {
        return getConfig().getInt("tiers." + tier + ".capacity", 2048);
    }

    private int getMaxTier() {
        ConfigurationSection sec = getConfig().getConfigurationSection("tiers");
        if (sec == null) return 1;
        return sec.getKeys(false).stream().mapToInt(Integer::parseInt).max().orElse(1);
    }

    private ItemStack createDrawerItem(int tier) {
        ItemStack item = new ItemStack(Material.BARREL);
        ItemMeta meta = item.getItemMeta();
        String rawName = getConfig().getString("tiers." + tier + ".name", "&fStorage Drawer");
        meta.displayName(LegacyComponentSerializer.legacyAmpersand().deserialize(rawName));
        meta.lore(List.of(
                LegacyComponentSerializer.legacyAmpersand().deserialize("&7ความจุสูงสุด: &e" + getMaxCapacity(tier) + " &7ชิ้น"),
                LegacyComponentSerializer.legacyAmpersand().deserialize("&7คลิกขวาเพื่อเก็บของ / คลิกซ้ายเพื่อหยิบของ")
        ));
        meta.getPersistentDataContainer().set(drawerItemKey, PersistentDataType.INTEGER, tier);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createUpgradeItem() {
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

    private void updateDisplay(Location blockLoc, DrawerData data) {
        Block block = blockLoc.getBlock();
        BlockFace facing = BlockFace.NORTH;
        if (block.getBlockData() instanceof Directional dir) {
            facing = dir.getFacing();
        }
        if (facing == BlockFace.UP || facing == BlockFace.DOWN) {
            facing = BlockFace.NORTH;
        }

        TextDisplay display = null;
        if (data.displayEntityId != null) {
            Entity existing = Bukkit.getEntity(data.displayEntityId);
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
            data.displayEntityId = display.getUniqueId();
        } else {
            display.teleport(spawnLoc);
        }

        String itemName = (data.itemTemplate == null || data.amount <= 0)
                ? "&7(ว่างเปล่า)"
                : "&e" + data.itemTemplate.getType().name();
        String text = itemName + "\n&f" + data.amount + " &7/ &a" + getMaxCapacity(data.tier) + "\n&8[Tier " + data.tier + "]";
        display.text(LegacyComponentSerializer.legacyAmpersand().deserialize(text));
    }

    private void saveAll() {
        YamlConfiguration config = new YamlConfiguration();
        for (Map.Entry<String, DrawerData> entry : drawers.entrySet()) {
            String key = entry.getKey();
            DrawerData data = entry.getValue();
            config.set("drawers." + key + ".item", data.itemTemplate);
            config.set("drawers." + key + ".amount", data.amount);
            config.set("drawers." + key + ".tier", data.tier);
            if (data.displayEntityId != null) {
                config.set("drawers." + key + ".displayId", data.displayEntityId.toString());
            }
        }
        try {
            config.save(dataFile);
        } catch (IOException e) {
            getLogger().severe("Failed to save drawers.yml: " + e.getMessage());
        }
    }

    private void loadAll() {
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

    private void msg(Player player, String path, String... replacements) {
        String prefix = getConfig().getString("messages.prefix", "&8[&6Drawer&8] &r");
        String text = getConfig().getString("messages." + path, "");
        for (int i = 0; i < replacements.length - 1; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(prefix + text));
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        ItemStack item = event.getItemInHand();
        if (!item.hasItemMeta()) return;
        Integer tier = item.getItemMeta().getPersistentDataContainer().get(drawerItemKey, PersistentDataType.INTEGER);
        if (tier != null) {
            Location loc = event.getBlock().getLocation();
            String key = toLocKey(loc);
            DrawerData data = new DrawerData(key, null, 0, tier, null);
            drawers.put(key, data);
            updateDisplay(loc, data);
            saveAll();
            event.getPlayer().playSound(loc, Sound.BLOCK_WOOD_PLACE, 1f, 1.2f);
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        String key = toLocKey(block.getLocation());
        DrawerData data = drawers.remove(key);
        if (data == null) return;

        event.setDropItems(false);
        block.getWorld().dropItemNaturally(block.getLocation(), createDrawerItem(data.tier));

        if (data.itemTemplate != null && data.amount > 0) {
            int remaining = data.amount;
            int maxStack = data.itemTemplate.getMaxStackSize();
            while (remaining > 0) {
                int dropCount = Math.min(remaining, maxStack);
                ItemStack drop = data.itemTemplate.clone();
                drop.setAmount(dropCount);
                block.getWorld().dropItemNaturally(block.getLocation(), drop);
                remaining -= dropCount;
            }
        }

        if (data.displayEntityId != null) {
            Entity entity = Bukkit.getEntity(data.displayEntityId);
            if (entity != null) entity.remove();
        }
        saveAll();
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Block block = event.getClickedBlock();
        if (block == null) return;

        DrawerData data = drawers.get(toLocKey(block.getLocation()));
        if (data == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();
        ItemStack inHand = player.getInventory().getItemInMainHand();

        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            if (inHand.getType().isAir()) return;

            if (inHand.hasItemMeta() && inHand.getItemMeta().getPersistentDataContainer().has(upgradeItemKey, PersistentDataType.BYTE)) {
                int maxTier = getMaxTier();
                if (data.tier >= maxTier) {
                    msg(player, "max-tier");
                    return;
                }
                int nextTier = data.tier + 1;
                data.tier = nextTier;
                inHand.setAmount(inHand.getAmount() - 1);
                updateDisplay(block.getLocation(), data);
                saveAll();
                player.playSound(block.getLocation(), Sound.BLOCK_ANVIL_USE, 0.8f, 1.3f);
                msg(player, "upgraded", "%tier%", String.valueOf(nextTier), "%capacity%", String.valueOf(getMaxCapacity(nextTier)));
                return;
            }

            if (inHand.hasItemMeta() && inHand.getItemMeta().getPersistentDataContainer().has(drawerItemKey, PersistentDataType.INTEGER)) {
                return;
            }

            int maxCap = getMaxCapacity(data.tier);
            if (data.amount >= maxCap) {
                msg(player, "drawer-full");
                return;
            }

            if (data.itemTemplate == null || data.amount == 0) {
                ItemStack template = inHand.clone();
                template.setAmount(1);
                data.itemTemplate = template;
            } else if (!data.itemTemplate.isSimilar(inHand)) {
                msg(player, "wrong-item");
                return;
            }

            int space = maxCap - data.amount;
            int toAdd = Math.min(inHand.getAmount(), space);
            data.amount += toAdd;
            inHand.setAmount(inHand.getAmount() - toAdd);
            player.playSound(block.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.5f, 1.4f);

            updateDisplay(block.getLocation(), data);
            saveAll();

        } else if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            if (data.itemTemplate == null || data.amount <= 0) return;

            int request = player.isSneaking() ? data.itemTemplate.getMaxStackSize() : 1;
            int take = Math.min(request, data.amount);

            ItemStack give = data.itemTemplate.clone();
            give.setAmount(take);

            HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(give);
            int notGiven = leftover.values().stream().mapToInt(ItemStack::getAmount).sum();
            int actualTaken = take - notGiven;

            if (actualTaken > 0) {
                data.amount -= actualTaken;
                if (data.amount <= 0) {
                    data.itemTemplate = null;
                }
                player.playSound(block.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.5f, 0.9f);
                updateDisplay(block.getLocation(), data);
                saveAll();
            }
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("simpledrawers.admin")) {
            sender.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize("&cคุณไม่มีสิทธิ์ใช้คำสั่งนี้"));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize("&eใช้คำสั่ง: /drawer <give [tier] | upgrade | reload>"));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "give" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("คำสั่งนี้ใช้ได้เฉพาะผู้เล่นในเกม");
                    return true;
                }
                int tier = 1;
                if (args.length >= 2) {
                    try {
                        tier = Integer.parseInt(args[1]);
                    } catch (NumberFormatException ignored) {}
                }
                player.getInventory().addItem(createDrawerItem(tier));
                player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize("&aเสก Drawer Tier " + tier + " เรียบร้อยแล้ว!"));
            }
            case "upgrade" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("คำสั่งนี้ใช้ได้เฉพาะผู้เล่นในเกม");
                    return true;
                }
                player.getInventory().addItem(createUpgradeItem());
                player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize("&aเสกไอเทมอัปเกรด Drawer เรียบร้อยแล้ว!"));
            }
            case "reload" -> {
                reloadConfig();
                sender.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize("&aรีโหลด config.yml สำเร็จ!"));
            }
            default -> sender.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize("&eใช้คำสั่ง: /drawer <give [tier] | upgrade | reload>"));
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("give", "upgrade", "reload");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            return List.of("1", "2", "3", "4");
        }
        return List.of();
    }
}
