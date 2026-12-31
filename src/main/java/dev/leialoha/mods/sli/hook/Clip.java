package dev.leialoha.mods.sli.hook;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record Clip(Kind kind, BlockPos hook, BlockPos other, float rope) {
    public static final Clip NONE = new Clip(Kind.NONE, BlockPos.ZERO, BlockPos.ZERO, 0.0F);
    public static final StreamCodec<ByteBuf, Clip> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> Kind.values()[index], Kind::ordinal), Clip::kind,
            BlockPos.STREAM_CODEC, Clip::hook,
            BlockPos.STREAM_CODEC, Clip::other,
            ByteBufCodecs.FLOAT, Clip::rope,
            Clip::new);

    public enum Kind {
        NONE,
        HOOK,
        LINE,
        GRAB
    }

    public static Clip hanging(BlockPos hook, float rope) {
        return new Clip(Kind.HOOK, hook.immutable(), BlockPos.ZERO, rope);
    }

    public static Clip grabbing(BlockPos hook) {
        return new Clip(Kind.GRAB, hook.immutable(), BlockPos.ZERO, 0.0F);
    }

    public static Clip riding(BlockPos from, BlockPos to, float rope) {
        return new Clip(Kind.LINE, from.immutable(), to.immutable(), rope);
    }

    public Clip key() {
        return this.withRope(0.0F);
    }

    public boolean sharesHook(BlockPos a, BlockPos b) {
        return this.riding() && (this.hook.equals(a) || this.hook.equals(b) || this.other.equals(a) || this.other.equals(b));
    }

    public boolean clipped() {
        return this.kind != Kind.NONE;
    }

    public boolean hanging() {
        return this.kind == Kind.HOOK;
    }

    public boolean grabbing() {
        return this.kind == Kind.GRAB;
    }

    public boolean onHook() {
        return this.hanging() || this.grabbing();
    }

    public boolean riding() {
        return this.kind == Kind.LINE;
    }

    public boolean touches(BlockPos pos) {
        return this.onHook() && this.hook.equals(pos) || this.riding() && (this.hook.equals(pos) || this.other.equals(pos));
    }

    public boolean sameLine(BlockPos a, BlockPos b) {
        return this.riding() && (this.hook.equals(a) && this.other.equals(b) || this.hook.equals(b) && this.other.equals(a));
    }

    public Clip withRope(float rope) {
        return new Clip(this.kind, this.hook, this.other, rope);
    }
}
