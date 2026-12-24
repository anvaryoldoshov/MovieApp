package com.example.movieapp.exception;

public class WalletException extends AppException {

    private final ErrorCode errorCode;

    public WalletException(ErrorCode errorCode) {
        this.errorCode = errorCode;
    }

    @Override
    public ErrorCode errorCode() {
        return errorCode;
    }
}
