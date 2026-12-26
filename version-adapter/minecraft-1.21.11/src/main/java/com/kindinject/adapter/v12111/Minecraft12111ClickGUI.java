package com.kindinject.adapter.v12111;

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

import static com.kindinject.adapter.v12111.Minecraft12111Mappings.*;

/**
 * ClickGUI host on the modern Screen system: an ASM generated subclass of the runtime Screen class
 * that forwards render(GuiGraphics,...), MouseButtonEvent and KeyEvent callbacks to the bridge and
 * suppresses the blurred background so the game stays visible around the panel.
 */
public final class Minecraft12111ClickGUI implements ClickGUIManager.ScreenHost, Opcodes {

    public static final String GENERATED_NAME = "kindinject_gen/ClickGuiScreen12111";

    private final Object minecraft;
    private final Method setScreen;
    private final Field screen;
    private final Class<?> screenClass;
    private final Method render, renderBackground, nextStratum, isPauseScreen;
    /** Screens the GUI may open over: death screen, survival inventory, ESC game menu. */
    private final Class<?>[] overlayParents;
    private final Method screenClosed;
    /** The screen the GUI was opened over; restored on close. Client thread only. */
    private Object parent;

    public Minecraft12111ClickGUI(ClassLoader gameLoader, ClassLoader agentLoader, MappingTable m, Object minecraft) {
        this(gameLoader, agentLoader, m, minecraft, null);
    }

    public Minecraft12111ClickGUI(ClassLoader gameLoader, ClassLoader agentLoader, MappingTable m, Object minecraft, java.lang.instrument.Instrumentation inst) {
        this.minecraft = minecraft;
        this.setScreen = m.resolveMethod(gameLoader, M_SET_SCREEN);
        this.screen = m.resolveField(gameLoader, F_SCREEN);
        this.render = m.resolveMethod(gameLoader, M_SCREEN_RENDER);
        this.renderBackground = m.resolveMethod(gameLoader, M_SCREEN_BACKGROUND);
        this.nextStratum = m.resolveMethod(gameLoader, M_NEXT_STRATUM);
        this.isPauseScreen = m.resolveMethod(gameLoader, M_SCREEN_PAUSE);
        this.screenClosed = m.resolveMethod(gameLoader, M_SCREEN_REMOVED);
        this.overlayParents = new Class<?>[] {
                m.resolveClass(gameLoader, DEATH_SCREEN),
                m.resolveClass(gameLoader, INVENTORY_SCREEN),
                m.resolveClass(gameLoader, PAUSE_SCREEN) };
        GeneratedClassLoader gl = new GeneratedClassLoader(gameLoader, agentLoader);
        // Forge/NeoForge: Minecraft lives in a named module; let the generated screen extend its Screen class
        if (inst != null) com.kindinject.adapter.ModuleAccess.open(inst, minecraft.getClass(), gl);
        this.screenClass = gl.define(GENERATED_NAME.replace('/', '.'), generate(m));
    }

    public static byte[] generate(MappingTable m) {
        String sup = m.c(SCREEN);
        String b = HookBridge.INTERNAL_NAME;
        String mouse = m.c(MOUSE_EVENT);
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        // Java 8 class version: required for invokestatic on the Component interface. Frames are
        // written by hand (one branch target) so no class loading happens during generation.
        cw.visit(V1_8, ACC_PUBLIC | ACC_SUPER, GENERATED_NAME, null, sup, null);

        MappingTable.Entry lit = m.get(M_LITERAL);
        MethodVisitor mv = cw.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitLdcInsn("KindInject ClickGUI");
        mv.visitMethodInsn(INVOKESTATIC, lit.owner, lit.name, lit.desc, true); // Component is an interface
        mv.visitMethodInsn(INVOKESPECIAL, sup, "<init>", m.get(M_SCREEN_INIT).desc, false);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        // render(GuiGraphics, int, int, float)
        MappingTable.Entry e = m.get(M_SCREEN_RENDER);
        mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0); mv.visitVarInsn(ALOAD, 1);
        mv.visitVarInsn(ILOAD, 2); mv.visitVarInsn(ILOAD, 3); mv.visitVarInsn(FLOAD, 4);
        mv.visitMethodInsn(INVOKESTATIC, b, "screenRender", "(Ljava/lang/Object;Ljava/lang/Object;IIF)V", false);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        // renderBackground(...) -> no blur / no dim; the panel draws its own backdrop
        e = m.get(M_SCREEN_BACKGROUND);
        mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, null);
        mv.visitCode(); mv.visitInsn(RETURN); mv.visitMaxs(0, 0); mv.visitEnd();

        mouse(cw, m.get(M_MOUSE_CLICKED), m, mouse, "screenMouseClicked");
        mouse(cw, m.get(M_MOUSE_RELEASED), m, mouse, "screenMouseReleased");
        mouse(cw, m.get(M_MOUSE_DRAGGED), m, mouse, "screenMouseDragged");

        // keyPressed(KeyEvent): bridge first, vanilla handling (ESC -> onClose) otherwise
        e = m.get(M_SCREEN_KEY);
        MappingTable.Entry keyOf = m.get(M_KEY_KEY);
        mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitVarInsn(ALOAD, 1);
        mv.visitMethodInsn(INVOKEVIRTUAL, keyOf.owner, keyOf.name, keyOf.desc, false);
        mv.visitInsn(ICONST_0);
        mv.visitMethodInsn(INVOKESTATIC, b, "screenKey", "(Ljava/lang/Object;IC)Z", false);
        Label handled = new Label();
        mv.visitJumpInsn(IFNE, handled);
        mv.visitVarInsn(ALOAD, 0); mv.visitVarInsn(ALOAD, 1);
        mv.visitMethodInsn(INVOKESPECIAL, sup, e.name, e.desc, false);
        mv.visitInsn(IRETURN);
        mv.visitLabel(handled);
        mv.visitFrame(F_SAME, 0, null, 0, null);
        mv.visitInsn(ICONST_1);
        mv.visitInsn(IRETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        // mouseScrolled(double x, double y, double horizontal, double vertical)
        e = m.get(M_MOUSE_SCROLLED);
        mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitVarInsn(DLOAD, 1); mv.visitVarInsn(DLOAD, 3); mv.visitVarInsn(DLOAD, 7);
        mv.visitMethodInsn(INVOKESTATIC, b, "screenScroll", "(Ljava/lang/Object;DDD)Z", false);
        mv.visitInsn(IRETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        // charTyped(CharacterEvent)
        e = m.get(M_CHAR_TYPED);
        MappingTable.Entry cp = m.get(M_CHAR_CODEPOINT);
        mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitVarInsn(ALOAD, 1);
        mv.visitMethodInsn(INVOKEVIRTUAL, cp.owner, cp.name, cp.desc, false);
        mv.visitMethodInsn(INVOKESTATIC, b, "screenChar", "(Ljava/lang/Object;I)Z", false);
        mv.visitInsn(IRETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        e = m.get(M_SCREEN_REMOVED);
        mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitMethodInsn(INVOKESPECIAL, sup, e.name, e.desc, false);
        mv.visitVarInsn(ALOAD, 0);
        mv.visitMethodInsn(INVOKESTATIC, b, "screenClosed", "(Ljava/lang/Object;)V", false);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        // isPauseScreen: asks the bridge (false from the world, follows the ESC menu over it)
        e = m.get(M_SCREEN_PAUSE);
        mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitMethodInsn(INVOKESTATIC, b, "screenPauses", "(Ljava/lang/Object;)Z", false);
        mv.visitInsn(IRETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();

        cw.visitEnd();
        return cw.toByteArray();
    }

    private static void mouse(ClassWriter cw, MappingTable.Entry e, MappingTable m, String mouseEvent, String bridge) {
        MappingTable.Entry x = m.get(M_MOUSE_X), y = m.get(M_MOUSE_Y), btn = m.get(M_MOUSE_BUTTON);
        MethodVisitor mv = cw.visitMethod(ACC_PUBLIC, e.name, e.desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitVarInsn(ALOAD, 1); mv.visitMethodInsn(INVOKEVIRTUAL, mouseEvent, x.name, x.desc, false);
        mv.visitVarInsn(ALOAD, 1); mv.visitMethodInsn(INVOKEVIRTUAL, mouseEvent, y.name, y.desc, false);
        mv.visitVarInsn(ALOAD, 1); mv.visitMethodInsn(INVOKEVIRTUAL, mouseEvent, btn.name, btn.desc, false);
        mv.visitMethodInsn(INVOKESTATIC, HookBridge.INTERNAL_NAME, bridge, "(Ljava/lang/Object;DDI)Z", false);
        mv.visitInsn(IRETURN);
        mv.visitMaxs(0, 0); mv.visitEnd();
    }

    public Class<?> screenClass() { return screenClass; }

    /**
     * Opens the GUI. Over an allowed screen the screen field is cleared first, so setScreen does
     * not call that screen's removed() (the inventory menu would give back its crafting grid and
     * cursor item); the screen object is kept and shown again on close. Input then goes only to
     * the GUI screen, so the buttons and slots behind it cannot be used.
     */
    public void open() {
        Object current = Reflect.get(screen, minecraft);
        Object gui;
        try {
            gui = screenClass.getConstructor().newInstance();
        } catch (ReflectiveOperationException ex) {
            throw new HookException("Cannot create ClickGUI screen", ex);
        }
        parent = current != null && isOverlayParent(current) ? current : null;
        if (parent != null) set(null);
        try {
            Reflect.call(setScreen, minecraft, gui);
        } catch (RuntimeException ex) {
            if (parent != null && Reflect.get(screen, minecraft) == null) set(parent);
            parent = null;
            throw ex;
        }
    }

    /** Closes the GUI and shows the screen it was opened over again (or the world). */
    public void close() {
        if (!isOpen()) return;
        Object back = parent;
        parent = null;
        if (back == null) { Reflect.call(setScreen, minecraft, new Object[] { null }); return; }
        // Put the kept screen object back as it was, without initialising it again (the death
        // screen would disable its buttons for good), then run the GUI screen's close callback.
        Object gui = Reflect.get(screen, minecraft);
        set(back);
        Reflect.call(screenClosed, gui);
    }

    public boolean isOpen() { return screenClass.isInstance(Reflect.get(screen, minecraft)); }

    public boolean canOpen() {
        Object current = Reflect.get(screen, minecraft);
        return current == null || isOverlayParent(current);
    }

    public boolean canOpenOverScreen() {
        Object current = Reflect.get(screen, minecraft);
        return current != null && isOverlayParent(current);
    }

    /**
     * Draws the screen behind the GUI the way Screen.renderWithTooltipAndSubtitles does (its
     * background, then its widgets, each in its own stratum), with the mouse off-screen so nothing
     * hovers. A final stratum keeps the GUI above the parent's text.
     */
    public void renderBackdrop(Object graphics, float partialTicks) {
        Object p = parent;
        if (p == null || graphics == null) return;
        Reflect.call(renderBackground, p, graphics, -1, -1, partialTicks);
        Reflect.call(nextStratum, graphics);
        Reflect.call(render, p, graphics, -1, -1, partialTicks);
        Reflect.call(nextStratum, graphics);
    }

    public boolean pausesGame() {
        Object p = parent;
        return p != null && Boolean.TRUE.equals(Reflect.call(isPauseScreen, p));
    }

    private boolean isOverlayParent(Object s) {
        for (Class<?> c : overlayParents) if (c.isInstance(s)) return true;
        return false;
    }

    private void set(Object s) {
        try {
            screen.set(minecraft, s);
        } catch (IllegalAccessException ex) {
            throw new HookException("Cannot set current screen", ex);
        }
    }
}
