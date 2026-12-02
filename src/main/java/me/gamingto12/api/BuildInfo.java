package me.gamingto12.api;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import me.gamingto12.hexalon.Hexalon;

/**
 * Build metadata written into {@code build.properties} by Gradle.
 *
 * @param version the base version (e.g. {@code 1.2.45}); falls back to the plugin descriptor
 * @param number  the local build counter
 */
public record BuildInfo(String author, String version, String number, String date)
{
    public static BuildInfo load(Hexalon plugin, File pluginFile)
    {
        Properties properties = new Properties();
        try (JarFile jar = new JarFile(pluginFile))
        {
            JarEntry entry = jar.getJarEntry("build.properties");
            if (entry == null)
            {
                plugin.getSLF4JLogger().warn("Could not find build.properties in {}; using plugin metadata defaults.",
                        pluginFile);
            }
            else
            {
                try (InputStream in = jar.getInputStream(entry))
                {
                    properties.load(in);
                }
            }
        }
        catch (IOException error)
        {
            plugin.getSLF4JLogger().warn("Could not read build.properties from {}; using plugin metadata defaults: {}",
                    pluginFile, error.getMessage());
        }

        return new BuildInfo(
                properties.getProperty("buildAuthor", "unknown"),
                properties.getProperty("buildVersion", plugin.getPluginMeta().getVersion()),
                properties.getProperty("buildNumber", "1"),
                properties.getProperty("buildDate", "unknown"));
    }
}