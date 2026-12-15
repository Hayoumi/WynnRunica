package com.WynnRunica;

public final class VersionCheckerTest {
    public static void main(String[] args) {
        check(VersionChecker.isNewer("2.2.0", "2.1.2"), "2.2.0 should be newer than 2.1.2");
        check(VersionChecker.isNewer("v2.2.0", "2.1.2"), "v2.2.0 should be newer than 2.1.2");
        check(VersionChecker.isNewer("2.1.10", "2.1.2"), "2.1.10 should be newer than 2.1.2");
        check(!VersionChecker.isNewer("2.1.2", "2.1.2"), "equal versions should not be newer");
        check(!VersionChecker.isNewer("2.1.2", "2.2.0"), "older release should not trigger update");
        check(!VersionChecker.isNewer("2.1.2", "2.2.0-beta"), "older release vs beta should not trigger update");
        check(!VersionChecker.isNewer(null, "2.2.0"), "null candidate must be false");
        System.out.println("VersionCheckerTest: all checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
