package sibarum.algcad.core;

/** A way to show what is drawn: how it looks, and never what it is. The tiles are in this order, and so is their sheet of pictures. */
public enum Style {

    GLOW("Glow", "Every layer adds light. Good for seeing it all at once."),
    SOLID("Solid", "A lit surface that nothing shows through."),
    CONTOURS("Contours", "Level cuts, like a map. Even gaps are even slopes."),
    OUTLINE("Outline", "Only silhouettes and creases, for drawings."),
    SLOPES("Slopes", "Color is the way the surface faces."),
    DEPTH("Depth", "Color is distance from the eye. Green is nearest."),
    STEPS("Steps", "How hard each ray worked. Brighter means more steps.");

    /** What it is called. */
    public final String label;
    /** What it is good for, in a line or two. */
    public final String says;

    Style(String label, String says) {
        this.label = label;
        this.says = says;
    }
}
