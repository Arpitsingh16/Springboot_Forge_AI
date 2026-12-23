package com.lovable.builder.billing.service;

import com.lovable.builder.billing.dto.CheckoutRequest;
import com.lovable.builder.billing.dto.CheckoutResponse;
import com.lovable.builder.billing.dto.PortalResponse;
import com.lovable.builder.billing.dto.SubscriptionResponse;

public interface SubscriptionService {
    SubscriptionResponse getCurrentSubscription();

    CheckoutResponse createCheckoutSessionUrl(CheckoutRequest request);

    PortalResponse openCustomerPortal();

    void handleWebhook(String payload, String signatureHeader);
}
