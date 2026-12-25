package me.cshop;

import org.bukkit.entity.Player;

public interface CurrencyProvider {
    String getId();
    boolean isAvailable();
    boolean supports(String currencyId);
    boolean hasBalance(Player player, String currencyId, double amount);
    boolean withdraw(Player player, String currencyId, double amount);
    boolean deposit(Player player, String currencyId, double amount);
    String format(String currencyId, double amount);
}