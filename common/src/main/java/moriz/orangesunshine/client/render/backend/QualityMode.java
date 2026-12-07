package moriz.orangesunshine.client.render.backend;

/**
 * Render quality of the screen passes (library section 2). {@code FULL} runs every pass, {@code REDUCED} one pass
 * without depth, quarter-resolution chain or history, {@code OFF} no screen pass.
 */
public enum QualityMode {
    FULL,
    REDUCED,
    OFF
}
