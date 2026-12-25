package com.kindinject.client;

import com.kindinject.client.command.CommandManager;
import com.kindinject.client.command.commands.BindCommand;
import com.kindinject.client.command.commands.ConfigCommand;
import com.kindinject.client.command.commands.HelpCommand;
import com.kindinject.client.command.commands.HideCommand;
import com.kindinject.client.command.commands.ModuleCommand;
import com.kindinject.client.command.commands.ShowCommand;
import com.kindinject.client.command.commands.ToggleCommand;
import com.kindinject.client.config.ConfigManager;
import com.kindinject.client.event.ChatSendEvent;
import com.kindinject.client.event.Event;
import com.kindinject.client.event.EventListener;
import com.kindinject.client.event.PacketEvent;
import com.kindinject.client.game.GameBridge;
import com.kindinject.client.management.BlinkManager;
import com.kindinject.client.module.Module;
import com.kindinject.client.module.ModuleManager;

/** Client core: owns the EventBus and ModuleManager. One instance per game JVM. */
public final class Client {

    public static final String NAME = "KindInject";
    /** Client version; also written into every config file (older configs are replaced). */
    public static final String VERSION = "0.4.0";
    /** Chat prefix with & colour codes, like Myau.clientName. */
    public static final String CLIENT_NAME = "&7[&dKindInject&7]&r ";

    private static volatile Client instance;

    private final ClientContext context;
    private final EventBus eventBus;
    private final ModuleManager moduleManager;
    private final ConfigManager config;
    private final CommandManager commandManager = new CommandManager();
    private final BlinkManager blinkManager;
    private volatile GameBridge gameBridge;
    private volatile boolean running;

    private Client(ClientContext context) {
        this.blinkManager = new BlinkManager();
        this.context = context;
        final ClientLogger log = context.logger();
        this.eventBus = new EventBus(new EventBus.ErrorHandler() {
            public void onListenerError(Event event, Object listener, Throwable error) {
                log.error("Listener " + listener.getClass().getName() + " failed on " + event.getClass().getSimpleName(), error);
            }
        });
        this.moduleManager = new ModuleManager(eventBus);
        this.moduleManager.addListener(new ModuleManager.Listener() {
            public void onToggle(Module module, boolean enabled) {
                log.info("Module " + module.getName() + " [" + module.getCategory().displayName() + "] " + (enabled ? "enabled" : "disabled"));
            }
            public void onError(Module module, String phase, Throwable error) {
                log.error("Module " + module.getName() + " failed in " + phase, error);
            }
        });
        this.config = new ConfigManager(moduleManager, context.dataDir(), log);
        this.eventBus.subscribe(ChatSendEvent.class, new EventListener<ChatSendEvent>() {
            public void on(ChatSendEvent e) { commandManager.onChatSend(e); }
        });
        this.eventBus.subscribe(PacketEvent.class, new EventListener<PacketEvent>() {
            public void on(PacketEvent e) {
                if (e.getType() != PacketEvent.Type.SEND) {
                    return;
                }
                if (blinkManager.offerPacket(e.getPacketHandle())){
                    e.cancel();
                }
            }
        });
        commandManager.commands.add(new BindCommand());
        commandManager.commands.add(new ConfigCommand());
        commandManager.commands.add(new ToggleCommand());
        commandManager.commands.add(new HideCommand());
        commandManager.commands.add(new ShowCommand());
        commandManager.commands.add(new HelpCommand());
        commandManager.commands.add(new ModuleCommand());
    }

    /** Creates the singleton. @throws IllegalStateException when already created */
    public static synchronized Client create(ClientContext context) {
        if (instance != null) throw new IllegalStateException("Client already initialized");
        Client c = new Client(context);
        c.running = true;
        instance = c;
        return c;
    }

    public static Client get() { return instance; }

    public BlinkManager blinkManager() {return blinkManager;}
    public ClientContext context() { return context; }
    public EventBus eventBus() { return eventBus; }
    public ModuleManager modules() { return moduleManager; }
    public ConfigManager config() { return config; }
    public CommandManager commands() { return commandManager; }
    /** Set once by the version adapter at startup; null until then. */
    public GameBridge gameBridge() { return gameBridge; }
    public void setGameBridge(GameBridge bridge) { this.gameBridge = bridge; }
    public boolean isRunning() { return running; }

    /** Stops event dispatch and disables modules. The agent itself stays loaded (JVM limitation). */
    public synchronized void shutdown() {
        if (!running) return;
        running = false;
        ConfigManager.Result r = config.save();
        if (!r.ok) context.logger().warn("Could not save config on shutdown: " + r.message);
        moduleManager.shutdown();
        eventBus.shutdown();
        context.logger().info("Client core shut down.");
    }

    /**
     * Drops a client whose initialization failed so a later attach can retry from scratch.
     * Shuts it down first. Has no effect on the game beyond what shutdown() does.
     */
    public static synchronized void release() {
        Client c = instance;
        if (c != null) c.shutdown();
        instance = null;
    }

    /** Test support only. */
    static synchronized void resetForTests() { instance = null; }
}
