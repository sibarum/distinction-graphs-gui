package sibarum.algcad.march;

import dev.supirvast.vastir.tools.Fullscreen;
import dev.supirvast.vulkan.Vk;
import dev.supirvast.vulkan.VulkanDevice;
import dev.vexelray.engine.FrameContext;
import dev.vexelray.engine.RenderTechnique;
import dev.vexelray.engine.TechniqueContext;
import dev.vexelray.engine.vulkan.VulkanTechniqueContext;
import dev.vexelray.gui.core.TechniqueView;
import dev.vexelray.vulkan.present.DrawCommands;
import dev.vexelray.vulkan.present.GraphicsPipeline;
import sibarum.probe.Log;

import java.lang.foreign.MemorySegment;
import java.util.List;

import static java.lang.foreign.ValueLayout.JAVA_FLOAT;

/** Draws one shape's shader over the whole of a view. Its numbers are the view's, set in each frame that changes them. */
public final class GlowTechnique implements RenderTechnique {

    private static final Log LOG = Log.of("algcad.march");

    private final TechniqueView.Params params;
    private final byte[] fragment;
    private GraphicsPipeline pipeline;
    private DrawCommands commands;
    private MemorySegment push;

    public GlowTechnique(TechniqueView.Params params, Shaded shader) {
        this.params = params;
        this.fragment = shader.spirv();
    }

    @Override
    public void realize(TechniqueContext ctx) {
        long began = System.nanoTime();
        VulkanDevice device = ((VulkanTechniqueContext) ctx).device();
        int bytes = Glow.PUSHED * Float.BYTES;
        pipeline = new GraphicsPipeline(device, ctx.renderPass(), ctx.width(), ctx.height(),
                Fullscreen.triangleVertexWithUvSpirv(), Fullscreen.ENTRY_POINT, fragment, Fullscreen.ENTRY_POINT,
                new GraphicsPipeline.Config(0, List.of(), new long[0], false, Vk.SHADER_STAGE_FRAGMENT_BIT, bytes, true));
        commands = new DrawCommands(device);
        push = commands.allocatePushConstants(bytes);
        LOG.info("a shader of {} bytes was made ready in {} ms", fragment.length, (System.nanoTime() - began) / 1_000_000);
    }

    @Override
    public void record(FrameContext frame) {
        push.setAtIndex(JAVA_FLOAT, 0, (float) frame.width() / Math.max(1, frame.height()));
        for (int i = 1; i < Glow.PUSHED; i++) {
            push.setAtIndex(JAVA_FLOAT, i, params.get(i - 1));
        }
        commands.bindPipeline(frame.commandBuffer(), pipeline);
        commands.pushFragment(frame.commandBuffer(), pipeline, push, Glow.PUSHED * Float.BYTES);
        commands.draw(frame.commandBuffer(), 3);
    }

    @Override
    public void close() {
        if (pipeline != null) {
            pipeline.close();
            commands.close();
            pipeline = null;
        }
    }
}
