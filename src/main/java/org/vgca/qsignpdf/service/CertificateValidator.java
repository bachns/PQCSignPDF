package org.vgca.qsignpdf.service;

import lombok.extern.slf4j.Slf4j;
import org.vgca.qsignpdf.config.IntermediateCertStoreConfig;
import org.vgca.qsignpdf.config.TrustStoreConfig;

import java.security.KeyStore;
import java.security.cert.*;

@Slf4j
public class CertificateValidator {

    public boolean verifyCertificateChain(X509Certificate cert) {
        try {
            org.vgca.qsignpdf.config.AppConfig config = org.vgca.qsignpdf.config.ConfigService.getInstance().getAppConfig();
            KeyStore trustStore = TrustStoreConfig.getInstance().getTrustStore();
            PKIXBuilderParameters parameters = new PKIXBuilderParameters(trustStore, new X509CertSelector());
            parameters.addCertStore(IntermediateCertStoreConfig.getInstance().getCertStore());
            
            boolean revocationEnabled = false;
            if (config != null) {
                revocationEnabled = config.isOcspEnabled() || config.isCrlEnabled();
            }
            parameters.setRevocationEnabled(revocationEnabled);

            if (revocationEnabled) {
                java.security.Security.setProperty("ocsp.enable", String.valueOf(config.isOcspEnabled()));
                System.setProperty("com.sun.security.enableCRLDP", String.valueOf(config.isCrlEnabled()));
            }

            X509CertSelector targetConstraints = new X509CertSelector();
            targetConstraints.setCertificate(cert);
            parameters.setTargetCertConstraints(targetConstraints);

            CertPathBuilder builder = CertPathBuilder.getInstance("PKIX");
            builder.build(parameters);
            return true;
        } catch (Exception e) {
            log.info("Certificate chain validation failed", e);
            return false;
        }
    }
}