package me.gamingto12.hexalon.update;

import java.math.BigInteger;
import java.util.regex.Pattern;

/** Comparison of dotted numeric versions such as {@code 1.3.0}. */
public final class Versions
{
    private static final Pattern DOTTED_NUMBER = Pattern.compile("\\d+(?:\\.\\d+)*");

    private Versions()
    {
    }

    public static boolean isDotted(String version)
    {
        return DOTTED_NUMBER.matcher(version).matches();
    }

    /**
     * @return negative, zero or positive as {@code first} is older than, equal to or newer than
     *         {@code second}. Missing trailing parts count as zero, so {@code 1.2} equals {@code 1.2.0}.
     * @throws NumberFormatException if either argument is not a dotted number
     */
    public static int compare(String first, String second)
    {
        String[] a = first.split("\\.");
        String[] b = second.split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++)
        {
            BigInteger left = i < a.length ? new BigInteger(a[i]) : BigInteger.ZERO;
            BigInteger right = i < b.length ? new BigInteger(b[i]) : BigInteger.ZERO;
            int comparison = left.compareTo(right);
            if (comparison != 0)
                return comparison;
        }
        return 0;
    }
}
