package io.sniperjohnny.github.mirahud.client.util;

import io.sniperjohnny.github.mirahud.MiraHUD;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Cross-version textured draws.
 *
 * <p>26.3 moved the GUI render pipelines out of {@code com.mojang.blaze3d} into
 * {@code com.mojang.renderpearl.api}. The pipeline class is part of the descriptor of
 * {@code RenderPipelines.GUI_TEXTURED} and of every {@code GuiGraphicsExtractor.blit}
 * overload, and descriptors are resolved exactly at runtime, so a call compiled against
 * one version fails with a {@link NoSuchFieldError}/{@link NoSuchMethodError} on the
 * other.
 *
 * <p>The pipeline field and the two blit overloads this mod uses are therefore looked up
 * reflectively and bound once, at class load, to the pipeline type the running game
 * actually exposes. That keeps the single jar working on 26.1, 26.2 and 26.3.
 */
public final class GuiTextures {

    /** {@code blit(graphics, texture, x, y, u, v, width, height, texWidth, texHeight)} */
    private static MethodHandle blitUntinted;
    /** The same plus a trailing ARGB tint. */
    private static MethodHandle blitTinted;

    static {
        try {
            Field pipelineField = RenderPipelines.class.getField("GUI_TEXTURED");
            Object pipeline = pipelineField.get(null);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();

            blitUntinted = bindBlit(lookup, pipeline, pipelineField.getType(), false);
            blitTinted = bindBlit(lookup, pipeline, pipelineField.getType(), true);
        } catch (ReflectiveOperationException e) {
            MiraHUD.LOGGER.error("MiraHUD could not find the GUI_TEXTURED pipeline; overlays will not be drawn", e);
        }
    }

    private GuiTextures() {
    }

    private static MethodHandle bindBlit(MethodHandles.Lookup lookup, Object pipeline, Class<?> pipelineType, boolean tinted)
            throws ReflectiveOperationException {
        Class<?>[] parameters = tinted
                ? new Class<?>[]{pipelineType, Identifier.class, int.class, int.class, float.class, float.class, int.class, int.class, int.class, int.class, int.class}
                : new Class<?>[]{pipelineType, Identifier.class, int.class, int.class, float.class, float.class, int.class, int.class, int.class, int.class};
        Method blit = GuiGraphicsExtractor.class.getMethod("blit", parameters);
        // unreflect() puts the receiver first, so the pipeline is inserted after it.
        return MethodHandles.insertArguments(lookup.unreflect(blit), 1, pipeline);
    }

    /** Draws the whole texture, scaled to {@code width} x {@code height}, at ({@code x}, {@code y}). */
    public static void blit(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height) {
        if (blitUntinted == null) return;
        try {
            blitUntinted.invoke(graphics, texture, x, y, 0f, 0f, width, height, width, height);
        } catch (Throwable t) {
            MiraHUD.LOGGER.error("Failed to draw texture {}", texture, t);
        }
    }

    /**
     * Same as {@link #blit(GuiGraphicsExtractor, Identifier, int, int, int, int)} but tinted;
     * the alpha channel of {@code color} is what the overlay opacity setting rides on.
     */
    public static void blit(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height, int color) {
        if (blitTinted == null) return;
        try {
            blitTinted.invoke(graphics, texture, x, y, 0f, 0f, width, height, width, height, color);
        } catch (Throwable t) {
            MiraHUD.LOGGER.error("Failed to draw texture {}", texture, t);
        }
    }
}
