package com.zari.common.exception;

import org.springframework.http.HttpStatus;

public interface ErrorCode {

    int getErrNo();

    HttpStatus getStatus();

    String getMessage();
}
