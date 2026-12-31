package com.skillpilot.service.ai.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.config.AiMultiProviderProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Lightweight, config-ordered failover chain over {@link AiProvider} implementations.
 * Skips disabled or unconfigured providers without making unnecessary external calls.
 */
@Component
public class AiProviderChain {

    private volatile List<String> providerOrder;
    private final Map<String, AiProvider> registry = Collections.synchronizedMap(new LinkedHashMap<>());

    @Autowired
    public AiProviderChain(
            GeminiAiProvider geminiAiProvider,
            AiMultiProviderProperties properties,
            ObjectMapper objectMapper) {
        List<String> initialOrder = new ArrayList<>();
        if (properties != null && properties.getProviderOrder() != null) {
            for (String p : properties.getProviderOrder()) {
                if (p != null && !p.isBlank()) {
                    String id = p.trim().toLowerCase(Locale.ROOT);
                    if (!initialOrder.contains(id)) {
                        initialOrder.add(id);
                    }
                }
            }
        }
        if (initialOrder.isEmpty()) {
            initialOrder.add("gemini");
        }

        if (geminiAiProvider != null) {
            register(geminiAiProvider);
        }
        if (properties != null && properties.getProviders() != null) {
            for (Map.Entry<String, AiMultiProviderProperties.ProviderSettings> entry : properties.getProviders().entrySet()) {
                AiMultiProviderProperties.ProviderSettings cfg = entry.getValue();
                if (cfg == null) continue;
                if (cfg.getProviderId() == null || cfg.getProviderId().isBlank()) {
                    cfg.setProviderId(entry.getKey());
                }
                register(new OpenAiCompatibleAiProvider(cfg, objectMapper));
            }
        }
        synchronized (registry) {
            for (String key : registry.keySet()) {
                if (!initialOrder.contains(key)) {
                    initialOrder.add(key);
                }
            }
        }
        this.providerOrder = List.copyOf(initialOrder);
    }

    /** Constructor for focused unit tests supplying explicit ordered providers. */
    public AiProviderChain(List<String> providerOrder, List<AiProvider> providers) {
        List<String> initialOrder = new ArrayList<>();
        if (providerOrder != null) {
            for (String p : providerOrder) {
                if (p != null && !p.isBlank()) {
                    String id = p.trim().toLowerCase(Locale.ROOT);
                    if (!initialOrder.contains(id)) {
                        initialOrder.add(id);
                    }
                }
            }
        }
        if (providers != null) {
            for (AiProvider p : providers) {
                if (p != null) register(p);
            }
        }
        this.providerOrder = List.copyOf(initialOrder);
    }

    private void register(AiProvider provider) {
        String key = provider.getProviderName() != null ? provider.getProviderName().trim().toLowerCase(Locale.ROOT) : "";
        if (!key.isEmpty()) {
            registry.put(key, provider);
        }
    }

    public AiProvider getProvider(String providerId) {
        if (providerId == null || providerId.isBlank()) return null;
        return registry.get(providerId.trim().toLowerCase(Locale.ROOT));
    }

    public Set<String> getRegisteredProviderIds() {
        synchronized (registry) {
            return Collections.unmodifiableSet(new LinkedHashSet<>(registry.keySet()));
        }
    }

    /**
     * Atomically replaces the runtime provider failover order.
     * Rejects empty lists, blank IDs, duplicates, and unknown provider IDs.
     */
    public synchronized List<String> updateOrder(List<String> newOrder) {
        if (newOrder == null || newOrder.isEmpty()) {
            throw new IllegalArgumentException("Provider order must not be empty");
        }
        List<String> normalized = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        synchronized (registry) {
            for (String raw : newOrder) {
                if (raw == null || raw.isBlank()) {
                    throw new IllegalArgumentException("Provider ID must not be blank");
                }
                String id = raw.trim().toLowerCase(Locale.ROOT);
                if (!registry.containsKey(id)) {
                    throw new IllegalArgumentException("Unknown AI provider: " + raw);
                }
                if (!seen.add(id)) {
                    throw new IllegalArgumentException("Duplicate AI provider in order: " + raw);
                }
                normalized.add(id);
            }
            for (String id : registry.keySet()) {
                if (!seen.contains(id)) {
                    normalized.add(id);
                }
            }
        }
        this.providerOrder = List.copyOf(normalized);
        return this.providerOrder;
    }

    public List<AiProvider> getOrderedEligibleProviders() {
        List<String> order = this.providerOrder;
        List<AiProvider> eligible = new ArrayList<>();
        for (String name : order) {
            AiProvider provider = registry.get(name);
            if (provider == null) continue;
            if (!provider.isEnabled()) continue;
            if (provider instanceof OpenAiCompatibleAiProvider compat && !compat.isEligible()) continue;
            if (provider instanceof GeminiAiProvider gemini && !gemini.isKeyConfigured()) continue;
            eligible.add(provider);
        }
        return eligible;
    }

    public AiProvider getPrimaryProvider() {
        List<AiProvider> eligible = getOrderedEligibleProviders();
        if (!eligible.isEmpty()) return eligible.get(0);
        for (String name : this.providerOrder) {
            AiProvider p = registry.get(name);
            if (p != null) return p;
        }
        synchronized (registry) {
            return registry.values().stream().findFirst().orElse(null);
        }
    }

    public List<String> getProviderOrder() {
        return this.providerOrder;
    }

    /** Lightweight status snapshots with zero external network calls. */
    public List<Map<String, Object>> getProviderStatusSummaries() {
        List<String> order = this.providerOrder;
        List<Map<String, Object>> out = new ArrayList<>();
        for (String name : order) {
            AiProvider p = registry.get(name);
            if (p == null) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("providerId", p.getProviderId());
            item.put("displayName", p instanceof OpenAiCompatibleAiProvider c ? c.getDisplayName() : p.getProviderId());
            item.put("model", p.getModel());
            item.put("enabled", p.isEnabled());
            item.put("type", (p instanceof OpenAiCompatibleAiProvider c && c.isLocal()) ? "LOCAL" : "CLOUD");
            boolean keyConfigured = p instanceof OpenAiCompatibleAiProvider c
                    ? c.isKeyConfigured()
                    : (p instanceof GeminiAiProvider g && g.isKeyConfigured());
            item.put("apiKeyConfigured", keyConfigured);
            boolean eligible = p.isEnabled() && (p instanceof OpenAiCompatibleAiProvider c
                    ? c.isEligible()
                    : (!(p instanceof GeminiAiProvider g) || g.isKeyConfigured()));
            item.put("eligible", eligible);
            out.add(item);
        }
        return out;
    }
}
