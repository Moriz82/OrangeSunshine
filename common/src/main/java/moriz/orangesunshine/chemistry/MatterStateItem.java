package moriz.orangesunshine.chemistry;

public interface MatterStateItem {
    public MatterState getMatterState();

    /** The item's color as RGB. The {@code orangesunshine:chemical} item tint uses it. */
    public int getColor();
}
