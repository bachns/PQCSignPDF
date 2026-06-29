package org.vgca.qsignpdf.config;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.InvalidAlgorithmParameterException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.cert.*;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

@Slf4j
public class IntermediateCertStoreConfig {
    private static final String DEFAULT_INTERMEDIATE_CERT_STORE_PATH = "/statics/intermediate.ks";
    private static final String DEFAULT_INTERMEDIATE_CERT_STORE_PASSWORD = "changeit";

    @Getter
    private final CertStore certStore;

    private static IntermediateCertStoreConfig instance;

    private IntermediateCertStoreConfig() throws KeyStoreException {
        AppConfig config = ConfigService.getInstance().getAppConfig();
        String path = config.getIntermediateCertStorePath();
        String password = config.getIntermediateCertStorePassword();

        if (path == null || path.isEmpty()) {
            path = DEFAULT_INTERMEDIATE_CERT_STORE_PATH;
        }
        if (password == null || password.isEmpty()) {
            password = DEFAULT_INTERMEDIATE_CERT_STORE_PASSWORD;
        }

        List<X509Certificate> certificateList = new ArrayList<>();
        try (InputStream is = getInputStream(path)) {
            if (is == null) {
                throw new KeyStoreException("Intermediate cert store not found: " + path);
            }
            KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
            ks.load(is, password.toCharArray());
            Enumeration<String> aliases = ks.aliases();
            while (aliases.hasMoreElements()) {
                String alias = aliases.nextElement();
                Certificate cert = ks.getCertificate(alias);
                if (cert instanceof X509Certificate x509Cert) {
                    certificateList.add(x509Cert);
                }
            }
            CollectionCertStoreParameters ccsp = new CollectionCertStoreParameters(certificateList);
            certStore = CertStore.getInstance("Collection", ccsp);
        } catch (IOException | NoSuchAlgorithmException | CertificateException | KeyStoreException
                | InvalidAlgorithmParameterException e) {
            log.error("Failed to load intermediate certificate store from {}", path, e);
            throw new KeyStoreException("Failed to load intermediate certificate store", e);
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

    public static synchronized IntermediateCertStoreConfig getInstance() throws KeyStoreException {
        if (instance == null) {
            instance = new IntermediateCertStoreConfig();
        }
        return instance;
    }
}
