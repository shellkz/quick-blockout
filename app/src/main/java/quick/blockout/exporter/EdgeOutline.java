package quick.blockout.exporter;

/** How {@link SpriteExporter#withEdges} draws the line around the model's silhouette. */
public enum EdgeOutline {

    /** No silhouette line; only creases and steps inside the model get lines. */
    NONE,

    /** The full line width lies inside the silhouette, so the model keeps its size. */
    INSIDE,

    /**
     * The line is centered on the silhouette, half of it outside the model; that outer
     * half has nothing underneath, so it is always drawn at full strength.
     */
    CENTERED
}
