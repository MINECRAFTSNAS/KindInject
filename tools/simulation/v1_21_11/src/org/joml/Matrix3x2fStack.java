package org.joml;
public class Matrix3x2fStack {
    public int depth;
    public Matrix3x2fStack pushMatrix() { depth++; return this; }
    public Matrix3x2fStack popMatrix() { depth--; return this; }
    public Matrix3x2fStack translate(float x, float y) { return this; }
    public Matrix3x2fStack scale(float x, float y) { return this; }
}
