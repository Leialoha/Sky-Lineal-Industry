package dev.leialoha.mods.sli.client.hook;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

public final class GrabPose {
    private static final float RAISED = -2.9F;
    private static final float INWARD = 0.12F;
    public static final EnumProxy<HumanoidModel.ArmPose> POSE = new EnumProxy<>(HumanoidModel.ArmPose.class,
            false, false, (IArmPoseTransformer) GrabPose::raise);
    public static final EnumProxy<HumanoidModel.ArmPose> CLIMB = new EnumProxy<>(HumanoidModel.ArmPose.class,
            false, false, (IArmPoseTransformer) GrabPose::climb);
    private static final float CLIMB_REACH = -2.4F;
    private static final float CLIMB_SWING = 0.6F;
    private static final float CLIMB_SPEED = 0.6F;

    private GrabPose() {
    }

    private static void raise(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        part.xRot = RAISED;
        part.yRot = 0.0F;
        part.zRot = arm == HumanoidArm.RIGHT ? INWARD : -INWARD;
    }

    private static void climb(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        float swing = (float) Math.sin(state.ageInTicks * CLIMB_SPEED) * CLIMB_SWING;
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        part.xRot = CLIMB_REACH + (arm == HumanoidArm.RIGHT ? swing : -swing);
        part.yRot = 0.0F;
        part.zRot = arm == HumanoidArm.RIGHT ? INWARD : -INWARD;
    }
}
