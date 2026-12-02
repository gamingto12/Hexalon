package me.gamingto12.hexalon.update;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import me.gamingto12.api.BuildInfo;
import me.gamingto12.hexalon.Hexalon;
import org.slf4j.Logger;

import me.gamingto12.hexalon.config.HexalonConfig;

/**
 * Checks for a newer Hexalon <em>release</em> every hour and stages it in {@code plugins/update/},
 * where the server installs it on the next restart.
 *
 * <p>The website only ever carries tagged releases (see {@code .github/workflows/release.yml}), and a
 * download is installed only if its Ed25519 signature verifies against the public key bundled in this
 * plugin, so a compromised download host cannot push code to servers. See {@link UpdateVerifier}.
 */
public final class UpdateChecker
{
    private static final URI VERSION_URI = URI.create("https://gamingto12.me/hexalon");
    private static final URI WEBSITE_JAR_URI = URI.create("https://gamingto12.me/Hexalon.jar");
    private static final URI GITHUB_JAR_URI = URI.create(
            "https://github.com/gamingto12/Hexalon/releases/latest/download/Hexalon.jar");
    private static final long CHECK_INTERVAL_TICKS = 60L * 60 * 20;
    private static final long MAX_JAR_BYTES = 64L * 1024 * 1024;
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private final Hexalon plugin;
    private final Logger logger;
    private final HexalonConfig config;
    private final BuildInfo build;
    private final Path installedJar;
    private final UpdateVerifier verifier;
    private final AtomicBoolean checkInProgress = new AtomicBoolean();
    private volatile String stagedVersion = "";

    public UpdateChecker(Hexalon plugin, HexalonConfig config, BuildInfo build, Path installedJar)
    {
        this.plugin = plugin;
        this.logger = plugin.getSLF4JLogger();
        this.config = config;
        this.build = build;
        this.installedJar = installedJar.toAbsolutePath();
        this.verifier = loadVerifier();
    }

    private UpdateVerifier loadVerifier()
    {
        try
        {
            UpdateVerifier loaded = UpdateVerifier.loadBundled();
            if (!loaded.isConfigured())
                logger.warn("This Hexalon build has no update signing key, so updates will be announced "
                        + "but never downloaded. Set one in update-public-key.txt (see tools/UpdateKeys.java).");
            return loaded;
        }
        catch (IllegalArgumentException error)
        {
            logger.error("The bundled update signing key is invalid ({}); updates will not be installed.",
                    error.getMessage());
            return UpdateVerifier.unconfigured();
        }
    }

    public void start()
    {
        var scheduler = plugin.getServer().getScheduler();
        scheduler.runTaskAsynchronously(plugin, this::runCheck);
        scheduler.runTaskTimerAsynchronously(plugin, this::runCheck, CHECK_INTERVAL_TICKS, CHECK_INTERVAL_TICKS);
    }

    private void runCheck()
    {
        if (!config.settings().updater().enabled() || !checkInProgress.compareAndSet(false, true))
            return;
        try
        {
            fetchAndCompare();
        }
        finally
        {
            checkInProgress.set(false);
        }
    }

    private void fetchAndCompare()
    {
        HttpRequest request = HttpRequest.newBuilder(VERSION_URI)
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "text/plain")
                .GET()
                .build();
        try
        {
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200)
            {
                logger.warn("Hexalon update check returned HTTP {}", response.statusCode());
                return;
            }

            String current = build.version().trim();
            String latest = response.body().trim();
            if (!Versions.isDotted(latest) || !Versions.isDotted(current))
            {
                logger.warn("Hexalon update check returned an invalid version: {}", latest);
                return;
            }

            if (Versions.compare(latest, current) <= 0)
            {
                logger.debug("Hexalon is up to date ({}).", current);
            }
            else if (latest.equals(stagedVersion))
            {
                logger.debug("Hexalon {} is already staged and will install on restart.", latest);
            }
            else
            {
                logger.warn("A newer Hexalon release is available: {} (installed: {}).", latest, current);
                if (verifier.isConfigured())
                    stage(latest);
            }
        }
        catch (InterruptedException error)
        {
            Thread.currentThread().interrupt();
            logger.warn("Hexalon update check was interrupted.");
        }
        catch (IOException error)
        {
            logger.warn("Could not check for Hexalon updates: {}", error.getMessage());
        }
    }

    private void stage(String version) throws IOException, InterruptedException
    {
        Path pluginDirectory = installedJar.getParent();
        if (pluginDirectory == null || installedJar.getFileName() == null)
            throw new IOException("Could not determine the plugin JAR directory");

        Path updateDirectory = pluginDirectory.resolve("update");
        Files.createDirectories(updateDirectory);
        Path stagedJar = updateDirectory.resolve(installedJar.getFileName());
        Path temporaryJar = Files.createTempFile(updateDirectory, "Hexalon-update-", ".jar");
        try
        {
            boolean verified = false;
            for (URI source : sources())
            {
                if (fetchVerifiedJar(source, version, temporaryJar))
                {
                    verified = true;
                    break;
                }
            }
            if (!verified)
                throw new IOException("No verified Hexalon " + version + " update could be downloaded");

            try
            {
                Files.move(temporaryJar, stagedJar, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
            catch (AtomicMoveNotSupportedException ignored)
            {
                Files.move(temporaryJar, stagedJar, StandardCopyOption.REPLACE_EXISTING);
            }
            stagedVersion = version;
            logger.info("Hexalon {} is staged at {}; it will take effect after restart.", version, stagedJar);
        }
        finally
        {
            Files.deleteIfExists(temporaryJar);
        }
    }

    /** The configured URL first, then the built-in website and GitHub fallbacks. */
    private Set<URI> sources()
    {
        Set<URI> sources = new LinkedHashSet<>();
        String configured = config.settings().updater().jarUrl();
        if (!configured.isBlank())
        {
            try
            {
                sources.add(URI.create(configured));
            }
            catch (IllegalArgumentException error)
            {
                logger.warn("Invalid updater.jar-url '{}'; using the built-in sources.", configured);
            }
        }
        sources.add(WEBSITE_JAR_URI);
        sources.add(GITHUB_JAR_URI);
        return sources;
    }

    /**
     * Downloads the JAR and its {@code .sig} from one source and verifies them. Anything that is
     * missing, oversized, unsigned or fails verification is rejected and the next source is tried.
     */
    private boolean fetchVerifiedJar(URI source, String version, Path destination) throws InterruptedException
    {
        URI signatureUri = UpdateVerifier.signatureUri(source);
        try
        {
            if (!download(source, destination))
                return false;

            byte[] signature = fetchBytes(signatureUri, UpdateVerifier.MAX_SIGNATURE_BYTES);
            if (signature == null)
            {
                logger.warn("No signature at {}; refusing the unsigned update from {}.", signatureUri, source);
                return false;
            }

            verifier.verify(destination, signature, version);
            return true;
        }
        catch (UpdateVerifier.VerificationException error)
        {
            logger.error("Rejected Hexalon update from {}: {}", source, error.getMessage());
            return false;
        }
        catch (IOException error)
        {
            logger.warn("Could not download Hexalon update from {}: {}", source, error.getMessage());
            return false;
        }
    }

    /** @return false if the server did not answer HTTP 200 */
    private boolean download(URI source, Path destination) throws IOException, InterruptedException
    {
        HttpRequest request = HttpRequest.newBuilder(source).timeout(Duration.ofSeconds(60)).GET().build();
        HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body())
        {
            if (response.statusCode() != 200)
            {
                logger.warn("Update source {} returned HTTP {}; trying the next source.", source, response.statusCode());
                return false;
            }
            copyBounded(body, destination);
            return true;
        }
    }

    /** @return the response body, or {@code null} if the server did not answer HTTP 200 */
    private byte[] fetchBytes(URI uri, long maxBytes) throws IOException, InterruptedException
    {
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15)).GET().build();
        HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body())
        {
            if (response.statusCode() != 200)
                return null;
            byte[] data = body.readNBytes((int) maxBytes + 1);
            if (data.length > maxBytes)
                throw new IOException(uri + " is larger than " + maxBytes + " bytes");
            return data;
        }
    }

    /** Copies at most {@link #MAX_JAR_BYTES} so a hostile or broken server cannot fill the disk. */
    private static void copyBounded(InputStream in, Path destination) throws IOException
    {
        byte[] buffer = new byte[64 * 1024];
        long total = 0;
        try (OutputStream out = Files.newOutputStream(destination,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE))
        {
            int read;
            while ((read = in.read(buffer)) != -1)
            {
                total += read;
                if (total > MAX_JAR_BYTES)
                    throw new IOException("the download is larger than " + MAX_JAR_BYTES + " bytes");
                out.write(buffer, 0, read);
            }
        }
    }
}
