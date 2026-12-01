package com.dragonempire.admin.client;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

final class AdminPayload implements CustomPacketPayload {
    static final Type<AdminPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("desadmin", "ui"));

    static final StreamCodec<RegistryFriendlyByteBuf, AdminPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> buffer.writeBytes(payload.data),
            buffer -> {
                byte[] data = new byte[buffer.readableBytes()];
                buffer.readBytes(data);
                return new AdminPayload(data);
            }
    );

    private final byte[] data;

    AdminPayload(byte[] data) {
        this.data = data.clone();
    }

    byte[] data() {
        return data.clone();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
