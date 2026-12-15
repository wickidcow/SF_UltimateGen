package com.xzavier0722.mc.plugin.slimefun4.storage.controller;

import com.xzavier0722.mc.plugin.slimefun4.storage.common.FuelCheckpointBatch;
import com.xzavier0722.mc.plugin.slimefun4.storage.common.NetworkSettlementBatch;
import com.xzavier0722.mc.plugin.slimefun4.storage.util.StorageCacheUtils;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.core.attributes.EnergyNetComponent;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.implementation.operations.FuelCheckpointPlanner;
import io.github.thebusybiscuit.slimefun4.implementation.operations.FuelOperation;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AGenerator;
import org.bukkit.Bukkit;
import org.bukkit.Location;

/**
 * Diagnostic builds only. Invokes the package-private controller path in its
 * own class loader. Production sources and the distribution contain no bridge.
 */
public final class ControllerPaymentFixture {
    private static final String PHI = "SFUG_PHI_ELECTRICITY_STORAGE";
    private static final long START = 3_000_000_000L;

    private ControllerPaymentFixture() {}

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static <T> CompletableFuture<T> onOwner(Location pos, Supplier<T> work) {
        var result = new CompletableFuture<T>();
        var task = Slimefun.getSchedulerService().runAt(pos, () -> {
            try {
                check(Bukkit.isPrimaryThread() && Bukkit.getOnlinePlayers().isEmpty(), "non-test owner");
                result.complete(work.get());
            } catch (Throwable failure) {
                result.completeExceptionally(failure);
            }
        });
        if (task.isCancelled()) result.completeExceptionally(new IllegalStateException("owner task rejected"));
        return result;
    }

    public static CompletableFuture<UUID> apply(
            SlimefunBlockData source, SlimefunBlockData receiver, AGenerator generator, FuelOperation recipe,
            NativeFuelRecovery.Expected expected, UUID generation, int ticks, long joules) {
        check(Boolean.getBoolean("sfug.runtime.probe") && Bukkit.isPrimaryThread()
                && Bukkit.getOnlinePlayers().isEmpty(), "disposable test server required");
        var pos = source.getLocation();
        var world = pos.getWorld();
        boolean lava = pos.getBlockX() == 4109;
        check(world != null && world.getName().equals("smoke-world")
                && pos.getBlockZ() == 4108 && pos.getBlockY() == 200 && (lava || pos.getBlockX() == 4098)
                && receiver.getLocation().equals(pos.clone().add(0, 3, 0))
                && PHI.equals(receiver.getSfId()) && expected.charge() == 73
                && source.getSfId().equals(lava ? "SFUG_ENLARGED_LAVA_GENERATOR" : "SFUG_DRAGON_BREATH_GENERATOR")
                && ticks == (lava ? 54 : 27) && joules == (lava ? 540L : 486L), "wrong fixture inputs");
        var db = Slimefun.getDatabaseManager();
        var controller = db.getBlockDataController();
        boolean encoded = db.isBlockDataBase64Enabled();
        var machine = new FuelCheckpointPlanner.Machine(world.getName(), world.getUID(), pos.getBlockX(),
                pos.getBlockY(), pos.getBlockZ(), source.getSfId(), expected.generation(), encoded,
                generator.getEnergyProduction(), Arrays.stream(generator.getInputSlots()).boxed().toList(),
                Arrays.stream(generator.getOutputSlots()).boxed().toList());
        var item = SlimefunItem.getById(PHI);
        var capacitor = (EnergyNetComponent) item;
        var dest = receiver.getLocation();
        long capacity = capacitor.getCapacityLong();
        String raw = Long.toString(START);
        var credit = new FuelCheckpointPlanner.ReceiverCredit(dest.getBlockX(), dest.getBlockY(), dest.getBlockZ(),
                PHI, generation, encoded ? Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8)) : raw,
                capacity, joules);
        var participant = new BlockDataController.FuelReceiver(receiver, credit);
        java.util.function.BooleanSupplier reserved = () -> Bukkit.isPrimaryThread()
                && world.isChunkLoaded(pos.getBlockX() >> 4, pos.getBlockZ() >> 4)
                && SlimefunItem.getById(PHI) == item && !item.isDisabled() && capacitor.getCapacityLong() == capacity
                && StorageCacheUtils.getBlock(pos) == source && StorageCacheUtils.getBlock(dest) == receiver
                && dest.getBlock().getType() == item.getItem().getType() && !receiver.isDataLoaded();
        check(reserved.getAsBoolean(), "storage owner missing before fixture");
        return CompletableFuture.supplyAsync(() -> controller.readNativeFuel(source, expected, encoded),
                        controller::scheduleReadTask)
                .thenCompose(request -> onOwner(pos, () -> request.claimNative(machine, recipe, reserved, generator))
                        .thenCompose(claim -> claim)
                        .thenCompose(status -> onOwner(pos, () -> {
                            check(status == FuelCheckpointBatch.CommitResult.COMMITTED, "claim replayed");
                            return request.settleNative(List.of(participant), (operation, current) -> {
                                check(current.getAsBoolean() && operation.getRemainingTicks() == ticks,
                                        "recovered interval differs from measured provider calls");
                                // Apply only the previously observed but unallocated provider output.
                                operation.addProgress(ticks);
                                return new BlockDataController.MeasuredProduction(ticks, joules);
                            });
                        }))
                        .thenCompose(payment -> payment)
                        .whenComplete((paid, error) -> request.close()))
                .thenCompose(paid -> CompletableFuture.supplyAsync(() -> {
                    check(paid.result() == NetworkSettlementBatch.CommitResult.COMMITTED && paid.joules() == joules
                            && paid.progress() == (lava ? 80 : 40), "incorrect durable payment");
                    try (var replay = controller.readNativeFuel(source, expected, encoded)) {
                        throw new IllegalStateException("old paid revision was accepted");
                    } catch (IllegalStateException stale) {
                        if (!"Fuel ownership, progress revision or charge changed".equals(stale.getMessage())) throw stale;
                    }
                    var next = new NativeFuelRecovery.Expected(
                            expected.generation(), paid.revision(), expected.operation(), 73L);
                    return controller.readNativeFuel(source, next, encoded);
                }, controller::scheduleReadTask).thenCompose(read -> onOwner(pos, () -> {
                    try (read) {
                        read.stage(machine, recipe, (stored, op, slots, current) -> {
                            check(current.getAsBoolean() && op.isFinished() && op.getRemainingTicks() == 0
                                    && op.getResult().equals(recipe.getResult()) && slots[24] == null
                                    && !stored.isRestoreClaimed(), "pending byproduct or progress changed");
                        });
                        check(reserved.getAsBoolean() && !controller.isInventoryMutationBlocked(dest)
                                && controller.isInventoryMutationBlocked(pos), "wrong owner release");
                        StorageCacheUtils.requestLoad(receiver);
                        return paid.revision();
                    }
                })));
    }
}
