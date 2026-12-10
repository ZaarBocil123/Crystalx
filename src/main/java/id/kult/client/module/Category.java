package id.kult.client.module;

public enum Category {
    MOVEMENT("Movement"),
    RENDER("Render"),
    HUD("HUD"),
    CHRISTMAS("Christmas");

    private final String display;

    Category(String display) { this.display = display; }

    public String getDisplay() { return display; }
}
