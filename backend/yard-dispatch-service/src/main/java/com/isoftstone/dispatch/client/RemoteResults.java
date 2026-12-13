package com.isoftstone.dispatch.client;

import com.isoftstone.common.api.Result;
import com.isoftstone.common.api.ResultCode;
import com.isoftstone.common.exception.BizException;

public final class RemoteResults {

    private RemoteResults() {
    }

    public static <T> T unwrap(Result<T> result, String service) {
        if (result == null) {
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE.getCode(),
                    service + " returned an empty response");
        }
        if (!result.isSuccess()) {
            throw new BizException(result.getCode(), service + ": " + result.getMessage());
        }
        return result.getData();
    }

    public static <T> Result<T> require(Result<T> result, String service) {
        unwrap(result, service);
        return result;
    }
}
