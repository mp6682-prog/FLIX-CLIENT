package dev.flixclient.launcher.model;

public enum AccountType {
    MICROSOFT("Premium (Microsoft)"),
    OFFLINE("Local (offline)");

    private final String label;
    AccountType(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
