package com.kindinject.client.command;

import com.kindinject.client.Client;
import com.kindinject.client.command.commands.ModuleCommand;
import com.kindinject.client.event.ChatSendEvent;
import com.kindinject.client.util.ChatUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Structure follows Myau's CommandManager (used with permission).
 * Myau intercepts the C01PacketChatMessage packet; here the version adapters post a ChatSendEvent
 * from their chat-send hook instead, so client-core stays free of net.minecraft.
 */
public class CommandManager {
    public ArrayList<Command> commands;

    public CommandManager() {
        this.commands = new ArrayList<>();
    }

    public void handleCommand(String string) {
        List<String> params = Arrays.asList(string.substring(1).trim().split("\\s+"));
        ArrayList<String> arrayList = new ArrayList<>(params);
        if (params.get(0).isEmpty()) {
            ChatUtil.sendFormatted(String.format("%sUnknown command&r", Client.CLIENT_NAME).replace("&", "§"));
        } else {
            for (Command command : this.commands) {
                for (String name : command.names) {
                    if (params.get(0).equalsIgnoreCase(name)) {
                        command.runCommand(arrayList);
                        return;
                    }
                }
            }
            // Myau's ModuleCommand lists every module name; ours are loaded later, so look them up here.
            Client c = Client.get();
            if (c != null && c.modules().get(params.get(0)) != null) {
                for (Command command : this.commands) {
                    if (command instanceof ModuleCommand) {
                        command.runCommand(arrayList);
                        return;
                    }
                }
            }
            ChatUtil.sendFormatted(String.format("%sUnknown command (&o%s&r)&r", Client.CLIENT_NAME, params.get(0)).replace("&", "§"));
        }
    }

    public boolean isTypingCommand(String string) {
        if (string == null || string.length() < 2) {
            return false;
        } else {
            return string.charAt(0) == '.' && Character.isLetterOrDigit(string.charAt(1));
        }
    }

    /** Subscribed to ChatSendEvent by Client; replaces Myau's onPacket. */
    public void onChatSend(ChatSendEvent event) {
        String msg = event.getMessage();
        if (this.isTypingCommand(msg)) {
            event.cancel();
            this.handleCommand(msg);
        }
    }
}
