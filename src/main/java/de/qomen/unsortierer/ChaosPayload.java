package de.qomen.unsortierer;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ChaosPayload(int containerId, int stateId, int target) implements CustomPacketPayload {
    public static final int STORAGE = 0;
    public static final int INVENTORY = 1;
    public static final Type<ChaosPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath("unsortierer", "chaos"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChaosPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChaosPayload::containerId,
            ByteBufCodecs.VAR_INT, ChaosPayload::stateId,
            ByteBufCodecs.VAR_INT, ChaosPayload::target,
            ChaosPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
