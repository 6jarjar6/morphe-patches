package app.morphe.patches.ballxpit

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.methodCall
import app.morphe.patcher.string

/**
 * Fingerprints for BALL x PIT (com.devolverdigital.ballxpit, Unity IL2CPP).
 *
 * Two protection layers, both in base.apk's Java layer:
 *
 *  1. Voxel Busters EssentialKit billing bridge
 *     (com.voxelbusters.essentialkit.billingservices.providers.google).
 *     Unity native code resolves the JNI bridge by class name (the method-name
 *     strings live in global-metadata.dat), so patching the Java seam is the
 *     correct and sufficient target — libil2cpp.so contains no JNI names itself.
 *
 *  2. Pairip licensing (com.pairip.*) — gates the app on Google Play licensing.
 *     The paywall screen ("Get this game from Play") is rendered by the Google
 *     Play app itself via a PendingIntent Pairip fires when the licensing check
 *     returns code 2; the string is not in the APK, so the only way to stop it
 *     is to prevent the check and every paywall path from firing. There are TWO
 *     entry points (checkLicense from the Application, and initializeLicenseCheck
 *     called directly by LicenseContentProvider.onCreate), so both must be
 *     neutralised, plus every method that can launch the paywall / error dialog
 *     or kill the app after a failed check.
 */

// ===================== IAP gate (billing bridge) =====================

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

// ===================== Pairip licensing bypass =====================

/**
 * LicenseClient.checkLicense(Context) — entry point #1 (from the Application).
 * No-op so the licensing binder is never contacted from here.
 */
object PairipCheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;")
)

/**
 * LicenseClient.initializeLicenseCheck() — entry point #2, called directly from
 * LicenseContentProvider.onCreate, bypassing checkLicense. No-op so the content
 * provider cannot start a check around checkLicense.
 */
object PairipInitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    isStatic = false,
    returnType = "V",
    parameters = listOf()
)

/**
 * LicenseClient.processResponse(int responseCode, Bundle) — the licensing
 * binder callback. No-op so a NOT_LICENSED (2) response can never reach
 * startPaywallActivity, and a licensed (0) response cannot drive the
 * repeated-check machinery.
 */
object PairipProcessResponseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "processResponse",
    isStatic = false,
    returnType = "V",
    parameters = listOf("I", "Landroid/os/Bundle;")
)

/**
 * LicenseClient.startPaywallActivity(PendingIntent) — fires the Play Store
 * paywall. No-op so the paywall PendingIntent is never sent.
 */
object PairipStartPaywallActivityFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "startPaywallActivity",
    isStatic = false,
    returnType = "V",
    parameters = listOf("Landroid/app/PendingIntent;")
)

/**
 * LicenseClient.startErrorDialogActivity() — the "Something went wrong" /
 * Play-required dialog. No-op.
 */
object PairipStartErrorDialogFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "startErrorDialogActivity",
    isStatic = false,
    returnType = "V",
    parameters = listOf()
)

/**
 * LicenseClient.scheduleAppShutdown() — kills the app after a failed check.
 * No-op so a silently-failed check cannot terminate the game.
 */
object PairipScheduleAppShutdownFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "scheduleAppShutdown",
    isStatic = false,
    returnType = "V",
    parameters = listOf()
)

/**
 * LicenseActivity.showPaywallAndCloseApp() — Pairip's own paywall screen that
 * sends the PendingIntent and closes the app. No-op as a second line of
 * defence in case the activity is started directly.
 */
object PairipShowPaywallAndCloseAppFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseActivity;",
    name = "showPaywallAndCloseApp",
    isStatic = false,
    returnType = "V",
    parameters = listOf()
)

/**
 * LicenseContentProvider.onCreate() — the system-instantiated provider that
 * calls initializeLicenseCheck before Application. Returns true (provider
 * loaded) without starting any check.
 */
object PairipLicenseContentProviderOnCreateFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseContentProvider;",
    name = "onCreate",
    isStatic = false,
    returnType = "Z",
    parameters = listOf()
)

/**
 * LicenseResponseHelper.validateResponse(Bundle, String) — validates the
 * licensing server response. No-op so an invalid response cannot throw.
 */
object PairipValidateResponseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseResponseHelper;",
    name = "validateResponse",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/os/Bundle;", "Ljava/lang/String;")
)

/**
 * SignatureCheck.verifyIntegrity(Context) — APK signing certificate allowlist.
 * No-op so any resigned/patched install passes.
 */
object PairipSignatureCheckVerifyIntegrityFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/SignatureCheck;",
    name = "verifyIntegrity",
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/content/Context;")
)

/**
 * StartupLauncher.launch() — the Pairip VM dispatcher that hands the encrypted
 * startup program (assets/DXd03R4TUmyrSeBc) to VMRunner.invoke, run from the
 * Application's static initializer.
 *
 * NOT no-op'd: blocking it crashes the game immediately (the VM does critical
 * initialization). Left running; the paywall paths below are what stop it.
 */
object PairipStartupLauncherLaunchFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/StartupLauncher;",
    name = "launch",
    isStatic = true,
    returnType = "V",
    parameters = listOf()
)

// ---- Additional hooks ported from the pairipfix LSPosed module ----

/**
 * LicenseClient.performLocalInstallerCheck() -> boolean — fails when the app
 * was not installed from the Play Store, which drives the paywall path.
 * Forced to true ("local check passed").
 */
object PairipLocalInstallerCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "performLocalInstallerCheck",
    isStatic = false,
    returnType = "Z",
    parameters = listOf()
)

/**
 * SignatureCheck.verifySignatureMatches(String) -> boolean — signature
 * allowlist comparison. Forced to true so any resigned install matches.
 */
object PairipVerifySignatureMatchesFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/SignatureCheck;",
    name = "verifySignatureMatches",
    isStatic = false,
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;")
)

/**
 * LicenseClient.handleError(LicenseCheckException) — central error handler that
 * routes failed checks to the paywall/error dialog. No-op.
 */
object PairipHandleErrorFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "handleError",
    isStatic = false,
    returnType = "V",
    parameters = listOf("Lcom/pairip/licensecheck/LicenseCheckException;")
)

/**
 * LicenseActivity.closeApp() — Pairip's own app-kill screen. No-op.
 */
object PairipLicenseActivityCloseAppFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseActivity;",
    name = "closeApp",
    isStatic = false,
    returnType = "V",
    parameters = listOf()
)

/**
 * LicenseActivity.exitApp() — Pairip's own exit screen. No-op.
 */
object PairipLicenseActivityExitAppFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseActivity;",
    name = "exitApp",
    isStatic = false,
    returnType = "V",
    parameters = listOf()
)

/**
 * LicenseActivity.showErrorDialog() — Pairip's error dialog. No-op.
 */
object PairipLicenseActivityShowErrorDialogFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseActivity;",
    name = "showErrorDialog",
    isStatic = false,
    returnType = "V",
    parameters = listOf()
)

/**
 * LicenseActivity.logAndShowErrorDialog(String) — error dialog variant. No-op.
 */
object PairipLicenseActivityLogAndShowErrorDialogFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseActivity;",
    name = "logAndShowErrorDialog",
    isStatic = false,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;")
)

/**
 * LicenseResponseHelper.getRepeatedCheckMetadata(Bundle) — builds metadata for
 * the repeated license check. Forced to null so no repeated check is scheduled.
 */
object PairipGetRepeatedCheckMetadataFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseResponseHelper;",
    name = "getRepeatedCheckMetadata",
    isStatic = true,
    returnType = "Lcom/pairip/licensecheck/RepeatedCheckMetadata;",
    parameters = listOf("Landroid/os/Bundle;")
)

/**
 * LicenseResponseHelper.verifySignature(String, String, String, PublicKey) —
 * verifies the licensing server response signature. No-op.
 */
object PairipResponseHelperVerifySignatureFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseResponseHelper;",
    name = "verifySignature",
    isStatic = true,
    returnType = "V",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/security/PublicKey;"
    )
)