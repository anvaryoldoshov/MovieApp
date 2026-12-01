package com.example.movieapp.exception;

public class SubscriptionPlanInUseException extends AppException {
    @Override
    public ErrorCode errorCode() {
        return ErrorCode.SUBSCRIPTION_PLAN_IN_USE;
    }
}
