package moriz.orangesunshine.effect;

/** The four effect groups. The path prefix of an effect id is the group path. */
public enum EffectCategory {
    VISUAL("visual"),
    AUDITORY("auditory"),
    PHYSICAL("physical"),
    COGNITIVE("cognitive");

    private final String path;

    EffectCategory(String path) {
        this.path = path;
    }

    public String path() {
        return path;
    }
}
