package me.gamingto12.api;

/**
 * Holds the active {@link HexalonApi}.
 * Use {@link HexalonApi#get()} instead of this class.
 */
public final class HexalonApiProvider
{
    private static volatile HexalonApi instance;

    private HexalonApiProvider()
    {
    }

    static HexalonApi get()
    {
        HexalonApi api = instance;
        if (api == null)
            throw new IllegalStateException(
                    "Hexalon is not enabled. Add it as a dependency so it loads before your plugin.");
        return api;
    }

    static boolean isAvailable()
    {
        return instance != null;
    }

    /** Internal: called by Hexalon when it enables. Not part of the public API. */
    public static void register(HexalonApi api)
    {
        instance = api;
    }

    /** Internal: called by Hexalon when it disables. Not part of the public API. */
    public static void unregister()
    {
        instance = null;
    }
}