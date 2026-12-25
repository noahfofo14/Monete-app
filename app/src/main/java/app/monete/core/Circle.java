package app.monete.core;

public final class Circle {
    public final float x, y, r, score;
    public Circle(float x, float y, float r, float score) { this.x = x; this.y = y; this.r = r; this.score = score; }
    public Circle scale(float k) { return new Circle((x + .5f) * k - .5f, (y + .5f) * k - .5f, r * k, score); }
}
