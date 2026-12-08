package com.wickidcow.ultimategenerators.probe;

import com.xzavier0722.mc.plugin.slimefun4.storage.controller.ASlimefunDataContainer;
import com.xzavier0722.mc.plugin.slimefun4.storage.controller.SlimefunBlockData;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetComponent;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.items.electric.generators.SolarGenerator;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

final class SolarStorageProbe {
    private static final String SOLAR = "SFUG_QUANTUM_SOLAR_GENERATOR";
    private static final String[] TIERS = {"BASIC", "ADVANCED", "ALPHA", "BETA", "GAMMA", "LAMBDA", "KAPPA", "PHI"};
    private static final long[] CAPACITIES = {1_048_576L, 4_194_304L, 16_777_216L, 67_108_864L,
            268_435_456L, 1_073_741_824L, 2_147_483_648L, 4_294_967_296L};

    private SolarStorageProbe() {}

    private static Location tierAt(Location origin, int index) {
        return origin.clone().add(2 + (index % 4) * 3, 220, 9 + (index / 4) * 3);
    }

    private static Location exposed(Location origin) {
        return origin.clone().add(2, 255, 2);
    }

    private static Location shaded(Location origin) {
        return origin.clone().add(10, 255, 10);
    }

    private static String tierId(int index) {
        return "SFUG_" + TIERS[index] + "_ELECTRICITY_STORAGE";
    }

    static void seed(Location origin) {
        for (int i = 0; i < TIERS.length; i++) {
            Location location = tierAt(origin, i);
            SlimefunBlockData data = place(location, tierId(i));
            ASlimefunDataContainer nativeData = data;
            EnergyNetComponent component = (EnergyNetComponent) item(tierId(i));
            long capacity = CAPACITIES[i];
            check(component.getCapacityLong() == capacity
                    && component.getCapacity() == Math.min(capacity, Integer.MAX_VALUE),
                    TIERS[i] + ": native capacity or legacy integer boundary mismatch");
            component.setCharge(location, capacity - 1, nativeData);
            component.addCharge(location, 5L, nativeData);
            check(component.getChargeLong(location, nativeData) == capacity
                    && component.getCharge(location, nativeData) == Math.min(capacity, Integer.MAX_VALUE),
                    TIERS[i] + ": upper clamp or legacy read overflow");
            component.removeCharge(location, capacity + 5L, nativeData);
            check(component.getChargeLong(location, nativeData) == 0, TIERS[i] + ": lower clamp failed");
            component.setCharge(location, capacity + 5L, nativeData);
            check(component.getChargeLong(location, nativeData) == capacity, TIERS[i] + ": set clamp failed");
            component.removeCharge(location, 17L + i, nativeData);
        }
        place(exposed(origin), SOLAR);
        Location shade = shaded(origin);
        place(shade, SOLAR);
        // Separate fixed roof; allow native skylight propagation before asserting.
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                shade.clone().add(dx, 1, dz).getBlock().setType(Material.STONE, false);
            }
        }
    }

    static boolean ready(Location origin) {
        for (int i = 0; i < TIERS.length; i++) {
            if (!readyData(tierAt(origin, i))) return false;
        }
        return readyData(exposed(origin)) && readyData(shaded(origin))
                && exposed(origin).getBlock().getLightFromSky() == 15
                && shaded(origin).getBlock().getLightFromSky() < 15;
    }

    static void verify(Location origin, boolean testWeather, Location foreign) {
        check(ready(origin), "Native solar skylight or storage did not finish loading: exposed="
                + exposed(origin).getBlock().getLightFromSky() + ", shaded="
                + shaded(origin).getBlock().getLightFromSky() + ", exposed column highest Y="
                + origin.getWorld().getHighestBlockYAt(exposed(origin)) + ", panel Y="
                + exposed(origin).getBlockY());
        for (int i = 0; i < TIERS.length; i++) {
            Location location = tierAt(origin, i);
            SlimefunBlockData data = StorageCacheUtils.getBlock(location);
            EnergyNetComponent component = (EnergyNetComponent) item(tierId(i));
            long expected = CAPACITIES[i] - 17L - i;
            check(tierId(i).equals(data.getSfId())
                    && component.getChargeLong(location, (ASlimefunDataContainer) data) == expected
                    && component.getCharge(location, (ASlimefunDataContainer) data) == Math.min(expected, Integer.MAX_VALUE),
                    TIERS[i] + ": native persisted charge mismatch");
        }
        SolarGenerator solar = (SolarGenerator) item(SOLAR);
        Location open = exposed(origin), shade = shaded(origin);
        ASlimefunDataContainer openData = StorageCacheUtils.getBlock(open);
        ASlimefunDataContainer shadeData = StorageCacheUtils.getBlock(shade);
        World world = origin.getWorld();
        check(solar.getCapacityLong() == 0 && solar.getDayEnergy() == 512 && solar.getNightEnergy() == 256,
                "Quantum solar specification changed");
        long time = world.getTime();
        boolean daytime = !world.hasStorm() && !world.isThundering() && (time < 12300 || time > 23850);
        check(solar.getGeneratedOutputLong(open, openData) == (daytime ? 512 : 256),
                "Quantum solar native exposed output mismatch");
        check(solar.getGeneratedOutputLong(shade, shadeData) == 0, "Quantum solar generated under roof");
        check(solar.getGeneratedOutputLong(open, shadeData) == 0,
                "Quantum solar accepted unrelated block data");
        if (foreign != null) {
            check(!Slimefun.getSchedulerService().isOwnedByCurrentRegion(foreign)
                    && solar.getGeneratedOutputLong(foreign, openData) == 0,
                    "Quantum solar accessed foreign region");
        }
        if (testWeather) {
            long previousTime = world.getFullTime();
            boolean previousStorm = world.hasStorm(), previousThunder = world.isThundering();
            try {
                world.setStorm(false);
                world.setThundering(false);
                world.setTime(6000);
                check(solar.getGeneratedOutputLong(open, openData) == 512, "Clear day output mismatch");
                world.setTime(18000);
                check(solar.getGeneratedOutputLong(open, openData) == 256, "Night output mismatch");
                world.setTime(6000);
                world.setStorm(true);
                world.setThundering(true);
                check(solar.getGeneratedOutputLong(open, openData) == 256, "Thunder output mismatch");
                check(solar.getGeneratedOutputLong(shade, shadeData) == 0, "Shaded storm output mismatch");
            } finally {
                world.setFullTime(previousTime);
                world.setStorm(previousStorm);
                world.setThundering(previousThunder);
            }
        }
        // Physical replacement with unchanged database entry must never generate.
        Material material = open.getBlock().getType();
        open.getBlock().setType(Material.STONE, false);
        try {
            check(solar.getGeneratedOutputLong(open, openData) == 0, "Quantum solar accepted stale block material");
        } finally {
            open.getBlock().setType(material, false);
        }
    }

    private static boolean readyData(Location location) {
        SlimefunBlockData data = StorageCacheUtils.getBlock(location);
        if (data == null || data.isPendingRemove()) return false;
        if (!data.isDataLoaded()) {
            StorageCacheUtils.requestLoad(data);
            return false;
        }
        return true;
    }

    private static SlimefunItem item(String id) {
        SlimefunItem item = SlimefunItem.getById(id);
        check(item != null && !item.isDisabled(), "Missing " + id);
        return item;
    }

    private static SlimefunBlockData place(Location location, String id) {
        check(Slimefun.getSchedulerService().isOwnedByCurrentRegion(location)
                && location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4),
                "Solar/storage fixture not owned or loaded");
        check(StorageCacheUtils.getBlock(location) == null, "Solar/storage fixture occupied");
        location.getBlock().setType(item(id).getItem().getType(), false);
        SlimefunBlockData data = Slimefun.getDatabaseManager().getBlockDataController().createBlock(location, id);
        check(data.isDataLoaded(), "Solar/storage fixture data not loaded");
        return data;
    }

    private static void check(boolean value, String message) {
        if (!value) throw new IllegalStateException(message);
    }
}
