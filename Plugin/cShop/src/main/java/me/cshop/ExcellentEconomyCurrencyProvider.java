package me.cshop;

import su.nightexpress.excellenteconomy.api.ExcellentEconomyAPI;
import su.nightexpress.excellenteconomy.api.currency.ExcellentCurrency;
import org.bukkit.entity.Player;

public final class ExcellentEconomyCurrencyProvider implements CurrencyProvider {
    private final ExcellentEconomyAPI api;

    public ExcellentEconomyCurrencyProvider(ExcellentEconomyAPI api) {
        this.api = api;
    }

    @Override
    public String getId() {
        return "*";
    }

    @Override
    public boolean isAvailable() {
        try {
            return api != null && api.canPerformOperations();
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public boolean supports(String currencyId) {
        try {
            return api != null && api.hasCurrency(currencyId);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public boolean hasBalance(Player player, String currencyId, double amount) {
        try {
            return api.getBalance(player, currencyId) >= amount;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public boolean withdraw(Player player, String currencyId, double amount) {
        try {
            return api.withdraw(player, currencyId, amount);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public boolean deposit(Player player, String currencyId, double amount) {
        try {
            return api.deposit(player, currencyId, amount);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public String format(String currencyId, double amount) {
        try {
            ExcellentCurrency currency = api.getCurrency(currencyId);
            return currency != null ? currency.format(amount) : String.valueOf(amount);
        } catch (Exception e) {
            return String.valueOf(amount);
        }
    }
}