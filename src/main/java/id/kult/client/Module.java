package id.kult.client;

public class Module {
    public final String name, description;
    public boolean enabled;
    public Runnable onDisable = () -> {};

    public Module(String name, String description, boolean enabled) {
        this.name = name; this.description = description; this.enabled = enabled;
    }

    public void toggle() {
        enabled = !enabled;
        if (!enabled) onDisable.run();
    }
}
