package com.lovable.builder.billing.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lovable.builder.billing.dto.CheckoutRequest;
import com.lovable.builder.billing.dto.CheckoutResponse;
import com.lovable.builder.billing.dto.PortalResponse;
import com.lovable.builder.billing.dto.SubscriptionResponse;
import com.lovable.builder.billing.entity.Plan;
import com.lovable.builder.billing.entity.StripeWebhookEvent;
import com.lovable.builder.billing.entity.Subscription;
import com.lovable.builder.billing.entity.SubscriptionStatus;
import com.lovable.builder.billing.gateway.BillingGatewayPort;
import com.lovable.builder.billing.repository.PlanRepository;
import com.lovable.builder.billing.repository.StripeWebhookEventRepository;
import com.lovable.builder.billing.repository.SubscriptionRepository;
import com.lovable.builder.billing.service.PlanService;
import com.lovable.builder.billing.service.SubscriptionService;
import com.lovable.builder.common.error.BadRequestException;
import com.lovable.builder.common.error.ResourceNotFoundException;
import com.lovable.builder.common.error.UnauthorizedException;
import com.lovable.builder.security.CurrentUserService;
import com.lovable.builder.usage.repository.UsageLogRepository;
import com.lovable.builder.user.entity.User;
import com.lovable.builder.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionServiceImpl implements SubscriptionService {

    public static final List<SubscriptionStatus> ACTIVE_STATUSES = List.of(
            SubscriptionStatus.ACTIVE,
            SubscriptionStatus.TRIALING,
            SubscriptionStatus.PAST_DUE
    );

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;
    private final StripeWebhookEventRepository webhookEventRepository;
    private final UsageLogRepository usageLogRepository;
    private final UserRepository userRepository;
    private final PlanService planService;
    private final BillingGatewayPort billingGatewayPort;
    private final CurrentUserService currentUserService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public SubscriptionResponse getCurrentSubscription() {
        Long userId = currentUserService.getCurrentUserId();
        Optional<Subscription> active = subscriptionRepository.findActiveByUserId(userId, ACTIVE_STATUSES);

        if (active.isPresent()) {
            Subscription sub = active.get();
            Instant cycleStart = sub.getCurrentPeriodStart() != null
                    ? sub.getCurrentPeriodStart()
                    : Instant.now().minus(30, ChronoUnit.DAYS);
            long tokensUsed = usageLogRepository.sumTokensUsedSince(userId, cycleStart);
            return new SubscriptionResponse(
                    planService.toPlanResponse(sub.getPlan()),
                    sub.getStatus().name(),
                    sub.getCurrentPeriodEnd(),
                    sub.getCancelAtPeriodEnd(),
                    tokensUsed
            );
        }

        Plan freePlan = planRepository.findByNameIgnoreCase("Free")
                .orElseThrow(() -> new ResourceNotFoundException("Plan", "Free"));
        long tokensToday = usageLogRepository.sumTokensUsedSince(userId, Instant.now().truncatedTo(ChronoUnit.DAYS));
        return new SubscriptionResponse(
                planService.toPlanResponse(freePlan),
                SubscriptionStatus.ACTIVE.name(),
                null,
                false,
                tokensToday
        );
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutResponse createCheckoutSessionUrl(CheckoutRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        User user = userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));
        Plan plan = planRepository.findByIdAndActiveTrue(request.planId())
                .orElseThrow(() -> new ResourceNotFoundException("Plan", request.planId().toString()));

        String url = billingGatewayPort.createCheckoutUrl(user, plan);
        return new CheckoutResponse(url);
    }

    @Override
    @Transactional(readOnly = true)
    public PortalResponse openCustomerPortal() {
        Long userId = currentUserService.getCurrentUserId();
        User user = userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));

        String customerId = subscriptionRepository.findActiveByUserId(userId, ACTIVE_STATUSES)
                .map(Subscription::getStripeCustomerId)
                .orElse(null);
        String url = billingGatewayPort.createPortalUrl(user, customerId);
        return new PortalResponse(url);
    }

    @Override
    @Transactional
    public void handleWebhook(String payload, String signatureHeader) {
        if (!billingGatewayPort.verifyWebhookSignature(payload, signatureHeader)) {
            throw new UnauthorizedException("Invalid webhook signature");
        }
        try {
            JsonNode root = objectMapper.readTree(payload);
            String eventId = root.path("id").asText("");
            String eventType = root.path("type").asText("");
            if (eventId.isBlank() || eventType.isBlank()) {
                throw new BadRequestException("Webhook payload missing id or type");
            }
            if (webhookEventRepository.existsById(eventId)) {
                log.debug("Ignoring duplicate Stripe webhook event {}", eventId);
                return;
            }
            webhookEventRepository.save(StripeWebhookEvent.builder()
                    .eventId(eventId)
                    .eventType(eventType)
                    .build());

            if ("customer.subscription.deleted".equals(eventType)) {
                String stripeSubId = root.path("data").path("object").path("id").asText("");
                if (!stripeSubId.isBlank()) {
                    subscriptionRepository.findByStripeSubscriptionId(stripeSubId).ifPresent(sub -> {
                        sub.setStatus(SubscriptionStatus.CANCELED);
                        subscriptionRepository.save(sub);
                    });
                }
            }
            log.info("Processed Stripe webhook event id={} type={}", eventId, eventType);
        } catch (BadRequestException | UnauthorizedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Malformed webhook JSON payload");
        }
    }
}
