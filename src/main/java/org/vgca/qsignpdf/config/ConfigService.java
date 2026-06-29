package org.vgca.qsignpdf.config;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.vgca.qsignpdf.model.SigningMode;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

@Slf4j
public class ConfigService {

    private static final String APP_DIR = ".qsignpdf";
    private static final String CONFIG_FILE = "application.properties";

    @Getter
    private final AppConfig appConfig;
    private final Path configPath;

    private ConfigService() {
        String userHome = System.getProperty("user.home");
        this.configPath = Paths.get(userHome, APP_DIR, CONFIG_FILE);
        this.appConfig = new AppConfig();
        loadConfig();
    }

    private static class ConfigServiceHelper {
        private static final ConfigService INSTANCE = new ConfigService();
    }

    public static ConfigService getInstance() {
        return ConfigServiceHelper.INSTANCE;
    }

    public void updateConfig(AppConfig newConfig) {
        // Update in-memory config
        this.appConfig.setImagePath(newConfig.getImagePath());
        this.appConfig.setKeyStorePath(newConfig.getKeyStorePath());
        this.appConfig.setKeyStorePassword(newConfig.getKeyStorePassword());
        this.appConfig.setTrustStorePath(newConfig.getTrustStorePath());
        this.appConfig.setTrustStorePassword(newConfig.getTrustStorePassword());
        this.appConfig.setIntermediateCertStorePath(newConfig.getIntermediateCertStorePath());
        this.appConfig.setIntermediateCertStorePassword(newConfig.getIntermediateCertStorePassword());
        this.appConfig.setTsaUrl(newConfig.getTsaUrl());
        this.appConfig.setTsaEnabled(newConfig.isTsaEnabled());
        this.appConfig.setVerifyTsa(newConfig.isVerifyTsa());
        this.appConfig.setSigningMode(newConfig.getSigningMode() != null
                ? newConfig.getSigningMode() : SigningMode.PQC_ONLY);
        this.appConfig.setPqcAlias(newConfig.getPqcAlias());
        this.appConfig.setTraditionalAlias(newConfig.getTraditionalAlias());

        // Persist to file
        saveToDisk();
    }

    private void saveToDisk() {
        Properties props = getProperties();
        try {
            Files.createDirectories(configPath.getParent());
            try (OutputStream output = Files.newOutputStream(configPath)) {
                props.store(output, "qSignPDF Configuration");
                log.info("Configuration saved successfully to {}", configPath);
            }
        } catch (IOException e) {
            log.error("Failed to save configuration to {}", configPath, e);
        }
    }

    private Properties getProperties() {
        Properties props = new Properties();
        if (appConfig.getImagePath() != null)
            props.setProperty("image.path", appConfig.getImagePath());
        if (appConfig.getKeyStorePath() != null)
            props.setProperty("keystore.path", appConfig.getKeyStorePath());
        if (appConfig.getKeyStorePassword() != null)
            props.setProperty("keystore.password", appConfig.getKeyStorePassword());
        if (appConfig.getTrustStorePath() != null)
            props.setProperty("truststore.path", appConfig.getTrustStorePath());
        if (appConfig.getTrustStorePassword() != null)
            props.setProperty("truststore.password", appConfig.getTrustStorePassword());
        if (appConfig.getIntermediateCertStorePath() != null)
            props.setProperty("intermediate.certstore.path", appConfig.getIntermediateCertStorePath());
        if (appConfig.getIntermediateCertStorePassword() != null)
            props.setProperty("intermediate.certstore.password", appConfig.getIntermediateCertStorePassword());
        if (appConfig.getTsaUrl() != null)
            props.setProperty("tsa.url", appConfig.getTsaUrl());
        props.setProperty("tsa.enabled", String.valueOf(appConfig.isTsaEnabled()));
        props.setProperty("tsa.verify", String.valueOf(appConfig.isVerifyTsa()));
        if (appConfig.getSigningMode() != null)
            props.setProperty("signing.mode", appConfig.getSigningMode().name());
        if (appConfig.getPqcAlias() != null)
            props.setProperty("signing.pqc.alias", appConfig.getPqcAlias());
        if (appConfig.getTraditionalAlias() != null)
            props.setProperty("signing.traditional.alias", appConfig.getTraditionalAlias());
        return props;
    }

    private void loadConfig() {
        if (!Files.exists(configPath)) {
            log.info("No configuration file found at {}, using defaults.", configPath);
            return;
        }

        try (InputStream input = Files.newInputStream(configPath)) {
            Properties props = new Properties();
            props.load(input);
            appConfig.setImagePath(props.getProperty("image.path", ""));
            appConfig.setKeyStorePath(props.getProperty("keystore.path", ""));
            appConfig.setKeyStorePassword(props.getProperty("keystore.password", ""));
            appConfig.setTrustStorePath(props.getProperty("truststore.path", ""));
            appConfig.setTrustStorePassword(props.getProperty("truststore.password", ""));
            appConfig.setIntermediateCertStorePath(props.getProperty("intermediate.certstore.path", ""));
            appConfig.setIntermediateCertStorePassword(props.getProperty("intermediate.certstore.password", ""));
            appConfig.setTsaUrl(props.getProperty("tsa.url", "http://tsa.ca.gov.vn"));
            appConfig.setTsaEnabled(Boolean.parseBoolean(props.getProperty("tsa.enabled", "false")));
            appConfig.setVerifyTsa(Boolean.parseBoolean(props.getProperty("tsa.verify", "true")));
            String signingModeStr = props.getProperty("signing.mode", SigningMode.PQC_ONLY.name());
            try {
                appConfig.setSigningMode(SigningMode.valueOf(signingModeStr));
            } catch (IllegalArgumentException e) {
                appConfig.setSigningMode(SigningMode.PQC_ONLY);
            }
            appConfig.setPqcAlias(props.getProperty("signing.pqc.alias", "ml-dsa"));
            appConfig.setTraditionalAlias(props.getProperty("signing.traditional.alias", "ecc"));

        } catch (IOException e) {
            log.error("Failed to load configuration", e);
        }
    }
}