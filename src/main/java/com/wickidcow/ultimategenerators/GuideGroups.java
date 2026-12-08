package com.wickidcow.ultimategenerators;

import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.groups.NestedItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.groups.SubItemGroup;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Native guide hierarchy. No custom inventory routing or duplicated item registrations. */
record GuideGroups(ItemGroup components, ItemGroup machines, ItemGroup generators,
                   ItemGroup storage, ItemGroup modular) {

    static GuideGroups create(UltimateGenerators addon) {
        NestedItemGroup root = new NestedItemGroup(new NamespacedKey(addon, "ultimate_generators"),
                icon(Material.BLAST_FURNACE, "Ultimate Generators"));
        GuideGroups groups = new GuideGroups(
                child(addon, root, "components", "Components and Fuels", Material.BLAZE_POWDER),
                child(addon, root, "machines", "Processing Machines", Material.FURNACE),
                child(addon, root, "generators", "Generators", Material.DAYLIGHT_DETECTOR),
                child(addon, root, "electricity_storage", "Electricity Storage", Material.REDSTONE_BLOCK),
                child(addon, root, "modular_generators", "Modular Generators", Material.PURPLE_STAINED_GLASS));
        root.register(addon);
        return groups;
    }

    private static ItemGroup child(UltimateGenerators addon, NestedItemGroup root,
                                   String key, String title, Material material) {
        return new SubItemGroup(new NamespacedKey(addon, key), root, icon(material, title));
    }

    private static ItemStack icon(Material material, String title) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(title, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        stack.setItemMeta(meta);
        return stack;
    }
}
