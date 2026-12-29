package app.morphe.patches.ballxpit

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import app.morphe.patches.shared.Constants

/**
 * IAP unlock for BALL x PIT.
 *
 * The game's native (IL2CPP) layer queries purchase state through the Voxel
 * Busters EssentialKit billing bridge by JNI class name, and every non-
 * consumable unlock ultimately consults two methods on GoogleBillingClient:
 *
 *  1. isProductPurchased(String) — scans the cached valid purchases for the
 *     product id. Forced to true, the full game unlocks without a purchase.
 *     Consumables (currency packs) are unaffected: they short-circuit to false
 *     at the GoogleBillingServices level before reaching this method, so they
 *     still require real purchases.
 *
 *  2. isPurchaseValid(String, String, String) — verifies the purchase
 *     signature. When false the caller silently CONSUMES the purchase as
 *     invalid (see z.onSuccess: "Consuming silently as its an invalid
 *     purchase(verification failed)"). Forced to true so a real purchase is
 *     never eaten.
 *
 * Note: this patch does not fake Google Play purchases. It only flips the
 * local purchase-state query; nothing is charged and the Play Store UI still
 * works for anyone who wants to buy legitimately.
 */
val ballXPitIapUnlock = bytecodePatch(
    name = "Unlock full game (IAP)",
    description = "Unlocks the full game without in-app purchases. Consumables still require purchase.",
    default = true
) {
    compatibleWith(Constants.BALL_X_PIT_COMPATIBILITY)

    execute {
        GoogleBillingClientIsProductPurchasedFingerprint.method.returnEarly(true)
        GoogleBillingClientIsPurchaseValidFingerprint.method.returnEarly(true)
    }
}