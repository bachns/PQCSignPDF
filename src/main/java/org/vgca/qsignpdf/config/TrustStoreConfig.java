package org.vgca.qsignpdf.config;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.cert.CertificateException;

@Slf4j
public class TrustStoreConfig {

    private static final String DEFAULT_TRUSTSTORE_PATH = "/statics/trusted.ks";
    private static final String DEFAULT_TRUSTSTORE_PASSWORD = "changeit";

    @Getter
    private final KeyStore trustStore;
    private static TrustStoreConfig instance;

    private TrustStoreConfig() throws KeyStoreException {
        AppConfig config = ConfigService.getInstance().getAppConfig();
        String path = config.getTrustStorePath();
        String password = config.getTrustStorePassword();

        if (path == null || path.isEmpty()) {
            path = DEFAULT_TRUSTSTORE_PATH;
        }
        if (password == null || password.isEmpty()) {
            password = DEFAULT_TRUSTSTORE_PASSWORD;
        }

        try (InputStream is = getInputStream(path)) {
            if (is == null) {
                throw new KeyStoreException("Trust store not found: " + path);
            }
            trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
            trustStore.load(is, password.toCharArray());
        } catch (IOException | NoSuchAlgorithmException | CertificateException | KeyStoreException e) {
            log.error("Failed to load trust store from {}", path, e);
            throw new KeyStoreException("Failed to load trust store", e);
        }
    }

    private InputStream getInputStream(String path) throws IOException {
        if (path.startsWith("/")) {
            InputStream is = getClass().getResourceAsStream(path);
            if (is == null) {
                is = Thread.currentThread().getContextClassLoader().getResourceAsStream(path);
            }
            return is;
        } else {
            return Files.newInputStream(Paths.get(path));
        }
    }

    public static synchronized TrustStoreConfig getInstance() throws KeyStoreException {
        if (instance == null) {
            instance = new TrustStoreConfig();
        }
        return instance;
    }

}