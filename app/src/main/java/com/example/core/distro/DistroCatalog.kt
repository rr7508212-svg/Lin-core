package com.example.core.distro

import com.example.core.kernel.KernelTelemetry

data class DistroTemplate(
    val id: String,
    val name: String,
    val version: String,
    val summary: String,
    val packageManager: String,
    val approxSizeLabel: String,
    val accentHex: Long,
    val downloadUrlProvider: (abi: String) -> String,
    val supportedArchLabel: (abi: String) -> String,
)

object DistroCatalog {
    val templates: List<DistroTemplate> = listOf(
        DistroTemplate(
            id = "alpine-3.21",
            name = "Alpine Linux",
            version = "3.21.3",
            summary = "Ultra-lean musl + BusyBox rootfs with apk package manager. Ideal for fast native chroot or PRoot.",
            packageManager = "apk",
            approxSizeLabel = "~3.6 MB",
            accentHex = 0xFF38BDF8,
            downloadUrlProvider = { abi ->
                val arch = KernelTelemetry.mapToAlpineArch(abi)
                "https://dl-cdn.alpinelinux.org/alpine/v3.21/releases/$arch/alpine-minirootfs-3.21.3-$arch.tar.gz"
            },
            supportedArchLabel = { abi -> KernelTelemetry.mapToAlpineArch(abi) },
        ),
        DistroTemplate(
            id = "alpine-3.20",
            name = "Alpine Linux LTS",
            version = "3.20.6",
            summary = "Stable long-term support Alpine minirootfs with minimal footprint and full POSIX shell environment.",
            packageManager = "apk",
            approxSizeLabel = "~3.4 MB",
            accentHex = 0xFF2DD4BF,
            downloadUrlProvider = { abi ->
                val arch = KernelTelemetry.mapToAlpineArch(abi)
                "https://dl-cdn.alpinelinux.org/alpine/v3.20/releases/$arch/alpine-minirootfs-3.20.6-$arch.tar.gz"
            },
            supportedArchLabel = { abi -> KernelTelemetry.mapToAlpineArch(abi) },
        ),
        DistroTemplate(
            id = "ubuntu-24.04",
            name = "Ubuntu Base",
            version = "24.04.2 LTS",
            summary = "Official Canonical Ubuntu Noble base filesystem with GNU userland, systemd-free core, and apt.",
            packageManager = "apt",
            approxSizeLabel = "~29 MB",
            accentHex = 0xFFF59E0B,
            downloadUrlProvider = { abi ->
                val arch = KernelTelemetry.mapToUbuntuArch(abi)
                "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.2-base-$arch.tar.gz"
            },
            supportedArchLabel = { abi -> KernelTelemetry.mapToUbuntuArch(abi) },
        ),
    )

    fun findById(id: String): DistroTemplate? = templates.firstOrNull { it.id == id }
}
