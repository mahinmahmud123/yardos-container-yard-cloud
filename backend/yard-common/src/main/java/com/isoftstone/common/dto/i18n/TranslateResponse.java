package com.isoftstone.common.dto.i18n;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TranslateResponse {

    private String original;
    private String translation;
    private String targetLang;
    private String sourceLang;
    private boolean translated;
    private boolean cached;
    private String mode;
    private long elapsedMs;
    private int instancePort;
}
