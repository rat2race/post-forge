package dev.iamrat.messaging.outbox.support;

import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "postforge.messaging.outbox")
public class OutboxProperties {

    private boolean relayEnabled = false;
    private int batchSize = 50;
    private int maxRetries = 5;
    private Duration retryBackoff = Duration.ofSeconds(30);
}
