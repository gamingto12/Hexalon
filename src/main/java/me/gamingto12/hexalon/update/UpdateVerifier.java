package me.gamingto12.hexalon.update;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decides whether a downloaded JAR may be installed.
 *
 * <p>Releases are signed in CI with an Ed25519 private key that never leaves GitHub. This class
 * holds only the matching public key, so a compromised download host cannot produce an update that
 * passes. Two things are checked:
 * <ol>
 *   <li>the signature over the exact bytes of the JAR, and</li>
 *   <li>that the version inside the signed JAR is the version that was advertised, so an older
 *       signed JAR cannot be replayed under a newer version number.</li>
 * </ol>
 */
public final class UpdateVerifier
{
    /** Classpath resource holding the Base64 X.509 public key, or the placeholder below. */
    public static final String KEY_RESOURCE = "/update-public-key.txt";
    public static final String KEY_PLACEHOLDER = "REPLACE_WITH_PUBLIC_KEY";
    public static final long MAX_SIGNATURE_BYTES = 4096;

    private static final long MAX_DESCRIPTOR_BYTES = 64 * 1024;
    private static final Pattern PLUGIN_VERSION = Pattern.compile(
            "^version:\\s*['\"]?([0-9A-Za-z.+_-]+)['\"]?\\s*$", Pattern.MULTILINE);

    /** The update was rejected; the message says why and is safe to log. */
    public static final class VerificationException extends Exception
    {
        public VerificationException(String message)
        {
            super(message);
        }

        public VerificationException(String message, Throwable cause)
        {
            super(message, cause);
        }
    }

    private final PublicKey publicKey; // null when no key is configured

    private UpdateVerifier(PublicKey publicKey)
    {
        this.publicKey = publicKey;
    }

    /** A verifier that rejects everything, used until a signing key has been configured. */
    public static UpdateVerifier unconfigured()
    {
        return new UpdateVerifier(null);
    }

    /**
     * @param base64X509 an Ed25519 public key in X.509 form, Base64-encoded
     * @throws IllegalArgumentException if the key cannot be parsed
     */
    public static UpdateVerifier fromBase64(String base64X509)
    {
        try
        {
            byte[] encoded = Base64.getMimeDecoder().decode(base64X509.trim());
            PublicKey key = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(encoded));
            return new UpdateVerifier(key);
        }
        catch (GeneralSecurityException | IllegalArgumentException error)
        {
            throw new IllegalArgumentException("not a valid Ed25519 public key: " + error.getMessage(), error);
        }
    }

    /**
     * Loads the key bundled in the plugin JAR.
     *
     * @return a configured verifier, or {@link #unconfigured()} if the key is blank or the placeholder
     * @throws IllegalArgumentException if a key is present but malformed
     */
    public static UpdateVerifier loadBundled()
    {
        try (InputStream in = UpdateVerifier.class.getResourceAsStream(KEY_RESOURCE))
        {
            if (in == null)
                return unconfigured();
            String text = new String(in.readNBytes(8192), StandardCharsets.UTF_8).trim();
            if (text.isEmpty() || text.equals(KEY_PLACEHOLDER))
                return unconfigured();
            return fromBase64(text);
        }
        catch (IOException error)
        {
            throw new IllegalArgumentException("could not read " + KEY_RESOURCE + ": " + error.getMessage(), error);
        }
    }

    public boolean isConfigured()
    {
        return publicKey != null;
    }

    /**
     * Verifies a downloaded plugin JAR.
     *
     * @param signature       the contents of the {@code .sig} file (Base64 text)
     * @param expectedVersion the version the update server advertised
     * @throws VerificationException if the JAR must not be installed
     */
    public void verify(Path jar, byte[] signature, String expectedVersion) throws VerificationException
    {
        if (publicKey == null)
            throw new VerificationException("no update signing key is configured in this build");

        byte[] rawSignature;
        try
        {
            rawSignature = Base64.getMimeDecoder().decode(new String(signature, StandardCharsets.UTF_8).trim());
        }
        catch (IllegalArgumentException error)
        {
            throw new VerificationException("the signature file is not valid Base64", error);
        }

        try
        {
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(publicKey);
            verifier.update(Files.readAllBytes(jar));
            if (!verifier.verify(rawSignature))
                throw new VerificationException("the signature does not match the downloaded JAR");
        }
        catch (GeneralSecurityException | IOException error)
        {
            throw new VerificationException("the signature could not be checked: " + error.getMessage(), error);
        }

        String actualVersion = readPluginVersion(jar);
        if (!actualVersion.equals(expectedVersion))
            throw new VerificationException("the JAR is version " + actualVersion
                    + " but " + expectedVersion + " was advertised");
    }

    /** Reads {@code version} from the {@code paper-plugin.yml} inside a plugin JAR. */
    static String readPluginVersion(Path jar) throws VerificationException
    {
        try (JarFile file = new JarFile(jar.toFile()))
        {
            JarEntry entry = file.getJarEntry("paper-plugin.yml");
            if (entry == null)
                throw new VerificationException("the JAR contains no paper-plugin.yml");

            byte[] descriptor;
            try (InputStream in = file.getInputStream(entry))
            {
                descriptor = in.readNBytes((int) MAX_DESCRIPTOR_BYTES + 1);
            }
            if (descriptor.length > MAX_DESCRIPTOR_BYTES)
                throw new VerificationException("paper-plugin.yml is unreasonably large");

            Matcher matcher = PLUGIN_VERSION.matcher(new String(descriptor, StandardCharsets.UTF_8));
            if (!matcher.find())
                throw new VerificationException("paper-plugin.yml has no version");
            return matcher.group(1);
        }
        catch (IOException error)
        {
            throw new VerificationException("the file is not a readable JAR: " + error.getMessage(), error);
        }
    }

    /** Where the signature for {@code jar} is expected: the same URL with {@code .sig} appended to the path. */
    public static URI signatureUri(URI jar)
    {
        try
        {
            return new URI(jar.getScheme(), jar.getAuthority(), jar.getPath() + ".sig",
                    jar.getQuery(), jar.getFragment());
        }
        catch (URISyntaxException error)
        {
            return URI.create(jar + ".sig");
        }
    }
}
