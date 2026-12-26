package com.kindinject.adapter.v189;

import com.kindinject.adapter.GeneratedClassLoader;
import com.kindinject.adapter.HookException;
import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.Reflect;
import com.kindinject.bridge.HookBridge;
import com.kindinject.clickgui.ClickGUIManager;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static com.kindinject.adapter.v189.Minecraft189Mappings.*;

/**
 * ClickGUI host on the 1.8.9 GuiScreen system. A subclass of the runtime GuiScreen class is
 * generated with ASM (the agent cannot compile against obfuscated classes) and every callback is
 * forwarded to {@link HookBridge}. All methods run on the client thread.
 */
public final class Minecraft189ClickGUI implements ClickGUIManager.ScreenHost, Opcodes {

    public static final String GENERATED_NAME = "kindinject_gen/ClickGuiScreen189";

    private final Object minecraft;
    private final Method displayGuiScreen;
    private final Field currentScreen;
    private final Class<?> screenClass;
    private final Method drawScreen, pausesGame, glClear, glColor, disableItemLighting;
    /** Screens the GUI may open over: death screen, survival inventory, ESC game menu. */
    private final Class<?>[] overlayParents;
    private final Method screenClosed;
    /** The screen the GUI was opened over; restored on close. Client thread only. */
    private Object parent;

    public Minecraft189ClickGUI(ClassLoader gameLoader, ClassLoader agentLoader, MappingTable m, Object minecraft) {
        this(gameLoader, agentLoader, m, minecraft, null);
    }

    public Minecraft189ClickGUI(ClassLoader gameLoader, ClassLoader agentLoader, MappingTable m, Object minecraft, java.lang.instrument.Instrumentation inst) {
        this.minecraft = minecraft;
        this.displayGuiScreen = m.resolveMethod(gameLoader, M_DISPLAY_GUI_SCREEN);
        this.currentScreen = m.resolveField(gameLoader, F_CURRENT_SCREEN);
        this.drawScreen = m.resolveMethod(gameLoader, M_SCREEN_DRAW);
        this.pausesGame = m.resolveMethod(gameLoader, M_SCREEN_PAUSES);
        this.glClear = m.resolveMethod(gameLoader, M_GL_CLEAR);
        this.glColor = m.resolveMethod(gameLoader, M_GL_COLOR);
        this.disableItemLighting = m.resolveMethod(gameLoader, M_RH_DISABLE_ITEM_LIGHTING);
        this.screenClosed = m.resolveMethod(gameLoader, M_SCREEN_CLOSED);
        this.overlayParents = new Class<?>[] {
                m.resolveClass(gameLoader, GUI_GAME_OVER),
                m.resolveClass(gameLoader, GUI_INVENTORY),
                m.resolveClass(gameLoader, GUI_INGAME_MENU) };
        byte[] bytes = generate(m);
        GeneratedClassLoader gl = new GeneratedClassLoader(gameLoader, agentLoader);
        // Forge/NeoForge: Minecraft lives in a named module; let the generated screen extend its Screen class
        if (inst != null) com.kindinject.adapter.ModuleAccess.open(inst, minecraft.getClass(), gl);
        this.screenClass = gl.define(GENERATED_NAME.replace('/', '.'), bytes);
    }

    /** Builds the GuiScreen subclass. Class version 50 without frames: no frame computation needed. */
    public static byte[] generate(MappingTable m) {
        String sup = m.c(GUI_SCREEN);
        String b = HookBridge.INTERNAL_NAME;
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(V1_6, ACC_PUBLIC | ACC_SUPER, GENERATED_NAME, null, sup, null);

        MethodVisitor mv = cw.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitMethodInsn(INVOKESPECIAL, sup, "<init>", m.get(M_SCREEN_INIT).desc, false);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        // drawScreen(int mouseX, int mouseY, float partialTicks)
        MappingTable.Entry e = m.get(M_SCREEN_DRAW);
        mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0); mv.visitInsn(ACONST_NULL);
        mv.visitVarInsn(ILOAD, 1); mv.visitVarInsn(ILOAD, 2); mv.visitVarInsn(FLOAD, 3);
        mv.visitMethodInsn(INVOKESTATIC, b, "screenRender", "(Ljava/lang/Object;Ljava/lang/Object;IIF)V", false);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        mouse(cw, m.get(M_SCREEN_CLICK), "screenMouseClicked");
        mouse(cw, m.get(M_SCREEN_RELEASE), "screenMouseReleased");
        mouse(cw, m.get(M_SCREEN_DRAG), "screenMouseDragged");

        // keyTyped(char typedChar, int keyCode): bridge first, vanilla handling (ESC closes) otherwise
        e = m.get(M_SCREEN_KEY);
        mv = cw.visitMethod(ACC_PROTECTED, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0); mv.visitVarInsn(ILOAD, 2); mv.visitVarInsn(ILOAD, 1);
        mv.visitMethodInsn(INVOKESTATIC, b, "screenKey", "(Ljava/lang/Object;IC)Z", false);
        Label handled = new Label();
        mv.visitJumpInsn(IFNE, handled);
        mv.visitVarInsn(ALOAD, 0); mv.visitVarInsn(ILOAD, 1); mv.visitVarInsn(ILOAD, 2);
        mv.visitMethodInsn(INVOKESPECIAL, sup, e.name, e.desc, false);
        mv.visitLabel(handled);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        // handleMouseInput(): vanilla first (clicks, drags), then the wheel delta of this LWJGL event.
        // The 1.8.9 GuiScreen has no wheel callback; 120 units = one notch.
        e = m.get(M_SCREEN_MOUSE_INPUT);
        mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, new String[] { "java/io/IOException" });
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitMethodInsn(INVOKESPECIAL, sup, e.name, e.desc, false);
        mv.visitVarInsn(ALOAD, 0);
        mv.visitLdcInsn(-1.0); mv.visitLdcInsn(-1.0);
        mv.visitMethodInsn(INVOKESTATIC, "org/lwjgl/input/Mouse", "getEventDWheel", "()I", false);
        mv.visitInsn(I2D);
        mv.visitLdcInsn(120.0);
        mv.visitInsn(DDIV);
        mv.visitMethodInsn(INVOKESTATIC, b, "screenScroll", "(Ljava/lang/Object;DDD)Z", false);
        mv.visitInsn(POP);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        e = m.get(M_SCREEN_CLOSED);
        mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitMethodInsn(INVOKESPECIAL, sup, e.name, e.desc, false);
        mv.visitVarInsn(ALOAD, 0);
        mv.visitMethodInsn(INVOKESTATIC, b, "screenClosed", "(Ljava/lang/Object;)V", false);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        // doesGuiPauseGame: asks the bridge. Opened from the world it is false (singleplayer keeps
        // running); opened over the ESC menu it follows that menu.
        e = m.get(M_SCREEN_PAUSES);
        mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitMethodInsn(INVOKESTATIC, b, "screenPauses", "(Ljava/lang/Object;)Z", false);
        mv.visitInsn(IRETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        cw.visitEnd();
        return cw.toByteArray();
    }

    private static void mouse(ClassWriter cw, MappingTable.Entry e, String bridge) {
        // (III)V or (IIIJ)V: x, y, button[, time]
        MethodVisitor mv = cw.visitMethod(ACC_PROTECTED, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitVarInsn(ILOAD, 1); mv.visitInsn(I2D);
        mv.visitVarInsn(ILOAD, 2); mv.visitInsn(I2D);
        mv.visitVarInsn(ILOAD, 3);
        mv.visitMethodInsn(INVOKESTATIC, HookBridge.INTERNAL_NAME, bridge, "(Ljava/lang/Object;DDI)Z", false);
        mv.visitInsn(POP);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();
    }

    public Class<?> screenClass() { return screenClass; }

    /**
     * Opens the GUI. Over an allowed screen the current screen field is cleared first, so
     * displayGuiScreen does not call that screen's onGuiClosed (an inventory would give back its
     * crafting grid and cursor item); the screen object is kept and shown again on close. Input
     * then goes only to the GUI screen, so the buttons and slots behind it cannot be used.
     */
    public void open() {
        Object current = Reflect.get(currentScreen, minecraft);
        Object gui;
        try {
            gui = screenClass.newInstance();
        } catch (ReflectiveOperationException ex) {
            throw new HookException("Cannot create ClickGUI screen", ex);
        }
        parent = current != null && isOverlayParent(current) ? current : null;
        if (parent != null) set(null);
        try {
            Reflect.call(displayGuiScreen, minecraft, gui);
        } catch (RuntimeException ex) {
            if (parent != null && Reflect.get(currentScreen, minecraft) == null) set(parent);
            parent = null;
            throw ex;
        }
    }

    /** Closes the GUI and shows the screen it was opened over again (or the world). */
    public void close() {
        if (!isOpen()) return;
        Object back = parent;
        parent = null;
        if (back == null) { Reflect.call(displayGuiScreen, minecraft, new Object[] { null }); return; }
        // Put the kept screen object back as it was, without initialising it again (the death
        // screen would disable its buttons for good), then run the GUI screen's close callback.
        Object gui = Reflect.get(currentScreen, minecraft);
        set(back);
        Reflect.call(screenClosed, gui);
    }

    public boolean isOpen() { return screenClass.isInstance(Reflect.get(currentScreen, minecraft)); }

    public boolean canOpen() {
        Object current = Reflect.get(currentScreen, minecraft);
        return current == null || isOverlayParent(current);
    }

    public boolean canOpenOverScreen() {
        Object current = Reflect.get(currentScreen, minecraft);
        return current != null && isOverlayParent(current);
    }

    /**
     * Draws the screen behind the GUI with the mouse off-screen: no hover, no tooltip. Container
     * screens leave item lighting and depth values behind (the inventory's player model would
     * cover the panel), so lighting is turned off and the depth buffer cleared afterwards.
     */
    public void renderBackdrop(Object graphics, float partialTicks) {
        Object p = parent;
        if (p == null) return;
        Reflect.call(drawScreen, p, -1, -1, partialTicks);
        Reflect.call(disableItemLighting, null);
        Reflect.call(glClear, null, 256); // GL_DEPTH_BUFFER_BIT
        Reflect.call(glColor, null, 1f, 1f, 1f, 1f);
    }

    public boolean pausesGame() {
        Object p = parent;
        return p != null && Boolean.TRUE.equals(Reflect.call(pausesGame, p));
    }

    private boolean isOverlayParent(Object screen) {
        for (Class<?> c : overlayParents) if (c.isInstance(screen)) return true;
        return false;
    }

    private void set(Object screen) {
        try {
            currentScreen.set(minecraft, screen);
        } catch (IllegalAccessException ex) {
            throw new HookException("Cannot set current screen", ex);
        }
    }

    public boolean anyScreen() { return Reflect.get(currentScreen, minecraft) != null; }
}
