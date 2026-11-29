package dev.shipit.demo

object Variant {
    const val LABEL = "fixed"
    const val SYMBOLS_NOTE =
        "Release build writes native-debug-symbols.zip. The device " +
            "tombstone is still raw; symbols are applied off-device " +
            "(Play Console, or ndk-stack on your machine)."
}
