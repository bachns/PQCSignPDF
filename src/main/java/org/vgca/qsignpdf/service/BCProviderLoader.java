package org.vgca.qsignpdf.service;

import org.bouncycastle.jce.provider.BouncyCastleProvider;

import java.security.Security;

public class BCProviderLoader {

    private BCProviderLoader() {
        throw new UnsupportedOperationException("Utility class");
    }

    private static volatile boolean isLoaded = false;

    public static void load() {
        if (isLoaded) {
            return;
        }
        synchronized (BCProviderLoader.class) {
            if (!isLoaded) {
                if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
                    Security.addProvider(new BouncyCastleProvider());
                }
                isLoaded = true;
            }
        }
    }
}
