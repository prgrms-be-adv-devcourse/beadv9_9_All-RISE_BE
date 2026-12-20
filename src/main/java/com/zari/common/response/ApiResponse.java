package com.zari.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(int errNo, String errMsg, T data) {

    private static final int SUCCESS = 0;

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(SUCCESS, null, data);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(SUCCESS, null, null);
    }

    public static ApiResponse<Void> fail(int errNo, String errMsg) {
        return new ApiResponse<>(errNo, errMsg, null);
    }
}
