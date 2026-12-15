package com.wickidcow.ultimategenerators;

import io.github.thebusybiscuit.slimefun4.api.diagnostics.AddonDoctor;
import io.github.thebusybiscuit.slimefun4.api.diagnostics.AddonDoctorReport;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.libraries.dough.items.CustomItemStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.ServicePriority;

/** Read-only Legacy Doctor integration. Never inspects or changes live inventories or blocks. */
final class CatalogueDoctor implements AddonDoctor {
    private final UltimateGenerators addon;
    private final List<String> expectedIds;

    private CatalogueDoctor(UltimateGenerators addon, List<String> ids) {
        this.addon = addon;
        this.expectedIds = ids.stream().distinct().sorted().toList();
    }

    static void register(UltimateGenerators addon, List<String> ids) {
        Bukkit.getServicesManager().register(AddonDoctor.class,
                new CatalogueDoctor(addon, ids), addon, ServicePriority.Normal);
        addon.getLogger().info("Registered read-only Slimefun Addon Doctor diagnostics.");
    }

    @Override
    public String getAddonName() {
        return "UltimateGenerators";
    }

    @Override
    public AddonDoctorReport runDoctor(boolean repair) {
        List<String> details = new ArrayList<>();
        details.add("Scope: registered catalogue, native guide/recipe registry and detached canonical item copies only.");
        details.add("Historical IDs are not aliases. No stored item, world or machine migration is enabled.");
        if (repair) {
            details.add("Repair requested: this provider is read-only; no items will be rewritten.");
        }
        // The native detached Bukkit inventory operations are certified only on Paper/Purpur's
        // main thread. Do not move a Doctor command onto a region or block waiting for a task.
        if (Slimefun.getSchedulerService().isFolia() || !Bukkit.isPrimaryThread()) {
            details.add("Deferred: run this catalogue check in an owned non-regionized server context.");
            return new AddonDoctorReport(getAddonName(), repair, 0, 0, 0, 1, details);
        }

        long scanned = 0, issues = 0, failures = 0, disabled = 0, nativeDrift = 0;
        for (String id : expectedIds) {
            scanned++;
            try {
                SlimefunItem item = SlimefunItem.getById(id);
                if (item == null || item.getAddon() != addon) {
                    issues++;
                    details.add(id + ": missing or foreign registration.");
                    continue;
                }
                if (item.isDisabled()) {
                    disabled++;
                    continue;
                }
                ItemStack template = item.getItem();
                byte[] before = template.serializeAsBytes();
                ItemStack cheat = detachedUnit(template.clone());
                ItemStack give = detachedUnit(new CustomItemStack(template, 1));
                ItemStack recipe = item.getRecipeOutput();
                ItemStack recipeUnit = detachedUnit(recipe);
                ItemStack canonical = detachedUnit(template);
                boolean validAmount = recipe.getAmount() >= 1 && recipe.getAmount() <= recipe.getMaxStackSize();
                boolean identity = validAmount && canonical.getAmount() == 1
                        && sameIdentity(item, canonical, cheat)
                        && sameIdentity(item, canonical, give)
                        && sameIdentity(item, canonical, recipeUnit);
                boolean stacks = identity && canMerge(cheat, give) && canMerge(give, recipeUnit);
                boolean unchanged = Arrays.equals(before, template.serializeAsBytes());
                if (!identity || !stacks || !unchanged) {
                    issues++;
                    details.add(id + ": canonical identity=" + identity
                            + ", stack merge=" + stacks + ", template unchanged=" + unchanged);
                } else if (!Arrays.equals(cheat.serializeAsBytes(), give.serializeAsBytes())
                        || !Arrays.equals(cheat.serializeAsBytes(), recipeUnit.serializeAsBytes())) {
                    // Byte order alone is not a reason to rewrite items that actually stack.
                    nativeDrift++;
                }
            } catch (RuntimeException | LinkageError failure) {
                issues++;
                failures++;
                details.add(id + ": diagnostic failed (" + failure.getClass().getSimpleName() + ").");
            }
        }
        CatalogueRecipeAudit.Result recipes = CatalogueRecipeAudit.inspect(addon, expectedIds, details);
        issues += recipes.issues();
        failures += recipes.failures();
        details.add("Intentionally disabled items skipped: " + disabled);
        details.add("Stack-compatible native serialization differences (informational): " + nativeDrift);
        details.add("Read-only checks complete. No live inventory or block was opened or edited.");
        return new AddonDoctorReport(getAddonName(), repair, scanned, issues, 0, failures, details);
    }

    private static ItemStack detachedUnit(ItemStack source) {
        // Deserialize a separate native object so SlimefunItemStack's Java subclass identity
        // cannot hide missing or incorrect persistent item data.
        ItemStack result = ItemStack.deserializeBytes(source.serializeAsBytes());
        result.setAmount(1);
        return result;
    }

    private static boolean sameIdentity(SlimefunItem expected, ItemStack canonical, ItemStack other) {
        return SlimefunItem.getByItem(canonical) == expected
                && SlimefunItem.getByItem(other) == expected
                && canonical.isSimilar(other) && other.isSimilar(canonical)
                && other.getAmount() == 1;
    }

    private static boolean canMerge(ItemStack first, ItemStack second) {
        if (Math.min(first.getMaxStackSize(), second.getMaxStackSize()) < 2) {
            return first.isSimilar(second) && second.isSimilar(first);
        }
        var inventory = Bukkit.createInventory(null, 9);
        if (!inventory.addItem(first.clone(), second.clone()).isEmpty()) {
            return false;
        }
        int occupied = 0;
        int amount = 0;
        for (ItemStack stack : inventory.getContents()) {
            if (stack != null && !stack.getType().isAir()) {
                occupied++;
                amount += stack.getAmount();
            }
        }
        return occupied == 1 && amount == 2;
    }
}
