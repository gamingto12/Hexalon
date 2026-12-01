import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

/**
 * Release signing helper for Hexalon's update checker. Run with a plain JDK, no build needed:
 *
 *   java tools/UpdateKeys.java keygen
 *       Prints a new Ed25519 key pair. Put the PUBLIC key in src/main/resources/update-public-key.txt
 *       and the PRIVATE key in the GitHub Actions secret UPDATE_SIGNING_KEY. Nothing is written to disk.
 *
 *   UPDATE_SIGNING_KEY=<private key> java tools/UpdateKeys.java sign <jar> <signature-file>
 *       Signs the exact bytes of the jar. CI runs this on release.
 */
public final class UpdateKeys
{
    public static void main(String[] args) throws Exception
    {
        if (args.length == 1 && args[0].equals("keygen"))
        {
            KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            System.out.println("PUBLIC key  -> src/main/resources/update-public-key.txt (safe to commit):");
            System.out.println(Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
            System.out.println();
            System.out.println("PRIVATE key -> GitHub secret UPDATE_SIGNING_KEY (never commit, never share):");
            System.out.println(Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded()));
        }
        else if (args.length == 3 && args[0].equals("sign"))
        {
            String encoded = System.getenv("UPDATE_SIGNING_KEY");
            if (encoded == null || encoded.isBlank())
                fail("UPDATE_SIGNING_KEY is not set");

            PrivateKey key = KeyFactory.getInstance("Ed25519")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getMimeDecoder().decode(encoded.trim())));
            Signature signature = Signature.getInstance("Ed25519");
            signature.initSign(key);
            signature.update(Files.readAllBytes(Path.of(args[1])));
            Files.writeString(Path.of(args[2]), Base64.getEncoder().encodeToString(signature.sign()) + "\n");
            System.out.println("Signed " + args[1] + " -> " + args[2]);
        }
        else
        {
            fail("usage: java tools/UpdateKeys.java keygen | sign <jar> <signature-file>");
        }
    }

    private static void fail(String message)
    {
        System.err.println(message);
        System.exit(2);
    }
}
