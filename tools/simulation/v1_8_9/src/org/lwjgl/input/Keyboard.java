package org.lwjgl.input;
public class Keyboard {
    static int[] queue = new int[0]; static int pos = -1;
    public static void push(int key) { queue = new int[] { key, -key }; pos = -1; }
    public static boolean next() { if (pos + 1 < queue.length) { pos++; return true; } return false; }
    public static int getEventKey() { return Math.abs(queue[pos]); }
    public static boolean getEventKeyState() { return queue[pos] > 0; }
}
