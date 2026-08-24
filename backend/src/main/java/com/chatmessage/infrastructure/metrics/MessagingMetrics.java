package com.chatmessage.infrastructure.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class MessagingMetrics {

    private final Counter deliverySuccessCounter;
    private final Counter deliveryFailureCounter;
    private final Counter decryptFailureCounter;
    private final AtomicLong queueDepthGauge;
    private final Timer e2eLatencyTimer;

    public MessagingMetrics(MeterRegistry registry) {
        this.deliverySuccessCounter = Counter.builder("messages.delivery.success")
                .tag("status", "delivered")
                .description("Total successful deliveries without PII")
                .register(registry);

        this.deliveryFailureCounter = Counter.builder("messages.delivery.success")
                .tag("status", "failed")
                .description("Total delivery failures")
                .register(registry);

        this.decryptFailureCounter = Counter.builder("messages.decrypt.failure")
                .description("Total client decrypt failure reports")
                .register(registry);

        this.queueDepthGauge = new AtomicLong(0);
        registry.gauge("delivery.queue.depth", queueDepthGauge);

        this.e2eLatencyTimer = Timer.builder("message.e2e.latency.ms")
                .publishPercentiles(0.5, 0.95, 0.99)
                .description("End-to-end message relay latency")
                .register(registry);
    }

    public void recordDeliverySuccess() {
        deliverySuccessCounter.increment();
    }

    public void recordDeliveryFailure() {
        deliveryFailureCounter.increment();
    }

    public void recordDecryptFailure() {
        decryptFailureCounter.increment();
    }

    public void setQueueDepth(long depth) {
        queueDepthGauge.set(depth);
    }

    public void recordLatency(long durationMs) {
        e2eLatencyTimer.record(durationMs, TimeUnit.MILLISECONDS);
    }
}
