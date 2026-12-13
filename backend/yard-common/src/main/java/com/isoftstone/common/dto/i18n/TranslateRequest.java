package com.isoftstone.common.dto.i18n;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TranslateRequest {

    @NotBlank
    @Size(max = 1000)
    private String text;

    @NotBlank
    @Size(max = 16)
    private String targetLang;

    @Size(max = 16)
    private String sourceLang;
}
