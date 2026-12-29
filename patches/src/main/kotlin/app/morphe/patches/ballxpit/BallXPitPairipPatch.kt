package app.morphe.patches.ballxpit

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import app.morphe.patches.shared.Constants
import java.util.logging.Logger

/**
 * Pairip license bypass for BALL x PIT.
 *
 * The app ships with Pairip (com.pairip.*), which gates it on Google Play
 * licensing. When the licensing check returns NOT_LICENSED (code 2) for a
 * sideloaded install, Pairip fires a PendingIntent that makes the Google Play
 * app render its "Get this game from Play" paywall — the string is not in the
 * APK, so the check and every paywall path must be prevented, not intercepted.
 *
 * There are TWO entry points into the check: LicenseClient.checkLicense()
 * (from the Application) and LicenseClient.initializeLicenseCheck() (called
 * directly by LicenseContentProvider.onCreate, bypassing checkLicense). Both
 * are neutralised, along with every method that can launch the paywall, the
 * error dialog, or kill the app after a failed check. The APK signature
 * allowlist (SignatureCheck.verifyIntegrity) and the Pairip VM dispatcher
 * (StartupLauncher.launch) are no-op'd too.
 *
 * Fingerprint misses are warnings, not failures: a newer build that renames or
 * re-signs the Pairip glue would not break the bundle, it would just log which
 * methods did not apply.
 */
val ballXPitPairipBypass = bytecodePatch(
    name = "Pairip license bypass",
    description = "Skips the Pairip signature/license check at startup. Needed when sideloading, because the Play licensing check otherwise shows a \"Get this game from Play\" paywall.",
    default = true
) {
    compatibleWith(Constants.BALL_X_PIT_COMPATIBILITY)

    execute {
        val logger = Logger.getLogger(this::class.java.name)
        val applied = mutableListOf<String>()

        // --- Entry points: stop the licensing check from ever starting ---
        PairipCheckLicenseFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseClient.checkLicense"
        }
        PairipInitializeLicenseCheckFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseClient.initializeLicenseCheck"
        }
        PairipLicenseContentProviderOnCreateFingerprint.methodOrNull?.let {
            it.returnEarly(true)
            applied += "LicenseContentProvider.onCreate"
        }

        // --- Response handling: a failed/licensing response must not act ---
        PairipProcessResponseFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseClient.processResponse"
        }
        PairipValidateResponseFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseResponseHelper.validateResponse"
        }

        // --- Paywall / error dialog / shutdown: never fire, whatever happens ---
        PairipStartPaywallActivityFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseClient.startPaywallActivity"
        }
        PairipStartErrorDialogFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseClient.startErrorDialogActivity"
        }
        PairipShowPaywallAndCloseAppFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseActivity.showPaywallAndCloseApp"
        }
        PairipScheduleAppShutdownFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseClient.scheduleAppShutdown"
        }

        // --- Signature allowlist ---
        PairipSignatureCheckVerifyIntegrityFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "SignatureCheck.verifyIntegrity"
        }
        PairipVerifySignatureMatchesFingerprint.methodOrNull?.let {
            it.returnEarly(true)
            applied += "SignatureCheck.verifySignatureMatches"
        }

        // --- Installer + error routing (ported from pairipfix) ---
        PairipLocalInstallerCheckFingerprint.methodOrNull?.let {
            it.returnEarly(true)
            applied += "LicenseClient.performLocalInstallerCheck"
        }
        PairipHandleErrorFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseClient.handleError"
        }
        PairipLicenseActivityCloseAppFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseActivity.closeApp"
        }
        PairipLicenseActivityExitAppFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseActivity.exitApp"
        }
        PairipLicenseActivityShowErrorDialogFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseActivity.showErrorDialog"
        }
        PairipLicenseActivityLogAndShowErrorDialogFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseActivity.logAndShowErrorDialog"
        }
        PairipGetRepeatedCheckMetadataFingerprint.methodOrNull?.let {
            it.returnEarly(null)
            applied += "LicenseResponseHelper.getRepeatedCheckMetadata"
        }
        PairipResponseHelperVerifySignatureFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseResponseHelper.verifySignature"
        }
        // NOTE: StartupLauncher.launch() is NOT no-op'd. The encrypted VM program
        // (assets/DXd03R4TUmyrSeBc) does critical initialization beyond licensing —
        // blocking it causes an immediate crash. We let it run but block the paywall
        // paths above so the licensing check cannot fire the Play Store UI.

        if (applied.isEmpty()) {
            logger.warning(
                "No Pairip license methods matched — nothing was bypassed. " +
                "If the patched app still demands a license, this build changed."
            )
        } else {
            logger.info("Pairip bypass applied (${applied.size}): ${applied.joinToString()}")
        }
    }
}