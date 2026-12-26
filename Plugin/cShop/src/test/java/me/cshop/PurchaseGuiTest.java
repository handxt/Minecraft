package me.cshop;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PurchaseGuiTest {

    @Test
    void maxQuantityIsMinOfSixtyFourAndItemStackSize() {
        assertEquals(64, ShopManager.maxPurchaseQuantity(64));
        assertEquals(16, ShopManager.maxPurchaseQuantity(16));
        assertEquals(1, ShopManager.maxPurchaseQuantity(1));
        assertEquals(1, ShopManager.maxPurchaseQuantity(0));
    }

    @Test
    void largeButtonsOnlyAppearForLargeStacks() {
        assertTrue(ShopManager.isPurchaseButtonVisible("add-32", 64));
        assertTrue(ShopManager.isPurchaseButtonVisible("remove-32", 64));
        assertFalse(ShopManager.isPurchaseButtonVisible("add-32", 16));
        assertFalse(ShopManager.isPurchaseButtonVisible("remove-32", 16));

        assertTrue(ShopManager.isPurchaseButtonVisible("add-16", 16));
        assertTrue(ShopManager.isPurchaseButtonVisible("remove-16", 16));
        assertFalse(ShopManager.isPurchaseButtonVisible("add-16", 1));
        assertFalse(ShopManager.isPurchaseButtonVisible("remove-16", 1));
    }

    @Test
    void singleStepButtonsAlwaysAppear() {
        assertTrue(ShopManager.isPurchaseButtonVisible("add-1", 1));
        assertTrue(ShopManager.isPurchaseButtonVisible("remove-1", 1));
        assertTrue(ShopManager.isPurchaseButtonVisible("back", 1));
        assertTrue(ShopManager.isPurchaseButtonVisible("confirm", 1));
    }
}