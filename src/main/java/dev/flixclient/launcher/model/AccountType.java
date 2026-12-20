package dev.flixclient.launcher.model;

public enum AccountType {
    MICROSOFT("Microsoft"),
    OFFLINE("Offline mode");

    private final String label;
    AccountType(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
