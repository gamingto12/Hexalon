package me.gamingto12.api.minecraft;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.ApiStatus;

/**
 * Class discovery and construction shared by {@code CommandLoader} and {@code ListenerLoader}.
 *
 * <p>This reads the class list from the jar (or class directory) that the plugin's main class came from, so it
 * needs no extra library and never touches other plugins' classes. Classes are loaded <em>without</em>
 * initializing them, and a class that cannot be loaded (for example one that refers to an optional dependency
 * that is not installed) is skipped instead of failing everything.
 */
@ApiStatus.Internal
public final class PluginClasses
{
    private PluginClasses()
    {
    }

    /**
     * Finds the concrete subtypes of {@code type} in {@code basePackage} (and its sub-packages) of the jar that
     * {@code anchor} was loaded from.
     *
     * @param anchor      usually the plugin's main class; its code source and class loader are used
     * @param basePackage e.g. {@code "com.example.myplugin.commands"}; blank scans the whole jar
     * @param onSkipped   told about classes that could not be loaded, may be {@code null}
     */
    public static <T> List<Class<? extends T>> subtypes(Class<?> anchor, String basePackage, Class<T> type,
                                                        BiConsumer<String, Throwable> onSkipped)
    {
        ClassLoader loader = anchor.getClassLoader();
        List<Class<? extends T>> found = new ArrayList<>();

        for (String name : classNames(anchor, basePackage))
        {
            try
            {
                Class<?> candidate = Class.forName(name, false, loader);
                if (type.isAssignableFrom(candidate) && candidate != type
                        && !candidate.isInterface() && !Modifier.isAbstract(candidate.getModifiers()))
                {
                    found.add(candidate.asSubclass(type));
                }
            }
            catch (ClassNotFoundException | LinkageError error)
            {
                if (onSkipped != null)
                    onSkipped.accept(name, error);
            }
        }
        return found;
    }

    /**
     * Constructs {@code type} with a one-argument constructor that accepts the plugin (its parameter may be
     * {@code Plugin} or your own plugin class), otherwise with a no-argument one.
     */
    public static <T> T instantiate(Plugin plugin, Class<? extends T> type) throws ReflectiveOperationException
    {
        for (Constructor<?> candidate : type.getDeclaredConstructors())
        {
            Class<?>[] parameters = candidate.getParameterTypes();
            if (parameters.length == 1 && parameters[0].isInstance(plugin))
            {
                candidate.setAccessible(true);
                return type.cast(candidate.newInstance(plugin));
            }
        }

        Constructor<? extends T> empty = type.getDeclaredConstructor();
        empty.setAccessible(true);
        return empty.newInstance();
    }

    /** Sorted, so that load order is the same on every run. */
    static List<String> classNames(Class<?> anchor, String basePackage)
    {
        CodeSource source = anchor.getProtectionDomain().getCodeSource();
        URL location = source == null ? null : source.getLocation();
        if (location == null)
            throw new IllegalStateException(anchor.getName() + " has no code source to scan");

        String prefix = basePackage == null || basePackage.isBlank() ? "" : basePackage.replace('.', '/') + "/";
        List<String> names = new ArrayList<>();
        try
        {
            Path path = Path.of(location.toURI());
            if (Files.isDirectory(path))
                collectFromDirectory(path, prefix, names);
            else
                collectFromJar(path, prefix, names);
        }
        catch (IOException | URISyntaxException error)
        {
            throw new IllegalStateException("Could not read classes of " + anchor.getName() + " from " + location, error);
        }

        Collections.sort(names);
        return names;
    }

    private static void collectFromJar(Path jar, String prefix, List<String> names) throws IOException
    {
        try (JarFile file = new JarFile(jar.toFile()))
        {
            Enumeration<JarEntry> entries = file.entries();
            while (entries.hasMoreElements())
                addIfClass(entries.nextElement().getName(), prefix, names);
        }
    }

    private static void collectFromDirectory(Path root, String prefix, List<String> names) throws IOException
    {
        try (Stream<Path> files = Files.walk(root))
        {
            files.filter(Files::isRegularFile)
                    .forEach(file -> addIfClass(root.relativize(file).toString().replace('\\', '/'), prefix, names));
        }
    }

    private static void addIfClass(String entry, String prefix, List<String> names)
    {
        if (!entry.endsWith(".class") || !entry.startsWith(prefix) || entry.startsWith("META-INF/"))
            return;

        String simple = entry.substring(entry.lastIndexOf('/') + 1);
        if (simple.equals("module-info.class") || simple.equals("package-info.class"))
            return;

        String binaryName = entry.substring(0, entry.length() - ".class".length()).replace('/', '.');
        // Anonymous and local classes (Outer$1, Outer$1Local) are never commands or listeners.
        if (binaryName.matches(".*\\$[0-9].*"))
            return;
        names.add(binaryName);
    }
}
