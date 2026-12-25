package me.cshop;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CurrencyService {
    private final Map<String, CurrencyProvider> byId = new LinkedHashMap<>();
    private final List<CurrencyProvider> providers = new ArrayList<>();
    private String defaultId = "money";

    public void register(CurrencyProvider provider) {
        if (provider == null) return;
        providers.add(provider);
        if (!"*".equals(provider.getId())) {
            byId.put(provider.getId(), provider);
        }
    }

    public void setDefault(String currencyId) {
        if (currencyId != null && !currencyId.isBlank()) {
            defaultId = currencyId;
        }
    }

    public CurrencyProvider resolve(String requestedId) {
        String currencyId = requestedId == null || requestedId.isBlank() ? defaultId : requestedId;
        for (CurrencyProvider provider : providers) {
            if (provider.isAvailable() && provider.supports(currencyId)) {
                return provider;
            }
        }
        return null;
    }

    public String getDefaultId() {
        return defaultId;
    }
}