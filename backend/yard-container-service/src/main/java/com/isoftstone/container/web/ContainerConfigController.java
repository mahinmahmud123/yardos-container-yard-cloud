package com.isoftstone.container.web;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.ConfigType;
import com.isoftstone.common.api.Result;
import com.isoftstone.container.config.InstanceInfo;
import com.isoftstone.container.config.YardRuntimeConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Demonstrates Nacos Config hot refresh and also gives the governance lab a
 * safe way to publish a new runtime configuration without opening the console.
 */
@Slf4j
@RestController
@RequestMapping("/api/containers")
@RequiredArgsConstructor
public class ContainerConfigController {

    private final YardRuntimeConfig runtimeConfig;
    private final InstanceInfo instanceInfo;

    @Autowired(required = false)
    private NacosConfigManager nacosConfigManager;

    @Value("${spring.application.name:yard-container-service}")
    private String applicationName;

    @Value("${spring.cloud.nacos.config.group:DEFAULT_GROUP}")
    private String group;

    @Value("${spring.cloud.nacos.config.file-extension:yaml}")
    private String fileExtension;

    @GetMapping("/config")
    public Result<ConfigSnapshot> config() {
        return Result.success(snapshot("nacos-refresh-scope"));
    }

    @GetMapping("/config-message")
    public Result<String> configMessage() {
        return Result.success("Port " + instanceInfo.getPort() + " -> " + runtimeConfig.getMessage());
    }

    @PostMapping("/config/publish")
    public Result<Map<String, Object>> publish(@RequestBody ConfigPublishRequest request) {
        String message = request.getMessage() == null || request.getMessage().isBlank()
                ? runtimeConfig.getMessage() : request.getMessage().trim();
        String announcement = request.getAnnouncement() == null || request.getAnnouncement().isBlank()
                ? runtimeConfig.getAnnouncement() : request.getAnnouncement().trim();
        String content = yaml(message, announcement,
                request.getGateFee() == null ? runtimeConfig.getGateFee() : request.getGateFee(),
                request.getMinClearance() == null ? runtimeConfig.getMinClearance() : request.getMinClearance(),
                request.getCapacity() == null ? runtimeConfig.getCapacity() : request.getCapacity());
        String dataId = applicationName + "." + fileExtension;
        String status;
        try {
            ConfigService configService = nacosConfigManager == null ? null : nacosConfigManager.getConfigService();
            if (configService == null) {
                status = "Nacos config client is unavailable; local defaults were not published";
            } else {
                boolean published = false;
                // A long-running demo stack can hit a slow Nacos response where the
                // publish actually lands but the client reports false. Retry, then
                // verify that the @RefreshScope value really changed.
                for (int attempt = 1; attempt <= 3 && !published; attempt++) {
                    published = configService.publishConfig(dataId, group, content, ConfigType.YAML.getType());
                    if (!published && attempt < 3) {
                        Thread.sleep(300);
                    }
                }
                if (!published) {
                    published = awaitMessage(message, 3000);
                }
                status = published ? "published" : "publish-rejected";
                log.info("Nacos config publish dataId={} group={} result={} content={}", dataId, group, published, content);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            status = "publish-interrupted";
        } catch (Exception ex) {
            log.warn("Nacos config publish failed: {}", ex.getMessage());
            status = "publish-failed: " + ex.getMessage();
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", status);
        data.put("dataId", dataId);
        data.put("group", group);
        data.put("content", content);
        data.put("snapshot", snapshot("publish-response"));
        data.put("note", "The @RefreshScope proxy receives the Nacos push asynchronously; poll /api/containers/config after 1-2 seconds.");
        return Result.success(data);
    }

    private boolean awaitMessage(String message, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (message.equals(runtimeConfig.getMessage())) {
                return true;
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return message.equals(runtimeConfig.getMessage());
            }
        }
        return message.equals(runtimeConfig.getMessage());
    }

    private ConfigSnapshot snapshot(String source) {
        return ConfigSnapshot.builder()
                .message(runtimeConfig.getMessage())
                .announcement(runtimeConfig.getAnnouncement())
                .gateFee(runtimeConfig.getGateFee())
                .minClearance(runtimeConfig.getMinClearance())
                .capacity(runtimeConfig.getCapacity())
                .maxWeightKg(runtimeConfig.getMaxWeightKg())
                .instancePort(instanceInfo.getPort())
                .instanceId(instanceInfo.instanceId())
                .source(source)
                .refreshedAt(Instant.now().toString())
                .build();
    }

    private String yaml(String message, String announcement, Object gateFee, Object minClearance, Object capacity) {
        return "yard:\n"
                + "  config:\n"
                + "    message: \"" + escape(message) + "\"\n"
                + "    announcement: \"" + escape(announcement) + "\"\n"
                + "    gate-fee: " + gateFee + "\n"
                + "    min-clearance: " + minClearance + "\n"
                + "    capacity: " + capacity + "\n";
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
