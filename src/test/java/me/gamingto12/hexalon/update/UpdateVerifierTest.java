package me.gamingto12.hexalon.update;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import org.junit.jupiter.api.Test;

class UpdateVerifierTest
{
    private static KeyPair newKeyPair() throws Exception
    {
        return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    }

    private static UpdateVerifier verifierFor(KeyPair pair)
    {
        return UpdateVerifier.fromBase64(Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
    }

    private static Path jarWithVersion(String descriptorVersionLine) throws IOException
    {
        Path jar = Files.createTempFile("hexalon-test-", ".jar");
        jar.toFile().deleteOnExit();
        try (OutputStream out = Files.newOutputStream(jar); JarOutputStream jos = new JarOutputStream(out))
        {
            jos.putNextEntry(new JarEntry("paper-plugin.yml"));
            jos.write(("name: Hexalon\n" + descriptorVersionLine + "\nmain: x.Y\n").getBytes(StandardCharsets.UTF_8));
            jos.closeEntry();
        }
        return jar;
    }

    private static byte[] sign(KeyPair pair, Path jar) throws Exception
    {
        Signature signature = Signature.getInstance("Ed25519");
        signature.initSign(pair.getPrivate());
        signature.update(Files.readAllBytes(jar));
        return (Base64.getEncoder().encodeToString(signature.sign()) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void acceptsGenuineSignedRelease() throws Exception
    {
        KeyPair pair = newKeyPair();
        Path jar = jarWithVersion("version: 1.3.0");
        verifierFor(pair).verify(jar, sign(pair, jar), "1.3.0");
    }

    @Test
    void rejectsJarModifiedAfterSigning() throws Exception
    {
        KeyPair pair = newKeyPair();
        Path signed = jarWithVersion("version: 1.3.0");
        byte[] signature = sign(pair, signed);

        Path tampered = jarWithVersion("version: 1.3.0\nauthors: evil");
        assertThrows(UpdateVerifier.VerificationException.class,
                () -> verifierFor(pair).verify(tampered, signature, "1.3.0"));
    }

    @Test
    void rejectsSignatureFromAnotherKey() throws Exception
    {
        KeyPair trusted = newKeyPair();
        KeyPair attacker = newKeyPair();
        Path jar = jarWithVersion("version: 1.3.0");
        assertThrows(UpdateVerifier.VerificationException.class,
                () -> verifierFor(trusted).verify(jar, sign(attacker, jar), "1.3.0"));
    }

    @Test
    void rejectsReplayOfOlderSignedReleaseAdvertisedAsNewer() throws Exception
    {
        KeyPair pair = newKeyPair();
        Path oldRelease = jarWithVersion("version: '1.1.0'");
        byte[] signature = sign(pair, oldRelease); // genuine signature, but for 1.1.0
        UpdateVerifier.VerificationException error = assertThrows(UpdateVerifier.VerificationException.class,
                () -> verifierFor(pair).verify(oldRelease, signature, "9.9.9"));
        assertTrue(error.getMessage().contains("1.1.0"));
    }

    @Test
    void rejectsGarbageSignatures() throws Exception
    {
        KeyPair pair = newKeyPair();
        Path jar = jarWithVersion("version: 1.3.0");
        UpdateVerifier verifier = verifierFor(pair);
        assertThrows(UpdateVerifier.VerificationException.class,
                () -> verifier.verify(jar, "not base64 !!!".getBytes(StandardCharsets.UTF_8), "1.3.0"));
        assertThrows(UpdateVerifier.VerificationException.class,
                () -> verifier.verify(jar, Base64.getEncoder().encode(new byte[10]), "1.3.0"));
        assertThrows(UpdateVerifier.VerificationException.class,
                () -> verifier.verify(jar, new byte[0], "1.3.0"));
    }

    @Test
    void unconfiguredVerifierRejectsEverything() throws Exception
    {
        KeyPair pair = newKeyPair();
        Path jar = jarWithVersion("version: 1.3.0");
        UpdateVerifier verifier = UpdateVerifier.unconfigured();
        assertFalse(verifier.isConfigured());
        assertThrows(UpdateVerifier.VerificationException.class,
                () -> verifier.verify(jar, sign(pair, jar), "1.3.0"));
    }

    @Test
    void bundledKeyResourceIsEitherThePlaceholderOrAValidKey()
    {
        // Fails the build if someone commits a malformed key into update-public-key.txt.
        assertDoesNotThrow(UpdateVerifier::loadBundled);
    }

    @Test
    void rejectsMalformedPublicKey()
    {
        assertThrows(IllegalArgumentException.class, () -> UpdateVerifier.fromBase64("%%%"));
        assertThrows(IllegalArgumentException.class, () -> UpdateVerifier.fromBase64("AAAA"));
    }

    @Test
    void readsVersionWithAndWithoutQuotes() throws Exception
    {
        assertEquals("1.2.3", UpdateVerifier.readPluginVersion(jarWithVersion("version: 1.2.3")));
        assertEquals("1.2.3", UpdateVerifier.readPluginVersion(jarWithVersion("version: '1.2.3'")));
        assertEquals("1.2.3", UpdateVerifier.readPluginVersion(jarWithVersion("version: \"1.2.3\"")));
    }

    @Test
    void rejectsJarWithoutDescriptorOrVersion() throws Exception
    {
        Path noVersion = jarWithVersion("description: none");
        assertThrows(UpdateVerifier.VerificationException.class, () -> UpdateVerifier.readPluginVersion(noVersion));

        Path notAJar = Files.createTempFile("hexalon-test-", ".jar");
        notAJar.toFile().deleteOnExit();
        Files.writeString(notAJar, "<html>404</html>");
        assertThrows(UpdateVerifier.VerificationException.class, () -> UpdateVerifier.readPluginVersion(notAJar));
    }

    @Test
    void signatureLivesNextToTheJar()
    {
        assertEquals(URI.create("https://gamingto12.me/Hexalon.jar.sig"),
                UpdateVerifier.signatureUri(URI.create("https://gamingto12.me/Hexalon.jar")));
        assertEquals(URI.create("https://example.com/dl/Hexalon.jar.sig?token=abc"),
                UpdateVerifier.signatureUri(URI.create("https://example.com/dl/Hexalon.jar?token=abc")));
    }
}
