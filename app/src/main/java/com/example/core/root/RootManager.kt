package com.example.core.root

import android.content.Context
import android.os.Build
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class RootStatus {
    ROOT_ACTIVE,
    POSSIBLY_UNLOCKABLE,
    LIKELY_LOCKED,
}

enum class ChrootMountState {
    UNMOUNTED,
    MOUNTED,
    GUI_RUNNING,
}

data class RootStep(
    val id: String,
    val title: String,
    val summary: String,
    val commandHint: String? = null,
    val isWarning: Boolean = false,
)

data class RootReadinessReport(
    val status: RootStatus,
    val manufacturer: String,
    val brand: String,
    val model: String,
    val deviceCode: String,
    val androidVersion: String,
    val apiLevel: Int,
    val kernelRelease: String,
    val isGkiKernel: Boolean,
    val flashLocked: String,
    val verifiedBootState: String,
    val vbmetaDeviceState: String,
    val slotSuffix: String,
    val patchTargetImage: String,
    val recommendedTool: String,
    val suPath: String?,
    val suGranted: Boolean,
    val compatibilityNote: String,
    val steps: List<RootStep>,
)

object RootManager {

    suspend fun inspect(context: Context): RootReadinessReport = withContext(Dispatchers.IO) {
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val brand = Build.BRAND.orEmpty()
        val model = Build.MODEL.orEmpty()
        val deviceCode = Build.DEVICE.orEmpty()
        val androidVer = Build.VERSION.RELEASE.orEmpty()
        val apiLevel = Build.VERSION.SDK_INT
        val kernelRelease = runCatching { Os.uname().release }.getOrDefault("unknown")

        val flashLocked = getProp("ro.boot.flash.locked")
        val verifiedBoot = getProp("ro.boot.verifiedbootstate")
        val vbmetaState = getProp("ro.boot.vbmeta.device_state")
        val slotSuffix = getProp("ro.boot.slot_suffix")
        val abUpdate = getProp("ro.build.ab_update")
        val isAbDevice = slotSuffix.isNotBlank() || abUpdate.equals("true", ignoreCase = true)

        val majorMinor = parseKernelMajorMinor(kernelRelease)
        val isGkiKernel = majorMinor != null && (
            majorMinor.first > 5 || (majorMinor.first == 5 && majorMinor.second >= 10)
            )
        val patchTargetImage = if (apiLevel >= 33 && isGkiKernel) "init_boot.img" else "boot.img"
        val recommendedTool = when {
            isGkiKernel -> "KernelSU / APatch (or Magisk)"
            else -> "Magisk"
        }

        val suPath = findSuBinary()
        val suGranted = suPath != null && verifySuAccess(suPath)

        val lowerBrand = "$manufacturer $brand".lowercase()
        val unlockabilityHint = classifyBrand(lowerBrand, flashLocked, vbmetaState)
        val status = when {
            suGranted -> RootStatus.ROOT_ACTIVE
            unlockabilityHint.first -> RootStatus.POSSIBLY_UNLOCKABLE
            else -> RootStatus.LIKELY_LOCKED
        }

        val steps = buildGuideSteps(
            manufacturer = manufacturer.ifBlank { "Android" },
            model = model.ifBlank { deviceCode },
            lowerBrand = lowerBrand,
            isAbDevice = isAbDevice,
            slotSuffix = slotSuffix,
            patchTargetImage = patchTargetImage,
            recommendedTool = recommendedTool,
            isGkiKernel = isGkiKernel,
        )

        RootReadinessReport(
            status = status,
            manufacturer = manufacturer,
            brand = brand,
            model = model,
            deviceCode = deviceCode,
            androidVersion = androidVer,
            apiLevel = apiLevel,
            kernelRelease = kernelRelease,
            isGkiKernel = isGkiKernel,
            flashLocked = flashLocked.ifBlank { "unknown" },
            verifiedBootState = verifiedBoot.ifBlank { "unknown" },
            vbmetaDeviceState = vbmetaState.ifBlank { "unknown" },
            slotSuffix = slotSuffix.ifBlank { "none (A-only)" },
            patchTargetImage = patchTargetImage,
            recommendedTool = recommendedTool,
            suPath = suPath,
            suGranted = suGranted,
            compatibilityNote = if (suGranted) {
                "Root access is verified via $suPath. LinCore can mount full native Linux chroot desktops with zero VM overhead."
            } else {
                unlockabilityHint.second
            },
            steps = steps,
        )
    }

    fun findSuBinary(): String? {
        val candidates = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/vendor/bin/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su",
            "/system/bin/.ext/.su",
        )
        return candidates.firstOrNull {
            runCatching { File(it).exists() && File(it).canExecute() }.getOrDefault(false)
        }
    }

    suspend fun verifySuAccess(suPath: String? = findSuBinary()): Boolean = withContext(Dispatchers.IO) {
        val su = suPath ?: return@withContext false
        runCatching {
            val proc = ProcessBuilder(su, "-c", "id").redirectErrorStream(true).start()
            val output = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            code == 0 && output.contains("uid=0")
        }.getOrDefault(false)
    }

    suspend fun runRootCommand(command: String): Result<String> = withContext(Dispatchers.IO) {
        val su = findSuBinary() ?: return@withContext Result.failure(IllegalStateException("No su binary found"))
        runCatching {
            val proc = ProcessBuilder(su, "-c", command).redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText()
            val exit = proc.waitFor()
            if (exit != 0) throw IllegalStateException("Exit $exit: ${out.trim().take(300)}")
            out
        }
    }

    suspend fun mountChroot(rootfsDir: File, hostDownloadsDir: File): Result<String> {
        val rf = rootfsDir.absolutePath.replace("'", "'\"'\"'")
        val dl = hostDownloadsDir.absolutePath.replace("'", "'\"'\"'")
        hostDownloadsDir.mkdirs()
        val script = """
            set -e
            RF='$rf'
            DL='$dl'
            mkdir -p "${'$'}RF/dev" "${'$'}RF/dev/pts" "${'$'}RF/dev/shm" "${'$'}RF/proc" "${'$'}RF/sys" "${'$'}RF/tmp" "${'$'}RF/root" "${'$'}RF/root/Downloads" "${'$'}RF/etc"
            mountpoint -q "${'$'}RF/dev" 2>/dev/null || mount --bind /dev "${'$'}RF/dev"
            mountpoint -q "${'$'}RF/dev/pts" 2>/dev/null || mount --bind /dev/pts "${'$'}RF/dev/pts"
            mountpoint -q "${'$'}RF/proc" 2>/dev/null || mount -t proc proc "${'$'}RF/proc"
            mountpoint -q "${'$'}RF/sys" 2>/dev/null || mount -t sysfs sysfs "${'$'}RF/sys"
            mountpoint -q "${'$'}RF/dev/shm" 2>/dev/null || mount -t tmpfs -o size=256M tmpfs "${'$'}RF/dev/shm"
            mountpoint -q "${'$'}RF/root/Downloads" 2>/dev/null || mount --bind "${'$'}DL" "${'$'}RF/root/Downloads"
            printf 'nameserver 1.1.1.1\nnameserver 8.8.8.8\n' > "${'$'}RF/etc/resolv.conf"
            printf '127.0.0.1 localhost lincore\n::1 localhost ip6-localhost\n' > "${'$'}RF/etc/hosts"
            echo "MOUNTED_OK"
        """.trimIndent()
        return runRootCommand(script)
    }

    suspend fun unmountChroot(rootfsDir: File): Result<String> {
        val rf = rootfsDir.absolutePath.replace("'", "'\"'\"'")
        val script = """
            RF='$rf'
            # Stop any VNC server running inside this rootfs first
            chroot "${'$'}RF" /bin/sh -c 'pkill -f Xvnc 2>/dev/null || true; pkill -f vncserver 2>/dev/null || true; pkill -f xfce4-session 2>/dev/null || true' 2>/dev/null || true
            umount -l "${'$'}RF/root/Downloads" 2>/dev/null || true
            umount -l "${'$'}RF/dev/shm" 2>/dev/null || true
            umount -l "${'$'}RF/dev/pts" 2>/dev/null || true
            umount -l "${'$'}RF/sys" 2>/dev/null || true
            umount -l "${'$'}RF/proc" 2>/dev/null || true
            umount -l "${'$'}RF/dev" 2>/dev/null || true
            echo "UNMOUNTED_OK"
        """.trimIndent()
        return runRootCommand(script)
    }

    suspend fun isChrootMounted(rootfsDir: File): Boolean = withContext(Dispatchers.IO) {
        val rf = rootfsDir.absolutePath.replace("'", "'\"'\"'")
        runRootCommand("mountpoint -q '$rf/proc' && echo YES || echo NO")
            .getOrNull()?.contains("YES") == true
    }

    fun buildGuiBootstrapCommand(rootfsDir: File, packageManager: String): String {
        val rf = rootfsDir.absolutePath.replace("'", "'\"'\"'")
        val installBlock = if (packageManager == "apt") {
            """
            export DEBIAN_FRONTEND=noninteractive
            apt-get update && apt-get install -y xfce4 xfce4-terminal dbus-x11 tigervnc-standalone-server xterm curl ca-certificates
            """.trimIndent()
        } else {
            """
            apk update && apk add xfce4 xfce4-terminal dbus tigervnc xterm ttf-dejavu font-noto curl ca-certificates
            """.trimIndent()
        }
        return """
            su -c "chroot '$rf' /usr/bin/env -i HOME=/root TERM=xterm-256color PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin LANG=C.UTF-8 /bin/sh -c '
              $installBlock
              mkdir -p /root/.vnc
              printf \"#!/bin/sh\nunset SESSION_MANAGER\nunset DBUS_SESSION_BUS_ADDRESS\nexec startxfce4 &\n\" > /root/.vnc/xstartup
              chmod +x /root/.vnc/xstartup
              echo \"=== On-Device XFCE4 Desktop Installed! ===\"
            '"
        """.trimIndent()
    }

    fun buildStartVncScript(rootfsDir: File, displayNum: Int = 1, geometry: String = "1920x1080"): String {
        val rf = rootfsDir.absolutePath.replace("'", "'\"'\"'")
        return """
            RF='$rf'
            mkdir -p "${'$'}RF/tmp/.X11-unix" "${'$'}RF/root/.vnc"
            chmod 1777 "${'$'}RF/tmp/.X11-unix" 2>/dev/null || true
            chroot "${'$'}RF" /usr/bin/env -i HOME=/root USER=root DISPLAY=:$displayNum PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin LANG=C.UTF-8 /bin/sh -c '
              if [ ! -x /root/.vnc/xstartup ]; then
                printf "#!/bin/sh\nunset SESSION_MANAGER\nunset DBUS_SESSION_BUS_ADDRESS\nexec startxfce4 &\n" > /root/.vnc/xstartup
                chmod +x /root/.vnc/xstartup
              fi
              rm -f /tmp/.X$displayNum-lock /tmp/.X11-unix/X$displayNum 2>/dev/null || true
              if command -v vncserver >/dev/null 2>&1; then
                vncserver -kill :$displayNum >/dev/null 2>&1 || true
                vncserver :$displayNum -geometry $geometry -depth 24 -SecurityTypes None -localhost yes --I-KNOW-THIS-IS-INSECURE
              elif command -v Xvnc >/dev/null 2>&1; then
                Xvnc :$displayNum -geometry $geometry -depth 24 -SecurityTypes None -localhost &
                sleep 1
                DISPLAY=:$displayNum dbus-launch startxfce4 >/root/.vnc/xfce.log 2>&1 &
              else
                echo "VNC_MISSING"
                exit 2
              fi
              echo "VNC_STARTED"
            '
        """.trimIndent()
    }

    private fun classifyBrand(lowerBrand: String, flashLocked: String, vbmetaState: String): Pair<Boolean, String> {
        if (flashLocked == "0" || vbmetaState.equals("unlocked", ignoreCase = true)) {
            return true to "Your bootloader appears already unlocked. You can install Magisk or KernelSU directly to enable full native chroot."
        }
        return when {
            lowerBrand.contains("pixel") || lowerBrand.contains("google") ->
                true to "Google Pixel devices generally support official bootloader unlocking and easy boot/init_boot patching (unless carrier-locked)."
            lowerBrand.contains("oneplus") ->
                true to "OnePlus devices generally allow fastboot bootloader unlocking (non-carrier variants)."
            lowerBrand.contains("nothing") ->
                true to "Nothing devices support standard fastboot bootloader unlocking."
            lowerBrand.contains("motorola") || lowerBrand.contains("moto") ->
                true to "Many Motorola devices allow unlocking via Motorola's official bootloader unlock portal."
            lowerBrand.contains("xiaomi") || lowerBrand.contains("redmi") || lowerBrand.contains("poco") ->
                true to "Xiaomi/Redmi/POCO devices support unlocking through Xiaomi's official unlock tool (waiting period may apply)."
            lowerBrand.contains("samsung") ->
                false to "Samsung US/carrier models usually block bootloader unlocking; international Exynos models may vary. You can safely continue without root."
            lowerBrand.contains("huawei") || lowerBrand.contains("honor") ->
                false to "Huawei/Honor generally block official bootloader unlocking. Continuing without root is recommended."
            lowerBrand.contains("oppo") || lowerBrand.contains("vivo") || lowerBrand.contains("realme") ->
                false to "Many OPPO/vivo/Realme models restrict bootloader unlocking depending on region. You can safely continue without root."
            else ->
                true to "Check whether Developer Options -> OEM Unlocking is available on your device. If restricted, continue without root."
        }
    }

    private fun buildGuideSteps(
        manufacturer: String,
        model: String,
        lowerBrand: String,
        isAbDevice: Boolean,
        slotSuffix: String,
        patchTargetImage: String,
        recommendedTool: String,
        isGkiKernel: Boolean,
    ): List<RootStep> {
        val brandNote = when {
            lowerBrand.contains("xiaomi") || lowerBrand.contains("redmi") || lowerBrand.contains("poco") ->
                "Bind your Mi Account in Developer Options → Mi Unlock Status and run Xiaomi's official unlock tool on a PC."
            lowerBrand.contains("motorola") || lowerBrand.contains("moto") ->
                "Fetch your unlock data with fastboot and request your official unlock key from Motorola's portal."
            else ->
                "Boot into bootloader mode and unlock using Android Platform Tools on a computer."
        }
        return listOf(
            RootStep(
                id = "backup",
                title = "Back Up All Personal Data",
                summary = "Unlocking your bootloader performs a full factory reset on $manufacturer $model. Save photos, messages, and files off the phone first. Banking/Play Integrity apps may also detect root.",
                isWarning = true,
            ),
            RootStep(
                id = "dev_opts",
                title = "Enable Developer Options & OEM Unlocking",
                summary = "Open Android Settings → About Phone → tap Build Number 7 times. Then open Developer Options and turn on both OEM Unlocking and USB Debugging. If OEM Unlocking is greyed out, your phone cannot be unlocked—skip root safely.",
            ),
            RootStep(
                id = "unlock",
                title = "Unlock Bootloader via PC (Fastboot)",
                summary = brandNote,
                commandHint = "adb reboot bootloader && fastboot flashing unlock",
            ),
            RootStep(
                id = "extract_img",
                title = "Obtain Exact Stock $patchTargetImage",
                summary = "Download the exact factory firmware matching your current Android build for $model and extract `$patchTargetImage`. Detected partition layout: ${if (isAbDevice) "A/B (slot $slotSuffix)" else "A-only"}.",
            ),
            RootStep(
                id = "patch",
                title = "Patch with $recommendedTool",
                summary = if (isGkiKernel) {
                    "Your kernel supports modern GKI rooting. Install the official Magisk, KernelSU, or APatch manager app, select `$patchTargetImage`, and patch it to produce the rooted image."
                } else {
                    "Install the official Magisk manager app on your phone, tap Install → Select and Patch a File, and choose `$patchTargetImage`."
                },
            ),
            RootStep(
                id = "flash",
                title = "Flash Patched Image & Reboot",
                summary = "Copy the patched image to your computer and flash it in fastboot mode, then reboot normally and grant root when prompted.",
                commandHint = "fastboot flash ${patchTargetImage.removeSuffix(".img")} patched_${patchTargetImage} && fastboot reboot",
            ),
            RootStep(
                id = "verify",
                title = "Verify Root Inside LinCore",
                summary = "Reopen LinCore and tap 'Re-Check Root Access' below. Once granted, full-speed on-device chroot desktops (XFCE4) and direct CPU/GPU governor controls unlock automatically!",
            ),
        )
    }

    private fun getProp(name: String): String = runCatching {
        val proc = ProcessBuilder("/system/bin/getprop", name).redirectErrorStream(true).start()
        val out = proc.inputStream.bufferedReader().readText().trim()
        proc.waitFor()
        out
    }.getOrDefault("")

    private fun parseKernelMajorMinor(release: String): Pair<Int, Int>? {
        val parts = release.split(".")
        val maj = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val min = parts.getOrNull(1)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: return null
        return maj to min
    }
}
