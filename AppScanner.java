package com.mpesa;

import java.util.Scanner;

/**
 * Single shared Scanner for the whole application.
 *
 * Rules:
 *  - Every module reads from AppScanner.get() instead of new Scanner(System.in)
 *  - Nobody ever calls AppScanner.get().close() — System.in must stay open
 *    for the entire lifetime of the JVM.
 *  - SimpleMain.main() calls AppScanner.close() exactly once, at the very end,
 *    right before the process exits.
 */
public final class AppScanner {

    private static final Scanner INSTANCE = new Scanner(System.in);

    private AppScanner() {}

    /** Returns the shared Scanner. Never call close() on the returned instance. */
    public static Scanner get() {
        return INSTANCE;
    }

    /** Called only by SimpleMain right before the process exits. */
    static void close() {
        INSTANCE.close();
    }
}
