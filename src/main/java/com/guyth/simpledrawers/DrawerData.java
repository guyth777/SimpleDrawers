package com.guyth.simpledrawers;

import org.bukkit.inventory.ItemStack;
import java.util.UUID;

public class DrawerData {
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

    public String getLocationKey() { return locationKey; }
    public ItemStack getItemTemplate() { return itemTemplate; }
    public void setItemTemplate(ItemStack itemTemplate) { this.itemTemplate = itemTemplate; }
    public int getAmount() { return amount; }
    public void setAmount(int amount) { this.amount = amount; }
    public int getTier() { return tier; }
    public void setTier(int tier) { this.tier = tier; }
    public UUID getDisplayEntityId() { return displayEntityId; }
    public void setDisplayEntityId(UUID displayEntityId) { this.displayEntityId = displayEntityId; }
}
