package com.kindinject.client.module;

/**
 * The five fixed module categories. Name, one-line description and icon id are the single source
 * the ClickGUI reads; the GUI never hard-codes category text.
 */
public enum Category {
    COMBAT("Combat", "Enhance your combat experience.", "combat"),
    MOVEMENT("Movement", "Control how you move through the world.", "movement"),
    PLAYER("Player", "Tune your player and interactions.", "player"),
    RENDER("Render", "Change what you see on screen.", "render"),
    OTHER("Other", "Utilities and everything else.", "other");

    private final String displayName;
    private final String description;
    private final String iconId;

    Category(String displayName, String description, String iconId) {
        this.displayName = displayName;
        this.description = description;
        this.iconId = iconId;
    }

    public String displayName() { return displayName; }
    public String description() { return description; }
    /** Icon id understood by the ClickGUI icon set. */
    public String iconId() { return iconId; }
}
