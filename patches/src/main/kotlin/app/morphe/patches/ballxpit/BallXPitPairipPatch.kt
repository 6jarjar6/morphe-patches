package app.morphe.patches.ballxpit

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import app.morphe.patches.shared.Constants
import java.util.logging.Logger

/**
 * Pairip license bypass for BALL x PIT.
 *
 * The app ships with Pairip (com.pairip.*): the Application class is
 * com.pairip.application.Application, whose static initializer runs
 * StartupLauncher.launch() (hands the encrypted startup program
 * assets/DXd03R4TUmyrSeBc to VMRunner), and attachBaseContext() calls
 * SignatureCheck.verifyIntegrity() (APK signing certificate allowlist, throws
 * SignatureTamperedException on mismatch) followed by LicenseClient.checkLicense().
 *
 * The developer allowlist already includes the Morphe signing key, so patches
 * signed by Morphe Manager launch without this. This patch exists for
 * sideloading under a custom key, or when the licensing service check
 * misbehaves on-device.
 *
 * Fingerprint misses are warnings, not failures: a newer build that renames or
 * re-signs the Pairip glue would not break the bundle, it would just log that
 * no bypass applied.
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

        PairipSignatureCheckVerifyIntegrityFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "SignatureCheck.verifyIntegrity"
        }
        PairipLicenseClientCheckLicenseFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "LicenseClient.checkLicense"
        }
        PairipStartupLauncherLaunchFingerprint.methodOrNull?.let {
            it.returnEarly()
            applied += "StartupLauncher.launch"
        }

        if (applied.isEmpty()) {
            logger.warning(
                "No Pairip license methods matched — nothing was bypassed. " +
                "If the patched app still demands a license, this build changed."
            )
        } else {
            logger.info("Pairip bypass applied: ${applied.joinToString()}")
        }
    }
}