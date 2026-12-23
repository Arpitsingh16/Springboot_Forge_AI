package com.lovable.builder.billing.controller;

import com.lovable.builder.billing.dto.CheckoutRequest;
import com.lovable.builder.billing.dto.CheckoutResponse;
import com.lovable.builder.billing.dto.PlanResponse;
import com.lovable.builder.billing.dto.PortalResponse;
import com.lovable.builder.billing.dto.SubscriptionResponse;
import com.lovable.builder.billing.service.PlanService;
import com.lovable.builder.billing.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Billing & Plans", description = "Subscription plans, checkout, customer portal, and webhooks")
public class BillingController {

    private final PlanService planService;
    private final SubscriptionService subscriptionService;

    @GetMapping("/api/plans")
    @Operation(summary = "List all active subscription plans (public)")
    public ResponseEntity<List<PlanResponse>> getAllPlans() {
        return ResponseEntity.ok(planService.getAllActivePlans());
    }

    @GetMapping("/api/me/subscription")
    @Operation(summary = "Get the authenticated user's current subscription")
    public ResponseEntity<SubscriptionResponse> getMySubscription() {
        return ResponseEntity.ok(subscriptionService.getCurrentSubscription());
    }

    @PostMapping("/api/stripe/checkout")
    @Operation(summary = "Create a checkout session URL for the authenticated user")
    public ResponseEntity<CheckoutResponse> createCheckout(@RequestBody @Valid CheckoutRequest request) {
        return ResponseEntity.ok(subscriptionService.createCheckoutSessionUrl(request));
    }

    @PostMapping("/api/stripe/portal")
    @Operation(summary = "Open the customer billing portal for the authenticated user")
    public ResponseEntity<PortalResponse> openCustomerPortal() {
        return ResponseEntity.ok(subscriptionService.openCustomerPortal());
    }

    @PostMapping("/api/stripe/webhook")
    @Operation(summary = "Receive signature-verified Stripe webhook events")
    public ResponseEntity<Void> handleStripeWebhook(
            @RequestBody String payload,
            @RequestHeader(value = "Stripe-Signature", required = false) String signatureHeader) {
        subscriptionService.handleWebhook(payload, signatureHeader);
        return ResponseEntity.ok().build();
    }
}
