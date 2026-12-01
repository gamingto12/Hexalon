package me.gamingto12.hexalon;

import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.RemoteRepository;
import org.jetbrains.annotations.NotNull;

@SuppressWarnings("UnstableApiUsage")
public class HexalonLibraryManager implements PluginLoader
{
    private static final String[] LIBRARIES = {
            "com.discord4j:discord4j-core:3.3.3",
            "io.projectreactor:reactor-core:3.8.3",
    };

    @Override
    public void classloader(@NotNull PluginClasspathBuilder builder)
    {
        MavenLibraryResolver resolver = new MavenLibraryResolver();
        for (String coordinates : LIBRARIES)
            resolver.addDependency(new Dependency(new DefaultArtifact(coordinates), null));

        resolver.addRepository(new RemoteRepository.Builder("central", "default", MavenLibraryResolver.MAVEN_CENTRAL_DEFAULT_MIRROR).build());
        builder.addLibrary(resolver);
    }

}
