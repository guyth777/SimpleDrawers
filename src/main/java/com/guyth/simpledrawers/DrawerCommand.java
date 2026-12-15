package com.guyth.simpledrawers;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class DrawerCommand implements CommandExecutor, TabCompleter {
    private final SimpleDrawersPlugin plugin;
    private final DrawerManager manager;

    public DrawerCommand(SimpleDrawersPlugin plugin, DrawerManager manager) {
        this.plugin = plugin;
        this.manager = manager;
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
                player.getInventory().addItem(manager.createDrawerItem(tier));
                player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize("&aเสก Drawer Tier " + tier + " เรียบร้อยแล้ว!"));
            }
            case "upgrade" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("คำสั่งนี้ใช้ได้เฉพาะผู้เล่นในเกม");
                    return true;
                }
                player.getInventory().addItem(manager.createUpgradeItem());
                player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize("&aเสกไอเทมอัปเกรด Drawer เรียบร้อยแล้ว!"));
            }
            case "reload" -> {
                plugin.reloadConfig();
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
