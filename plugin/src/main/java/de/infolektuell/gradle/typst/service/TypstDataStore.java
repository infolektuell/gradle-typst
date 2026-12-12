package de.infolektuell.gradle.typst.service;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.gradle.nativeplatform.platform.internal.DefaultNativePlatform;
import java.nio.file.Files;
import java.nio.file.Path;
import org.semver4j.Semver;

public class TypstDataStore {
    public enum OS {
        LINUX, MACOS, WINDOWS;

        @Override
        public String toString() {
            switch (this) {
                case LINUX -> { return "unknown-linux-musl"; }
                case MACOS -> { return "apple-darwin"; }
                case WINDOWS -> { return "pc-windows-msvc"; }
                default -> throw new IllegalStateException("Unexpected value: " + this);
            }
        }
    }

    public enum Arch {
        AARCH64, X64;

        @Override
        public String toString() {
            switch (this) {
                case AARCH64 -> { return "aarch64"; }
                case X64 -> { return "x86_64"; }
                default -> throw new IllegalStateException("Unexpected value: " + this);
            }
        }
        }
        public OS getOs() {
            final var currentOs = DefaultNativePlatform.getCurrentOperatingSystem();
            if (currentOs.isLinux()) {
                return OS.LINUX;
            } else if (currentOs.isMacOsX()) {
                return OS.MACOS;
            } else {
                return OS.WINDOWS;
            }
        }
        public Arch getArch() {
            final var currentArch = DefaultNativePlatform.getCurrentArchitecture();
            if (currentArch.isArm()) {
                return Arch.AARCH64;
            } else {
                return Arch.X64;
            }
        }

        public String getClassifier() {
        return getArch() + "-" + getOs();
        }
        public String getDependencyNotation(String version) {
        return String.format("%s:%s:%s@%s", "typst:typst", version, getClassifier(), getExtension());
        }

        public String getExtension() {
        return getOs().equals(OS.WINDOWS) ? "zip" : "tar.xz";
        }

        public String getExecutableName() {
        return getOs().equals(OS.WINDOWS) ? "typst.exe" : "typst";
        }

        public Path getDataDir() {
            final Path homeDir = Path.of(System.getProperty("user.home"));
            switch (getOs()) {
                case LINUX -> { return homeDir.resolve(".local/share"); }
                case MACOS -> { return homeDir.resolve("Library/Application Support"); }
                case WINDOWS -> { return Path.of(System.getenv("APPDATA")); }
                default -> throw new IllegalStateException("Unexpected value: " + getOs());
            }
        }

        public Path getCacheDir() {
            final Path homeDir = Path.of(System.getProperty("user.home"));
            switch (getOs()) {
                case LINUX -> { return homeDir.resolve(".cache"); }
                case MACOS -> { return homeDir.resolve("Library/Caches"); }
                case WINDOWS -> { return Path.of(System.getenv("LOCALAPPDATA")); }
                default -> throw new IllegalStateException("Unexpected value: " + getOs());
            }
        }

        public Path getPackageDir() {
        return getDataDir().resolve("typst/packages");
        }
    public Path getPackageCacheDir() {
        return getCacheDir().resolve("typst/packages");
    }
    public boolean hasPackages() { return Files.exists(getPackageDir()); }
    public Set<String> getSupportedImageFormats(String version) {
        final var base = Set.of("png", "jpg", "jpeg", "gif", "svg");
        final Set<String> formats = new HashSet<>(base);
        final var semver = Semver.parse(version);
        if (Objects.isNull(semver)) return formats;
        final var typst14 = Semver.of(0, 14, 0).build();
        if (semver.isGreaterThanOrEqualTo(typst14)) formats.add("webp");
        return formats;
    }
}
