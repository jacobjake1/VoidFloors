package com.jacobjake7;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public class PortalState extends SavedData {
    public final List<horizontalportals.PortalInstance> portals = new ArrayList<>();

    private static final Codec<horizontalportals.PortalInstance> PORTAL_CODEC = RecordCodecBuilder.create(instance -> instance.group(
        BlockPos.CODEC.listOf().fieldOf("area").forGetter(p -> new ArrayList<>(p.area)),
        Codec.INT.fieldOf("y").forGetter(p -> p.y)
    ).apply(instance, (area, y) -> new horizontalportals.PortalInstance(new HashSet<>(area), y)));

    private static final Codec<PortalState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        PORTAL_CODEC.listOf().optionalFieldOf("portals", new ArrayList<>()).forGetter(state -> state.portals)
    ).apply(instance, list -> {
        PortalState state = new PortalState();
        state.portals.addAll(list);
        return state;
    }));

    private static final SavedDataType<PortalState> TYPE = new SavedDataType<>(Identifier.withDefaultNamespace("horizontal_portals"), PortalState::new, CODEC, null);

    public static PortalState getServerState(ServerLevel world) {
        return world.getDataStorage().computeIfAbsent(TYPE);
    }
}
