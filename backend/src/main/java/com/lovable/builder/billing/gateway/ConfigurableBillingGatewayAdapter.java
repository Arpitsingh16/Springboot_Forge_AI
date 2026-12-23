package com.lovable.builder.billing.gateway;

import com.lovable.builder.billing.entity.Plan;
import com.lovable.builder.common.error.BadRequestException;
import com.lovable.builder.config.AppProperties;
import com.lovable.builder.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class ConfigurableBillingGatewayAdapter implements BillingGatewayPort {

    private final AppProperties appProperties;

    @Override
    public String createCheckoutUrl(User user, Plan plan) {
        if ("mock".equalsIgnoreCase(appProperties.getBilling().getProvider())) {
            log.info("Creating mock checkout session for userId={} plan={}", user.getId(), plan.getName());
            return appProperties.getBilling().getSuccessUrl()
                    + "&mockSessionId=" + UUID.randomUUID()
                    + "&planId=" + plan.getId();
        }
        String secretKey = appProperties.getBilling().getStripeSecretKey();
        if (secretKey == null || secretKey.isBlank()) {
            throw new BadRequestException("Stripe billing is not configured. Set STRIPE_SECRET_KEY or use BILLING_PROVIDER=mock.");
        }
        throw new BadRequestException("Live Stripe SDK integration requires adding com.stripe:stripe-java and valid Stripe price IDs.");
    }

    @Override
    public String createPortalUrl(User user, String stripeCustomerId) {
        if ("mock".equalsIgnoreCase(appProperties.getBilling().getProvider())) {
            return appProperties.getBilling().getPortalReturnUrl() + "?mockPortal=true";
        }
        String secretKey = appProperties.getBilling().getStripeSecretKey();
        if (secretKey == null || secretKey.isBlank()) {
            throw new BadRequestException("Stripe billing is not configured. Set STRIPE_SECRET_KEY or use BILLING_PROVIDER=mock.");
        }
        throw new BadRequestException("Live Stripe SDK integration requires adding com.stripe:stripe-java.");
    }

    @Override
    public boolean verifyWebhookSignature(String payload, String signatureHeader) {
        String webhookSecret = appProperties.getBilling().getStripeWebhookSecret();
        if (webhookSecret == null || webhookSecret.isBlank()) {
            // In mock mode without a configured secret, reject unsigned webhooks for safety
            return false;
        }
        if (signatureHeader == null || signatureHeader.isBlank()) {
            return false;
        }
        String timestamp = null;
        String expectedSig = null;
        for (String part : signatureHeader.split(",")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length == 2) {
                if ("t".equals(kv[0])) timestamp = kv[1];
                if ("v1".equals(kv[0])) expectedSig = kv[1];
            }
        }
        if (timestamp == null || expectedSig == null) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal((timestamp + "." + payload).getBytes(StandardCharsets.UTF_8));
            String computed = HexFormat.of().formatHex(digest);
            return MessageDigest.isEqual(
                    computed.getBytes(StandardCharsets.UTF_8),
                    expectedSig.getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            log.warn("Webhook signature verification failed: {}", ex.getMessage());
            return false;
        }
    }
}
