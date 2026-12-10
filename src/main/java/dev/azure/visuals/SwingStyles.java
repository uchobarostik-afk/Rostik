package dev.azure.visuals;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RotationAxis;

public final class SwingStyles {
    public static final String[] NAMES = {"Звичайна", "Широкий замах", "Колючий удар", "Обертання", "Важкий удар", "Рубаючий", "Хвиля", "Ривок"};

    public static void apply(MatrixStack matrices, float swing, ItemStack stack) {
        if (stack.isEmpty() || AzureVisuals.config == null) return;
        Config c = AzureVisuals.config;
        if (c.handSmall) matrices.scale(0.85f, 0.85f, 0.85f);
        int style = Math.floorMod(c.swingStyle, NAMES.length);
        if (style == 0 || swing <= 0f) return;
        float s = (float) Math.sin(swing * Math.PI);
        switch (style) {
            case 1 -> matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-40f * s));
            case 2 -> matrices.translate(0f, 0f, -0.5f * s);
            case 3 -> matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(360f * swing));
            case 5 -> {
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(55f * s));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-25f * s));
            }
            case 6 -> {
                matrices.translate(0.15f * (float) Math.sin(swing * Math.PI * 2), 0f, 0f);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(20f * (float) Math.sin(swing * Math.PI * 2)));
            }
            case 7 -> {
                matrices.translate(0f, 0.1f * s, -0.9f * s);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15f * s));
            }
            default -> {
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-70f * s));
                matrices.translate(0f, -0.15f * s, 0f);
            }
        }
    }
}
