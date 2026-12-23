package com.lovable.builder.billing.gateway;

import com.lovable.builder.billing.entity.Plan;
import com.lovable.builder.user.entity.User;

public interface BillingGatewayPort {
    String createCheckoutUrl(User user, Plan plan);

    String createPortalUrl(User user, String stripeCustomerId);

    boolean verifyWebhookSignature(String payload, String signatureHeader);
}
