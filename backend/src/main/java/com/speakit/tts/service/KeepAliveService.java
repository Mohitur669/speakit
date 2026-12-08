package com.speakit.tts.service;
import com.speakit.parameter.service.SystemParameterService;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Service
@Slf4j
public class KeepAliveService {

    private static final Duration PING_TIMEOUT = Duration.ofSeconds(5);

    private final RestClient restClient = createTimeoutRestClient(PING_TIMEOUT);
    private final SystemParameterService systemParameterService;

    static RestClient createTimeoutRestClient(Duration timeout) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        return RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    public KeepAliveService(SystemParameterService systemParameterService) {
        this.systemParameterService = systemParameterService;
    }

    @Value("${auth.keep-alive-url:}")
    private String externalUrl;

    /**
     * Pings the application at a dynamic interval to prevent Render spin-down.
     */
    @Scheduled(fixedRateString = "${auth.keep-alive-interval-ms}")
    public void keepAlive() {
        boolean enabled = systemParameterService.isFeatureEnabled("KEEP_ALIVE_ENABLED", true);
        if (!enabled) {
            log.debug("Keep-alive self-ping is disabled dynamically via system parameters.");
            return;
        }

        String targetUrl = systemParameterService.getParameter("SELF_PING_URL", externalUrl);
        if (targetUrl == null || targetUrl.isEmpty()) {
            log.info("Keep-alive skipped: SELF_PING_URL and RENDER_EXTERNAL_URL are not set.");
            return;
        }

        try {
            String pingUrl = targetUrl + "/api/auth/ping";
            log.info("Sending keep-alive ping to: {}", pingUrl);
            restClient.get()
                    .uri(pingUrl)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            log.warn("Keep-alive ping failed (this is expected if the app is already spinning down): {}",
                    e.getMessage());
        }
    }
}
