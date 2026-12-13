package com.isoftstone.notification.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.i18n.I18nMessageView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "yard-i18n-service")
public interface I18nClient {

    @GetMapping("/api/i18n/messages")
    Result<List<I18nMessageView>> messages(@RequestParam("lang") String lang,
                                           @RequestParam("codes") String codes);
}
