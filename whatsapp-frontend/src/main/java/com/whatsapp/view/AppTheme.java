package com.whatsapp.view;

/** Centralized style tokens for a WhatsApp-inspired JavaFX UI. */
public final class AppTheme {
    private AppTheme() {}

    public static final String GREEN_DARK = "#075E54";
    public static final String GREEN = "#128C7E";
    public static final String GREEN_LIGHT = "#25D366";
    public static final String BG = "#F0F2F5";
    public static final String CHAT_BG = "#EFEAE2";
    public static final String SURFACE = "#FFFFFF";
    public static final String TEXT = "#111B21";
    public static final String MUTED = "#667781";
    public static final String BORDER = "#E9EDEF";
    public static final String INCOMING = "#FFFFFF";
    public static final String OUTGOING = "#D9FDD3";
    public static final String RED = "#E53935";

    public static final String APP_BG = "-fx-background-color: " + BG + ";";
    public static final String CARD = "-fx-background-color: " + SURFACE + "; -fx-background-radius: 16;"
            + " -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.10), 18, 0.12, 0, 4);";

    public static String buttonPrimary() {
        return "-fx-background-color: " + GREEN_DARK + "; -fx-text-fill: white; -fx-font-weight: bold;"
                + " -fx-background-radius: 10; -fx-cursor: hand; -fx-font-size: 13px;";
    }

    public static String buttonSecondary() {
        return "-fx-background-color: #E9EDEF; -fx-text-fill: " + TEXT + "; -fx-font-weight: bold;"
                + " -fx-background-radius: 10; -fx-cursor: hand; -fx-font-size: 13px;";
    }

    public static String textField() {
        return "-fx-background-color: #F7F8FA; -fx-background-radius: 10; -fx-border-color: " + BORDER + ";"
                + " -fx-border-radius: 10; -fx-padding: 10 12 10 12; -fx-font-size: 13px;";
    }

    public static String sidebarItem(boolean active) {
        String bg = active ? "#F0F2F5" : "white";
        return "-fx-background-color: " + bg + "; -fx-background-radius: 10; -fx-cursor: hand;"
                + " -fx-padding: 10 12 10 12;";
    }
}
