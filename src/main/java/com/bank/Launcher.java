package com.bank;

/**
 * Entry point. It is separate from MainApp because Java refuses to start a class
 * that extends Application directly when JavaFX is only on the classpath
 * ("JavaFX runtime components are missing").
 */
public class Launcher {
    public static void main(String[] args) {
        MainApp.main(args);
    }
}
