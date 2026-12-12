package com.example.watcher;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class HauntMessage implements IMessage {
    private int entityId;

    public HauntMessage() {}

    public HauntMessage(int entityId) {
        this.entityId = entityId;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        entityId = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
    }

    public static class Handler implements IMessageHandler<HauntMessage, IMessage> {
        @Override
        public IMessage onMessage(HauntMessage message, MessageContext ctx) {
            HauntClient.start(message.entityId);
            return null;
        }
    }
}
