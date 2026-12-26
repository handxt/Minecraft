package me.cshop;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class CurrencyServiceTest {

    private static final class FakeProvider implements CurrencyProvider {
        private final String id;
        private final boolean available;
        private final double balance;

        private FakeProvider(String id, boolean available, double balance) {
            this.id = id;
            this.available = available;
            this.balance = balance;
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public boolean isAvailable() {
            return available;
        }

        @Override
        public boolean supports(String currencyId) {
            return id.equals(currencyId);
        }

        @Override
        public boolean hasBalance(Player player, String currencyId, double amount) {
            return balance >= amount;
        }

        @Override
        public boolean withdraw(Player player, String currencyId, double amount) {
            return true;
        }

        @Override
        public boolean deposit(Player player, String currencyId, double amount) {
            return true;
        }

        @Override
        public String format(String currencyId, double amount) {
            return id + ":" + amount;
        }
    }

    @Test
    void resolvesDefaultAndSpecificCurrency() {
        CurrencyService service = new CurrencyService();
        FakeProvider money = new FakeProvider("money", true, 100);
        FakeProvider coins = new FakeProvider("coins", true, 0);
        service.register(money);
        service.register(coins);
        service.setDefault("coins");

        assertSame(coins, service.resolve(null));
        assertSame(coins, service.resolve("coins"));
        assertSame(money, service.resolve("money"));
    }

    @Test
    void returnsNullForUnknownOrUnavailableCurrency() {
        CurrencyService service = new CurrencyService();
        service.register(new FakeProvider("money", true, 100));
        service.register(new FakeProvider("gems", false, 0));
        service.setDefault("money");

        assertNull(service.resolve("gems"));
    }
}