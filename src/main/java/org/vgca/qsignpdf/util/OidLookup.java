package org.vgca.qsignpdf.util;

import org.vgca.qsignpdf.service.BCProviderLoader;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

import java.security.Provider;
import java.security.Security;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OidLookup {

    private static OidLookup instance;
    private final Provider provider;
    private final List<String> types;
    private final Map<String, String> oids;

    private OidLookup() {
        BCProviderLoader.load();
        provider = Security.getProvider(BouncyCastleProvider.PROVIDER_NAME);
        types = List.of("Signature", "MessageDigest", "Cipher", "Mac", "KeyAgreement");
        oids = new HashMap<>();
        oids.put("2.16.840.1.101.3.4.2.12", "SHAKE-256");
        oids.put("2.16.840.1.101.3.4.2.11", "SHAKE-128");
        oids.put("2.16.840.1.101.3.4.2.10", "SHA3-512");
        oids.put("2.16.840.1.101.3.4.2.9", "SHA3-384");
        oids.put("2.16.840.1.101.3.4.2.8", "SHA3-256");
        oids.put("2.16.840.1.101.3.4.2.7", "SHA3-224");
    }

    public static synchronized OidLookup getInstance() {
        if (instance == null) {
            instance = new OidLookup();
        }
        return instance;
    }

    public OidInfo getName(String oid) {
        if (oid == null || oid.isEmpty()) {
            return null;
        }
        for (String type : types) {
            Provider.Service service = provider.getService(type, oid);
            if (service != null) {
                String name = service.getAlgorithm();
                if (name.equals(oid)) {
                    name = oids.getOrDefault(oid, service.getClassName());
                }
                return new OidInfo(type, name, oid);
            }
        }
        return new OidInfo("Unknown", "Unknown", oid);
    }

    public record OidInfo(String type, String name, String oid) {
    }
}
