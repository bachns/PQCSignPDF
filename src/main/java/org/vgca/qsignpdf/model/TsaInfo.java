package org.vgca.qsignpdf.model;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

@Getter
@Builder
public class TsaInfo {
    private String serialNumber;
    private Instant genTime;
    private String messageImprintAlgorithm;
    private String policy;
    private CertificateInfo tsaCertInfo;
}
