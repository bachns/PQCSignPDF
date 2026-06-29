package org.vgca.qsignpdf.model;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.Calendar;

@Getter
@Setter
@Builder
public class SignatureInfo {
    private int index;
    private String name;
    private int pageNumber;
    private float[] region; // [x, y, width, height]
    private Calendar signDate;
    private String location;
    private String reason;
    private String contactInfo;
    private String filter;
    private String subFilter;
    private VerificationResult verificationResult;
}