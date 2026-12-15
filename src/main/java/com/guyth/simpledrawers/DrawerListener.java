package com.guyth.simpledrawers;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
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

import java.util.HashMap;

public class DrawerListener implements Listener {
    private final SimpleDrawersPlugin plugin;
    private final DrawerManager manager;

    public DrawerListener(SimpleDrawersPlugin plugin, DrawerManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    private void msg(Player player, String path, String... replacements) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String text = plugin.getConfig().getString("messages." + path, "");
        for (int i = 0; i < replacements.length - 1; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(prefix + text));
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        ItemStack item = event.getItemInHand();
        if (!item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        Integer tier = meta.getPersistentDataContainer().get(manager.getDrawerItemKey(), PersistentDataType.INTEGER);
        if (tier != null) {
            manager.createDrawer(event.getBlock().getLocation(), tier);
            event.getPlayer().playSound(event.getBlock().getLocation(), Sound.BLOCK_WOOD_PLACE, 1f, 1.2f);
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        DrawerData data = manager.getDrawer(block.getLocation());
        if (data == null) return;

        event.setDropItems(false);
        block.getWorld().dropItemNaturally(block.getLocation(), manager.createDrawerItem(data.getTier()));

        if (data.getItemTemplate() != null && data.getAmount() > 0) {
            int remaining = data.getAmount();
            int maxStack = data.getItemTemplate().getMaxStackSize();
            while (remaining > 0) {
                int dropCount = Math.min(remaining, maxStack);
                ItemStack drop = data.getItemTemplate().clone();
                drop.setAmount(dropCount);
                block.getWorld().dropItemNaturally(block.getLocation(), drop);
                remaining -= dropCount;
            }
        }
        manager.removeDrawer(block.getLocation());
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Block block = event.getClickedBlock();
        if (block == null) return;

        DrawerData data = manager.getDrawer(block.getLocation());
        if (data == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();
        ItemStack inHand = player.getInventory().getItemInMainHand();

        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            if (inHand.getType().isAir()) return;

            // ตรวจสอบไอเทมอัปเกรด
            if (inHand.hasItemMeta() && inHand.getItemMeta().getPersistentDataContainer().has(manager.getUpgradeItemKey(), PersistentDataType.BYTE)) {
                int maxTier = manager.getMaxTier();
                if (data.getTier() >= maxTier) {
                    msg(player, "max-tier");
                    return;
                }
                int nextTier = data.getTier() + 1;
                data.setTier(nextTier);
                inHand.setAmount(inHand.getAmount() - 1);
                manager.updateDisplay(block.getLocation(), data);
                manager.saveAll();
                player.playSound(block.getLocation(), Sound.BLOCK_ANVIL_USE, 0.8f, 1.3f);
                msg(player, "upgraded", "%tier%", String.valueOf(nextTier), "%capacity%", String.valueOf(manager.getMaxCapacity(nextTier)));
                return;
            }

            // ป้องกันการเอา Drawer ซ้อนลง Drawer
            if (inHand.hasItemMeta() && inHand.getItemMeta().getPersistentDataContainer().has(manager.getDrawerItemKey(), PersistentDataType.INTEGER)) {
                return;
            }

            int maxCap = manager.getMaxCapacity(data.getTier());
            if (data.getAmount() >= maxCap) {
                msg(player, "drawer-full");
                return;
            }

            if (data.getItemTemplate() == null || data.getAmount() == 0) {
                ItemStack template = inHand.clone();
                template.setAmount(1);
                data.setItemTemplate(template);
            } else if (!data.getItemTemplate().isSimilar(inHand)) {
                msg(player, "wrong-item");
                return;
            }

            int space = maxCap - data.getAmount();
            int toAdd = Math.min(inHand.getAmount(), space);
            data.setAmount(data.getAmount() + toAdd);
            inHand.setAmount(inHand.getAmount() - toAdd);
            player.playSound(block.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.5f, 1.4f);

            manager.updateDisplay(block.getLocation(), data);
            manager.saveAll();

        } else if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            if (data.getItemTemplate() == null || data.getAmount() <= 0) return;

            int request = player.isSneaking() ? data.getItemTemplate().getMaxStackSize() : 1;
            int take = Math.min(request, data.getAmount());

            ItemStack give = data.getItemTemplate().clone();
            give.setAmount(take);

            HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(give);
            int notGiven = leftover.values().stream().mapToInt(ItemStack::getAmount).sum();
            int actualTaken = take - notGiven;

            if (actualTaken > 0) {
                data.setAmount(data.getAmount() - actualTaken);
                if (data.getAmount() <= 0) {
                    data.setItemTemplate(null);
                }
                player.playSound(block.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.5f, 0.9f);
                manager.updateDisplay(block.getLocation(), data);
                manager.saveAll();
            }
        }
    }
}
