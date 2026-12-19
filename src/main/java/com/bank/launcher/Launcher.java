package com.bank.launcher;

/**
 * Plain launcher entry point that starts MainApp without requiring explicit JavaFX module flags
 * when executed from an IDE or shaded JAR.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        MainApp.main(args);
    }
}
