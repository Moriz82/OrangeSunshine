package moriz.orangesunshine.client.render.backend;

import moriz.orangesunshine.client.effect.EffectFrame;

/**
 * Turns the per-frame {@link EffectFrame} and its {@link PassPlan} into GPU work (Plan 4 global constraints: one
 * interface, one backend per era). Render thread only. While the frame is sober every call returns at once and
 * does no GPU work.
 */
public interface DrugRenderBackend {
    /**
     * Takes the depth snapshot when the plan uses depth, and with it a copy of the colour when the warp pass runs. Called
     * in {@code GameRenderer.renderLevel} before the hand.
     */
    void captureDepth(EffectFrame frame, PassPlan plan);

    /** Runs the planned screen passes on the main target. Called after the level, before the GUI. */
    void render(EffectFrame frame, PassPlan plan);

    /** Called at the end of every client resource reload, after the pipelines were compiled again. */
    void onResourceReload();

    /** Called once per client tick while the frame is sober. Releases the targets after a sober stretch. */
    void tickSober();

    /** The reused GPU work counters. */
    RenderStats stats();

    /** Frees every GPU resource. */
    void close();
}
