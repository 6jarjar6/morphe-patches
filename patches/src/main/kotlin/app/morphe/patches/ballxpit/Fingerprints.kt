package app.morphe.patches.ballxpit

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.methodCall
import app.morphe.patcher.string

/**
 * Fingerprints for BALL x PIT (com.devolverdigital.ballxpit, Unity IL2CPP).
 *
 * The IAP gate has two protection layers, both in base.apk's Java layer:
 *
 *  1. Voxel Busters EssentialKit billing bridge
 *     (com.voxelbusters.essentialkit.billingservices.providers.google).
 *     Unity native code resolves the JNI bridge by class name (the method-name
 *     strings live in global-metadata.dat), so patching the Java seam is the
 *     correct and sufficient target — libil2cpp.so contains no JNI names itself.
 *
 *  2. Pairip licensing (com.pairip.*) — APK signature allowlist plus a Play
 *     licensing check, launched from the Application's static initializer.
 */

/**
 * GoogleBillingClient.isProductPurchased(String productId) -> boolean
 *
 * Scans the cached valid purchases for the given product id. This is the
 * purchase-state gate every non-consumable unlock consults. Forced to true so
 * the full game unlocks without a purchase. Consumables are unaffected: they
 * short-circuit to false at the GoogleBillingServices level before ever
 * reaching this method.
 *
 * The method body is a plain iterator scan over cachedValidPurchases (no
 * distinctive literal), so the defining class + name + signature already
 * uniquely identify it.
 */
object GoogleBillingClientIsProductPurchasedFingerprint : Fingerprint(
    definingClass = "Lcom/voxelbusters/essentialkit/billingservices/providers/google/GoogleBillingClient;",
    name = "isProductPurchased",
    isStatic = false,
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;"),
    filters = listOf(
        // Iterates the cached purchase list (Purchase.getProducts()).
        methodCall(definingClass = "Lcom/android/billingclient/api/Purchase;", name = "getProducts")
    )
)

/**
 * GoogleBillingClient.isPurchaseValid(String publicKey, String originalJson,
 * String signature) -> boolean
 *
 * Verifies the purchase signature via Security.verifyPurchase. When false the
 * caller (z.onSuccess) silently CONSUMES the purchase as invalid — a real
 * purchase would be eaten. Forced to true so legitimate purchases survive.
 */
object GoogleBillingClientIsPurchaseValidFingerprint : Fingerprint(
    definingClass = "Lcom/voxelbusters/essentialkit/billingservices/providers/google/GoogleBillingClient;",
    name = "isPurchaseValid",
    isStatic = false,
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;"),
    filters = listOf(
        // Delegates the signature check to Security.verifyPurchase.
        methodCall(definingClass = "Lcom/voxelbusters/essentialkit/billingservices/common/Security;", name = "verifyPurchase"),
        // Logs on a verification exception.
        string("Failed when validating purchase : ")
    )
)

/**
 * SignatureCheck.verifyIntegrity(Context) — no-op.
 *
 * Compares the APK signing certificate SHA-256 against an allowlist and throws
 * SignatureTamperedException on mismatch. The developer allowlist includes the
 * Morphe signing key, so Manager-signed patches launch without this; it exists
 * for sideloading under a custom key.
 */
object PairipSignatureCheckVerifyIntegrityFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/SignatureCheck;",
    name = "verifyIntegrity",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    filters = listOf(
        string("Apk signature is invalid.")
    )
)

/**
 * LicenseClient.checkLicense(Context) — no-op.
 *
 * Entry point of the Pairip Play licensing check, called from
 * Application.attachBaseContext.
 */
object PairipLicenseClientCheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    filters = listOf(
        string("Cannot check license with null context.")
    )
)

/**
 * StartupLauncher.launch() — no-op.
 *
 * The Pairip VM dispatcher: hands the encrypted startup program
 * (assets/DXd03R4TUmyrSeBc) to VMRunner.invoke. Runs from the Application's
 * static initializer, i.e. before any Java code of ours can intervene.
 */
object PairipStartupLauncherLaunchFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/StartupLauncher;",
    name = "launch",
    isStatic = true,
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        string("DXd03R4TUmyrSeBc")
    )
)