package moriz.orangesunshine.client.render.backend;

/**
 * GPU work counters of one frame. The backend counts into one reused instance, and {@link #beginFrame()} copies the
 * counts into the reused {@link #lastFrame()} instance and starts the new frame at 0. Does not allocate.
 */
public final class RenderStats {
    /** Full-resolution render passes. */
    public int passes;
    /** Quarter-resolution render passes. */
    public int lowResPasses;
    /** {@code CommandEncoder.writeToBuffer} calls. */
    public int uploads;
    public int uploadBytes;
    /** {@code CommandEncoder.copyTextureToTexture} calls. */
    public int copies;
    /** True while the backend holds its render targets. It is a state, so {@link #beginFrame()} keeps it. */
    public boolean targetsAlive;

    private final RenderStats last;

    public RenderStats() {
        this.last = new RenderStats(null);
    }

    private RenderStats(RenderStats unused) {
        this.last = null;
    }

    /** Keeps the counts of the frame that just ended in {@link #lastFrame()} and resets them. */
    public void beginFrame() {
        RenderStats l = last;
        l.passes = passes;
        l.lowResPasses = lowResPasses;
        l.uploads = uploads;
        l.uploadBytes = uploadBytes;
        l.copies = copies;
        l.targetsAlive = targetsAlive;
        passes = 0;
        lowResPasses = 0;
        uploads = 0;
        uploadBytes = 0;
        copies = 0;
    }

    /** The counts of the last finished frame. The same instance every call. */
    public RenderStats lastFrame() {
        return last;
    }

    @Override
    public String toString() {
        return "passes " + passes + ", lowResPasses " + lowResPasses + ", uploads " + uploads + " (" + uploadBytes
                + " bytes), copies " + copies + ", targetsAlive " + targetsAlive;
    }
}
