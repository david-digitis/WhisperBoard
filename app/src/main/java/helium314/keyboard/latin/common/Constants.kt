// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.common

object Links {
    const val DICTIONARY_URL = "https://codeberg.org/Helium314/aosp-dictionaries"
    const val DICTIONARY_DOWNLOAD_SUFFIX = "/raw/branch/main/"
    const val DICTIONARY_NORMAL_SUFFIX = "dictionaries/"
    const val DICTIONARY_EXPERIMENTAL_SUFFIX = "dictionaries_experimental/"
    const val DICTIONARY_EMOJI_CLDR_SUFFIX = "emoji_cldr_signal_dictionaries/"
    const val GITHUB = "https://github.com/Helium314/HeliBoard"
    const val LICENSE = "$GITHUB/blob/main/LICENSE"
    const val LAYOUT_WIKI_URL = "$GITHUB/wiki/2.-Layouts"
    const val WIKI_URL = "$GITHUB/wiki"
    const val CUSTOM_LAYOUTS = "$GITHUB/discussions/categories/custom-layout"
    const val CUSTOM_COLORS = "$GITHUB/discussions/categories/custom-colors"
    // WhisperBoard fork: the only source the in-app updater will ever download from
    const val WHISPERBOARD_GITHUB = "https://github.com/david-digitis/WhisperBoard"
    const val WHISPERBOARD_RELEASES = "$WHISPERBOARD_GITHUB/releases"
    const val WHISPERBOARD_LATEST_RELEASE_API = "https://api.github.com/repos/david-digitis/WhisperBoard/releases/latest"
}

val combiningRange = 0x300..0x35b
