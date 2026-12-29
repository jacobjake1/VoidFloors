package com.jacobjake7;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class horizontalportals implements ModInitializer {
    private static final Map<UUID, Map<BlockPos, Shulker>> playerShulkers = new HashMap<>();
    private static final Set<UUID> protectedShulkers = new HashSet<>();
    private static final int SHULKER_RADIUS = 4;
    private static final int PARTICLE_RADIUS = 20;
    private static double shulkerYOffset = 0.0;
    private static boolean isRoofMode = false;

    @Override
    public void onInitialize() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof Shulker shulker) {
                if (protectedShulkers.contains(shulker.getUUID())) {
                    shulker.setPermanentlyInvulnerable(true);
                    shulker.setInvisible(true);
                    shulker.setNoAi(true);
                    shulker.setNoGravity(true);
                    shulker.setSilent(true);
                    shulker.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, Integer.MAX_VALUE, 0, false, false));
                }
                return;
            }
            if (entity instanceof Monster && world instanceof ServerLevel serverWorld && serverWorld.dimension() != Level.END) {
                PortalState state = PortalState.getServerState(serverWorld);
                BlockPos mobPos = entity.blockPosition();
                for (PortalInstance portal : state.portals) {
                    for (BlockPos portalBlock : portal.area) {
                        if (Math.abs(mobPos.getX() - portalBlock.getX()) > 15 || Math.abs(mobPos.getZ() - portalBlock.getZ()) > 15 || Math.abs(mobPos.getY() - portalBlock.getY()) > 10) continue;
                        entity.discard();
                        return;
                    }
                }
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID playerUuid = handler.getPlayer().getUUID();
            Map<BlockPos, Shulker> shulkers = playerShulkers.remove(playerUuid);
            if (shulkers != null) {
                shulkers.values().forEach(shulker -> {
                    shulker.discard();
                    protectedShulkers.remove(shulker.getUUID());
                });
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
            Commands.literal("portal")
                .then(Commands.literal("shulkerheight")
                    .then(Commands.argument("offset", DoubleArgumentType.doubleArg(-2.0, 2.0))
                        .executes(context -> {
                            shulkerYOffset = DoubleArgumentType.getDouble(context, "offset");
                            context.getSource().sendSuccess(() -> Component.literal("§aShulker Y offset set to: " + shulkerYOffset), false);
                            return 1;
                        })))
                .then(Commands.literal("roof")
                    .then(Commands.literal("on").executes(context -> {
                        isRoofMode = true;
                        context.getSource().sendSuccess(() -> Component.literal("§aRoof mode: ON (no concrete floor)"), false);
                        return 1;
                    }))
                    .then(Commands.literal("off").executes(context -> {
                        isRoofMode = false;
                        context.getSource().sendSuccess(() -> Component.literal("§aRoof mode: OFF (concrete floor enabled)"), false);
                        return 1;
                    })))
                .then(Commands.literal("removemobs").executes(context -> {
                    int removed = this.removeAllPortalMobs(context.getSource().getServer());
                    context.getSource().sendSuccess(() -> Component.literal("§aRemoved " + removed + " hostile mobs near portals"), false);
                    return 1;
                }))
                .then(Commands.literal("info").executes(context -> {
                    context.getSource().sendSuccess(() -> Component.literal("§b=== Portal Settings ==="), false);
                    context.getSource().sendSuccess(() -> Component.literal("§eShulker Y Offset: " + shulkerYOffset), false);
                    context.getSource().sendSuccess(() -> Component.literal("§eRoof Mode: " + (isRoofMode ? "ON (no floor)" : "OFF (floor enabled)")), false);
                    context.getSource().sendSuccess(() -> Component.literal("§eProtected Shulkers: " + protectedShulkers.size()), false);
                    context.getSource().sendSuccess(() -> Component.literal("§eActive Players: " + playerShulkers.size()), false);
                    return 1;
                }))
                .then(Commands.literal("cleanup").executes(context -> {
                    int removed = this.cleanupAllPortalShulkers(context.getSource().getServer());
                    context.getSource().sendSuccess(() -> Component.literal("§aRemoved " + removed + " portal shulkers"), false);
                    return 1;
                }))
        ));

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (world.isClientSide() || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(world instanceof ServerLevel serverWorld)) return InteractionResult.PASS;
            if (!player.getItemInHand(hand).is(Items.FLINT_AND_STEEL)) return InteractionResult.PASS;
            BlockPos startPos = hitResult.getBlockPos().relative(hitResult.getDirection());
            Set<BlockPos> area = this.findPortalArea(serverWorld, startPos);
            if (!area.isEmpty()) {
                for (BlockPos pos : area) world.setBlock(pos, Blocks.END_PORTAL.defaultBlockState(), 3);
                if (!isRoofMode) {
                    for (BlockPos pos : area) world.setBlock(pos.below(), Blocks.CONCRETE.black().defaultBlockState(), 3);
                }
                PortalState state = PortalState.getServerState(serverWorld);
                state.portals.add(new PortalInstance(area, startPos.getY()));
                state.setDirty();
                player.sendSystemMessage(Component.literal("§bVoid Floor Anchored."));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world.isClientSide() || !(world instanceof ServerLevel serverWorld)) return;
            if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN)) {
                PortalState portalState = PortalState.getServerState(serverWorld);
                portalState.portals.removeIf(portal -> {
                    for (BlockPos portalPos : portal.area) {
                        if (portalPos.distManhattan(pos) > 1) continue;
                        for (BlockPos areaPos : portal.area) {
                            if (world.getBlockState(areaPos).is(Blocks.END_PORTAL)) world.setBlock(areaPos, Blocks.AIR.defaultBlockState(), 3);
                            if (world.getBlockState(areaPos.below()).is(Blocks.CONCRETE.black())) world.setBlock(areaPos.below(), Blocks.AIR.defaultBlockState(), 3);
                        }
                        player.sendSystemMessage(Component.literal("§cVoid Floor Destroyed."));
                        return true;
                    }
                    return false;
                });
                portalState.setDirty();
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ServerLevel endWorld = server.getLevel(Level.END);
            if (endWorld != null) {
                ArrayList<Shulker> toRemove = new ArrayList<>();
                for (Entity entity : endWorld.getAllEntities()) {
                    if (entity instanceof Shulker shulker && protectedShulkers.contains(shulker.getUUID())) {
                        toRemove.add(shulker);
                        protectedShulkers.remove(shulker.getUUID());
                    }
                }
                for (Shulker shulker : toRemove) shulker.discard();
            }
            for (ServerLevel world : server.getAllLevels()) {
                PortalState portalState = PortalState.getServerState(world);
                for (ServerPlayer player : world.players()) {
                    this.updatePlayerPortalVisual(player, world, portalState);
                    this.spawnPortalParticles(player, world, portalState);
                    this.playPortalStepSound(player, world, portalState);
                }
                this.preventShulkerTeleportation(world);
            }
        });
    }

    private int removeAllPortalMobs(MinecraftServer server) {
        int removed = 0;
        for (ServerLevel world : server.getAllLevels()) {
            if (world.dimension() == Level.END) continue;
            PortalState state = PortalState.getServerState(world);
            ArrayList<Entity> toRemove = new ArrayList<>();
            block1: for (Entity entity : world.getAllEntities()) {
                if (!(entity instanceof Monster)) continue;
                BlockPos mobPos = entity.blockPosition();
                for (PortalInstance portal : state.portals) {
                    for (BlockPos portalBlock : portal.area) {
                        if (Math.abs(mobPos.getX() - portalBlock.getX()) > 15 || Math.abs(mobPos.getZ() - portalBlock.getZ()) > 15 || Math.abs(mobPos.getY() - portalBlock.getY()) > 10) continue;
                        toRemove.add(entity);
                        break;
                    }
                    if (toRemove.contains(entity)) continue block1;
                }
            }
            for (Entity entity : toRemove) { entity.discard(); ++removed; }
        }
        return removed;
    }

    private void playPortalStepSound(ServerPlayer player, ServerLevel world, PortalState state) {
        BlockPos playerPos = player.blockPosition();
        Optional<PortalInstance> currentPortal = state.portals.stream().filter(p -> this.isPlayerNearPortal(playerPos, p)).findFirst();
        if (currentPortal.isPresent()) {
            PortalInstance portal = currentPortal.get();
            double horizontalSpeed = Math.sqrt(player.getDeltaMovement().x * player.getDeltaMovement().x + player.getDeltaMovement().z * player.getDeltaMovement().z);
            if (portal.area.contains(playerPos.below()) && player.onGround() && horizontalSpeed > 0.01) {
                int interval = player.isSprinting() ? 4 : 8;
                if (world.getGameTime() % (long) interval == 0L) {
                    world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GLASS_STEP, SoundSource.BLOCKS, 12.0f, 1.0f);
                    world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 8.0f, 0.7f);
                }
            }
        }
    }

    public static boolean isPortalShulker(UUID shulkerUuid) { return protectedShulkers.contains(shulkerUuid); }

    public static boolean isPortalFloorBlock(ServerLevel world, BlockPos pos) {
        PortalState state = PortalState.getServerState(world);
        for (PortalInstance portal : state.portals) { if (portal.area.contains(pos.above())) return true; }
        return false;
    }

    public static boolean isTrackedPortalBlock(ServerLevel world, BlockPos pos) {
        PortalState state = PortalState.getServerState(world);
        for (PortalInstance portal : state.portals) { if (portal.area.contains(pos)) return true; }
        return false;
    }

    private void spawnPortalParticles(ServerPlayer player, ServerLevel world, PortalState state) {
        BlockPos playerPos = player.blockPosition();
        Optional<PortalInstance> currentPortal = state.portals.stream().filter(p -> this.isPlayerNearPortal(playerPos, p)).findFirst();
        if (currentPortal.isPresent()) {
            PortalInstance portal = currentPortal.get();
            Random random = new Random();
            for (int i = 0; i < PARTICLE_RADIUS; ++i) {
                BlockPos particlePos = new BlockPos(playerPos.getX() + random.nextInt(41) - 20, portal.y, playerPos.getZ() + random.nextInt(41) - 20);
                if (!portal.area.contains(particlePos)) continue;
                world.sendParticles(ParticleTypes.PORTAL, particlePos.getX() + random.nextDouble(), portal.y + random.nextDouble() * 0.8, particlePos.getZ() + random.nextDouble(), 3, (random.nextDouble() - 0.5) * 0.3, random.nextDouble() * 0.15, (random.nextDouble() - 0.5) * 0.3, 0.2);
            }
        }
    }

    private int cleanupAllPortalShulkers(MinecraftServer server) {
        int removed = 0;
        for (ServerLevel world : server.getAllLevels()) {
            ArrayList<Shulker> toRemove = new ArrayList<>();
            for (Entity entity : world.getAllEntities()) {
                if (entity instanceof Shulker shulker && protectedShulkers.contains(shulker.getUUID())) toRemove.add(shulker);
            }
            for (Shulker shulker : toRemove) { shulker.discard(); protectedShulkers.remove(shulker.getUUID()); ++removed; }
        }
        playerShulkers.clear();
        return removed;
    }

    private void preventShulkerTeleportation(ServerLevel world) {
        for (Map.Entry<UUID, Map<BlockPos, Shulker>> playerEntry : playerShulkers.entrySet()) {
            Iterator<Map.Entry<BlockPos, Shulker>> it = playerEntry.getValue().entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<BlockPos, Shulker> entry = it.next();
                Shulker shulker = entry.getValue();
                BlockPos expectedPos = entry.getKey();
                if (shulker.isRemoved()) { it.remove(); protectedShulkers.remove(shulker.getUUID()); continue; }
                if (!(Math.abs(shulker.getX() - (expectedPos.getX() + 0.5)) > 0.1) && !(Math.abs(shulker.getZ() - (expectedPos.getZ() + 0.5)) > 0.1)) continue;
                Optional<PortalInstance> portal = PortalState.getServerState(world).portals.stream().filter(p -> p.area.contains(expectedPos)).findFirst();
                if (portal.isEmpty()) continue;
                shulker.setPos(expectedPos.getX() + 0.5, portal.get().y + shulkerYOffset, expectedPos.getZ() + 0.5);
                shulker.setDeltaMovement(Vec3.ZERO);
            }
        }
    }

    private void updatePlayerPortalVisual(ServerPlayer player, ServerLevel world, PortalState state) {
        BlockPos playerPos = player.blockPosition();
        Optional<PortalInstance> currentPortal = state.portals.stream().filter(p -> this.isPlayerNearPortal(playerPos, p)).findFirst();
        if (currentPortal.isPresent()) {
            PortalInstance portal = currentPortal.get();
            Set<BlockPos> neededBlocks = this.getBlocksInRadius(playerPos, portal, SHULKER_RADIUS);
            Map<BlockPos, Shulker> shulkers = playerShulkers.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
            shulkers.entrySet().removeIf(entry -> {
                if (!neededBlocks.contains(entry.getKey())) {
                    entry.getValue().discard();
                    protectedShulkers.remove(entry.getValue().getUUID());
                    return true;
                }
                return false;
            });
            for (BlockPos blockPos : neededBlocks) {
                Shulker shulker = shulkers.get(blockPos);
                if (shulker == null || shulker.isRemoved()) {
                    shulker = EntityTypes.SHULKER.create(world, EntitySpawnReason.COMMAND);
                    if (shulker == null) continue;
                    shulker.setInvisible(true); shulker.setNoGravity(true); shulker.setPermanentlyInvulnerable(true); shulker.setSilent(true); shulker.setNoAi(true);
                    shulker.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, Integer.MAX_VALUE, 0, false, false));
                    shulker.setPos(blockPos.getX() + 0.5, portal.y + shulkerYOffset, blockPos.getZ() + 0.5);
                    shulker.setDeltaMovement(Vec3.ZERO);
                    world.addFreshEntity(shulker);
                    shulkers.put(blockPos, shulker);
                    protectedShulkers.add(shulker.getUUID());
                    continue;
                }
                double targetX = blockPos.getX() + 0.5, targetY = portal.y + shulkerYOffset, targetZ = blockPos.getZ() + 0.5;
                if (shulker.distanceToSqr(targetX, targetY, targetZ) > 0.001) { shulker.setPos(targetX, targetY, targetZ); shulker.setDeltaMovement(Vec3.ZERO); }
                if (!shulker.isInvisible()) shulker.setInvisible(true);
                if (!shulker.isNoAi()) shulker.setNoAi(true);
                if (!shulker.hasEffect(MobEffects.INVISIBILITY)) shulker.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, Integer.MAX_VALUE, 0, false, false));
            }
        } else {
            Map<BlockPos, Shulker> shulkers = playerShulkers.remove(player.getUUID());
            if (shulkers != null) shulkers.values().forEach(s -> { s.discard(); protectedShulkers.remove(s.getUUID()); });
        }
    }

    private boolean isPlayerNearPortal(BlockPos playerPos, PortalInstance portal) {
        for (BlockPos b : portal.area) {
            if (Math.abs(playerPos.getX() - b.getX()) <= 5 && Math.abs(playerPos.getZ() - b.getZ()) <= 5 && Math.abs(playerPos.getY() - b.getY()) <= 3) return true;
        }
        return false;
    }

    private Set<BlockPos> getBlocksInRadius(BlockPos center, PortalInstance portal, int radius) {
        HashSet<BlockPos> positions = new HashSet<>();
        for (int dx = -radius; dx <= radius; ++dx) {
            for (int dz = -radius; dz <= radius; ++dz) {
                BlockPos checkPos = new BlockPos(center.getX() + dx, portal.y, center.getZ() + dz);
                if (portal.area.contains(checkPos)) positions.add(checkPos);
            }
        }
        return positions;
    }

    private Set<BlockPos> findPortalArea(ServerLevel world, BlockPos start) {
        int sides = 0;
        if (world.getBlockState(start.north()).is(Blocks.OBSIDIAN) || world.getBlockState(start.north()).is(Blocks.CRYING_OBSIDIAN)) ++sides;
        if (world.getBlockState(start.south()).is(Blocks.OBSIDIAN) || world.getBlockState(start.south()).is(Blocks.CRYING_OBSIDIAN)) ++sides;
        if (world.getBlockState(start.west()).is(Blocks.OBSIDIAN) || world.getBlockState(start.west()).is(Blocks.CRYING_OBSIDIAN)) ++sides;
        if (world.getBlockState(start.east()).is(Blocks.OBSIDIAN) || world.getBlockState(start.east()).is(Blocks.CRYING_OBSIDIAN)) ++sides;
        if (sides < 2) return Collections.emptySet();
        HashSet<BlockPos> area = new HashSet<>();
        LinkedList<BlockPos> queue = new LinkedList<>();
        queue.add(start);
        while (!queue.isEmpty() && area.size() < 1000000) {
            BlockPos cur = queue.poll();
            if (area.contains(cur) || world.getBlockState(cur).is(Blocks.OBSIDIAN) || world.getBlockState(cur).is(Blocks.CRYING_OBSIDIAN)) continue;
            if (world.isEmptyBlock(cur)) {
                area.add(cur);
                queue.add(cur.north()); queue.add(cur.south()); queue.add(cur.west()); queue.add(cur.east());
                continue;
            }
            return Collections.emptySet();
        }
        return area;
    }

    public static class PortalInstance {
        public final Set<BlockPos> area;
        public final int y;
        public PortalInstance(Set<BlockPos> area, int y) { this.area = area; this.y = y; }
    }
}
