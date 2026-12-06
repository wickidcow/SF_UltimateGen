package com.wickidcow.ultimategenerators;

import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.items.groups.NestedItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.groups.SubItemGroup;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.core.multiblocks.MultiBlockMachine;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.utils.SlimefunUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AContainer;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

/** Read-only audit of live guide ownership, crafting registration and addon recipe dependencies. */
final class CatalogueRecipeAudit {
    private static final String ROOT = "ultimate_generators";
    private static final Set<String> CHILDREN = Set.of(
            "components", "machines", "generators", "electricity_storage", "modular_generators");
    private static final String BIOFUEL = "SFUG_BIOFUEL_PELLET";
    private static final String BIOMASS = "SFUG_BIOMASS_BRIQUETTE";
    private static final Map<String, String> MACHINE_OUTPUTS = Map.of(
            BIOMASS, "SFUG_BIOMASS_EXTRACTOR",
            "SFUG_DIESEL_FUEL_CELL", "SFUG_DIESEL_REFINERY",
            "SFUG_HEAVY_WATER_CANISTER", "SFUG_HEAVY_WATER_REFINING_MACHINE");

    private CatalogueRecipeAudit() {}

    record Result(int issues, int failures) {}

    static Result inspect(UltimateGenerators addon, List<String> ids, List<String> details) {
        Set<String> expected = Set.copyOf(ids);
        Set<String> problems = new LinkedHashSet<>();
        Map<String, Set<String>> graph = new HashMap<>();
        int failures = 0;
        try {
            List<ItemGroup> groups = List.copyOf(Slimefun.getRegistry().getAllItemGroups());
            List<ItemGroup> roots = groups.stream().filter(group -> key(addon, ROOT).equals(group.getKey())).toList();
            NestedItemGroup root = roots.size() == 1 && roots.getFirst() instanceof NestedItemGroup nested
                    && nested.getAddon() == addon ? nested : null;
            if (root == null) {
                issue(problems, details, "guide-root", "Missing, duplicate or foreign native guide root.");
            }
            Map<String, ItemGroup> children = new HashMap<>();
            for (String name : CHILDREN) {
                List<ItemGroup> matches = groups.stream().filter(group -> key(addon, name).equals(group.getKey())).toList();
                if (matches.size() != 1 || !(matches.getFirst() instanceof SubItemGroup child)
                        || child.getAddon() != addon || child.getParent() != root) {
                    issue(problems, details, "guide-" + name, "Missing or incorrect native child guide category.");
                    continue;
                }
                children.put(name, child);
                for (SlimefunItem member : List.copyOf(child.getItems())) {
                    if (member.getAddon() != addon || !expected.contains(member.getId())
                            || member.getItemGroup() != child || member.isHidden()) {
                        issue(problems, details, member.getId(), "Foreign, misgrouped or hidden item in visible category.");
                    }
                }
            }
            var crafting = RecipeType.ENHANCED_CRAFTING_TABLE.getMachine();
            List<ItemStack[]> nativeRecipes = crafting instanceof MultiBlockMachine machine
                    ? List.copyOf(machine.getRecipes()) : List.of();
            if (nativeRecipes.isEmpty() || nativeRecipes.size() % 2 != 0) {
                issue(problems, details, "enhanced-crafting-table", "Native crafting recipe registry is unavailable or malformed.");
            }
            for (String id : ids) {
                SlimefunItem item = SlimefunItem.getById(id);
                if (item == null || item.getAddon() != addon || item.isDisabled()) continue;
                try {
                    ItemGroup group = item.getItemGroup();
                    int membership = 0;
                    for (ItemGroup child : children.values()) {
                        for (SlimefunItem member : child.getItems()) {
                            if (member == item) membership++;
                        }
                    }
                    boolean creative = id.equals(EndlessGenerator.ITEM_ID);
                    if (!children.containsValue(group) || membership != (creative ? 0 : 1)
                            || item.isHidden() != creative) {
                        issue(problems, details, id, "Incorrect native guide membership or visibility.");
                    }
                    ItemStack[] recipe = item.getRecipe();
                    if (recipe.length != 9) {
                        issue(problems, details, id, "Expected a nine-slot native guide recipe.");
                        continue;
                    }
                    if (creative) {
                        if (!item.getRecipeType().equals(RecipeType.NULL) || hasIngredients(recipe)) {
                            issue(problems, details, id, "Creative generator must have no survival recipe.");
                        }
                        // The null recipe must not have leaked into the native crafting registry.
                        for (int n = 1; n < nativeRecipes.size(); n += 2) {
                            ItemStack[] outputs = nativeRecipes.get(n);
                            if (outputs.length == 1 && SlimefunItem.getByItem(outputs[0]) == item) {
                                issue(problems, details, id, "Creative item appears as a native crafting result.");
                                break;
                            }
                        }
                        continue;
                    }
                    if (!hasIngredients(recipe)) {
                        issue(problems, details, id, "Survival recipe has no ingredients.");
                    }
                    Set<String> dependencies = new HashSet<>();
                    for (ItemStack ingredient : recipe) {
                        if (empty(ingredient)) continue;
                        if (ingredient.getAmount() < 1 || ingredient.getAmount() > ingredient.getMaxStackSize()) {
                            issue(problems, details, id, "Invalid recipe ingredient quantity.");
                        }
                        String custom = ingredient instanceof SlimefunItemStack stack ? stack.getItemId()
                                : Slimefun.getItemDataService().getItemData(ingredient).orElse(null);
                        if (custom == null) continue;
                        SlimefunItem resolved = SlimefunItem.getById(custom);
                        if (resolved == null || resolved.isDisabled()) {
                            issue(problems, details, id, "Missing or disabled recipe ingredient: " + custom);
                        } else if (expected.contains(custom)) {
                            dependencies.add(custom);
                        }
                    }
                    if (MACHINE_OUTPUTS.containsKey(id)) {
                        String machineId = MACHINE_OUTPUTS.get(id);
                        SlimefunItem producer = SlimefunItem.getById(machineId);
                        dependencies.add(machineId);
                        if (producer == null || producer.isDisabled() || item.getRecipeType().getMachine() != producer
                                || !(producer instanceof AContainer container)
                                || !matchesMachineRecipe(container, recipe, item.getRecipeOutput())) {
                            issue(problems, details, id, "Guide recipe does not match its live refining machine.");
                        }
                    } else if (!item.getRecipeType().equals(RecipeType.ENHANCED_CRAFTING_TABLE)
                            || !matchesCraftingRecipe(nativeRecipes, recipe, item.getRecipeOutput())) {
                        issue(problems, details, id, "Missing, ambiguous or mismatched native Enhanced Crafting Table recipe.");
                    }
                    if (dependencies.contains(EndlessGenerator.ITEM_ID)) {
                        issue(problems, details, id, "Survival recipe depends on the creative generator.");
                    }
                    graph.put(id, dependencies);
                } catch (RuntimeException | LinkageError error) {
                    failures++;
                    issue(problems, details, id, "Recipe/guide audit failed: " + error.getClass().getSimpleName());
                }
            }

            // The pellet has an ordinary manual recipe and a separate machine route.
            // Do not confuse the two paths or require a second crafting registration.
            SlimefunItem pellet = SlimefunItem.getById(BIOFUEL);
            SlimefunItem biomass = SlimefunItem.getById(BIOMASS);
            SlimefunItem bioRefinery = SlimefunItem.getById("SFUG_BIOFUEL_REFINERY");
            if (pellet != null && !pellet.isDisabled() && bioRefinery != null && !bioRefinery.isDisabled()) {
                if (biomass == null || biomass.isDisabled() || !(bioRefinery instanceof AContainer container)
                        || !matchesMachineRecipe(container, new ItemStack[] {biomass.getItem()}, pellet.getRecipeOutput())) {
                    issue(problems, details, BIOFUEL, "Biofuel refinery's additional route is missing or mismatched.");
                }
            }
            // This graph deliberately covers the addon's declared recipes, not
            // dependencies of every third-party plugin or a historical migration.
            Set<String> complete = new HashSet<>();
            for (String id : graph.keySet()) {
                visit(id, graph, new HashSet<>(), complete, problems, details);
            }
        } catch (RuntimeException | LinkageError error) {
            failures++;
            issue(problems, details, "catalogue-recipes", "Native registry audit failed: " + error.getClass().getSimpleName());
        }
        details.add("Native guide/recipe audit: " + graph.size()
                + " enabled survival recipes checked; " + problems.size()
                + " issue entries. No registry or item mutation.");
        return new Result(problems.size(), failures);
    }

    private static void visit(String id, Map<String, Set<String>> graph, Set<String> path,
                              Set<String> complete, Set<String> problems, List<String> details) {
        if (complete.contains(id) || !graph.containsKey(id)) return;
        if (!path.add(id)) {
            issue(problems, details, id, "Cyclic addon recipe dependency.");
            return;
        }
        for (String dependency : graph.get(id)) {
            visit(dependency, graph, path, complete, problems, details);
        }
        path.remove(id);
        complete.add(id);
    }

    private static boolean matchesMachineRecipe(AContainer container, ItemStack[] guide, ItemStack output) {
        List<ItemStack> inputs = new ArrayList<>();
        for (ItemStack ingredient : guide) if (!empty(ingredient)) inputs.add(ingredient);
        if (inputs.size() != 1) return false;
        int matches = 0;
        for (var recipe : container.getMachineRecipes()) {
            ItemStack[] in = recipe.getInput(), out = recipe.getOutput();
            if (in.length == 1 && out.length == 1 && sameStack(in[0], inputs.getFirst())
                    && sameStack(out[0], output) && recipe.getTicks() > 0) {
                matches++;
            }
        }
        return matches == 1;
    }

    private static boolean matchesCraftingRecipe(List<ItemStack[]> nativeRecipes, ItemStack[] expected,
                                                 ItemStack output) {
        int matchingGrids = 0, exact = 0;
        for (int i = 0; i + 1 < nativeRecipes.size(); i += 2) {
            ItemStack[] in = nativeRecipes.get(i);
            if (in.length != expected.length) continue;
            boolean sameLayout = true, sameAmounts = true;
            for (int j = 0; j < expected.length; j++) {
                if (empty(in[j]) && empty(expected[j])) continue;
                if (empty(in[j]) || empty(expected[j])
                        || !SlimefunUtils.isItemSimilar(in[j], expected[j], true, false, false, false)
                        || !SlimefunUtils.isItemSimilar(expected[j], in[j], true, false, false, false)) {
                    sameLayout = false;
                    break;
                }
                sameAmounts &= in[j].getAmount() == expected[j].getAmount();
            }
            if (sameLayout) {
                matchingGrids++;
                ItemStack[] out = nativeRecipes.get(i + 1);
                if (sameAmounts && out.length == 1 && sameStack(out[0], output)) exact++;
            }
        }
        return matchingGrids == 1 && exact == 1;
    }

    private static boolean sameStack(ItemStack first, ItemStack second) {
        return !empty(first) && !empty(second) && first.getAmount() == second.getAmount()
                && first.isSimilar(second) && second.isSimilar(first)
                && SlimefunItem.getByItem(first) == SlimefunItem.getByItem(second);
    }

    private static boolean hasIngredients(ItemStack[] recipe) {
        for (ItemStack ingredient : recipe) if (!empty(ingredient)) return true;
        return false;
    }

    private static boolean empty(ItemStack stack) {
        return stack == null || stack.getType().isAir();
    }

    private static NamespacedKey key(UltimateGenerators addon, String name) {
        return new NamespacedKey(addon, name);
    }

    private static void issue(Set<String> problems, List<String> details, String id, String message) {
        if (problems.add(id)) details.add(id + ": " + message);
    }
}
