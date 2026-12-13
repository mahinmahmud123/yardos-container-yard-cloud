package com.isoftstone.customs.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.api.ResultCode;
import com.isoftstone.common.dto.container.ContainerView;
import com.isoftstone.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ContainerLookup {

    private final ContainerLookupClient client;

    public ContainerView require(String containerNo) {
        Result<ContainerView> result = client.get(containerNo);
        if (result == null) {
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE.getCode(),
                    "yard-container-service returned an empty response");
        }
        if (!result.isSuccess()) {
            throw new BizException(result.getCode(), "yard-container-service: " + result.getMessage());
        }
        return result.getData();
    }
}
