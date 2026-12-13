package com.isoftstone.common.dto.i18n;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One message template rendered for a language. When the requested language
 * has no row, the English template is returned with fallback=true.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class I18nMessageView {

    private String code;
    private String lang;
    private String template;
    private boolean fallback;
}
