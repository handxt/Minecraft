package me.cshop;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.entity.Player;

public final class VaultCurrencyProvider implements CurrencyProvider {
    private final Economy economy;
    private final String id;

    public VaultCurrencyProvider(Economy economy, String id) {
        this.economy = economy;
        this.id = id;
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public boolean isAvailable() {
        return economy != null;
    }

    @Override
    public boolean supports(String currencyId) {
        return id.equals(currencyId);
    }

    @Override
    public boolean hasBalance(Player player, String currencyId, double amount) {
        return economy != null && economy.getBalance(player) >= amount;
    }

    @Override
    public boolean withdraw(Player player, String currencyId, double amount) {
        if (economy == null) return false;
        return economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    @Override
    public boolean deposit(Player player, String currencyId, double amount) {
        if (economy == null) return false;
        return economy.depositPlayer(player, amount).transactionSuccess();
    }

    @Override
    public String format(String currencyId, double amount) {
        return economy != null ? economy.format(amount) : String.valueOf(amount);
    }
}