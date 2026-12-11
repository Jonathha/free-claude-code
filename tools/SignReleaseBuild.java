import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.Signature;
import java.util.Arrays;
import java.util.Base64;

/** Signs build metadata for FCC Releases without exporting the APK private key. */
class SignReleaseBuild {
    public static void main(String[] args) throws Exception {
        if (args.length != 3) throw new IllegalArgumentException("Keystore, metadata and proof are required.");
        byte[] payload = Files.readAllBytes(Path.of(args[1]));
        if (payload.length == 0 || payload.length > 1400) throw new IllegalArgumentException("Invalid build metadata.");
        char[] storePassword = System.getenv("STORE_PASSWORD").toCharArray();
        char[] keyPassword = System.getenv("KEY_PASSWORD").toCharArray();
        try {
            KeyStore store = KeyStore.getInstance(new File(args[0]), storePassword);
            PrivateKey key = (PrivateKey) store.getKey("upload", keyPassword);
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(key);
            signature.update("FCC-build-v1\n".getBytes(StandardCharsets.UTF_8));
            signature.update(payload);
            Base64.Encoder base64 = Base64.getUrlEncoder().withoutPadding();
            Files.writeString(Path.of(args[2]), "{\"payload\":\"" + base64.encodeToString(payload)
                + "\",\"signature\":\"" + base64.encodeToString(signature.sign()) + "\"}\n", StandardCharsets.UTF_8);
        } finally {
            Arrays.fill(storePassword, '\0');
            Arrays.fill(keyPassword, '\0');
        }
    }
}
