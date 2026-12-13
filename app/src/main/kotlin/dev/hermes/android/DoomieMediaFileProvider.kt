package dev.hermes.android

import androidx.core.content.FileProvider

/**
 * Dedicated FileProvider for sharing/opening server-fetched chat media files
 * without colliding with :core:updater's FileProvider manifest entry.
 */
class DoomieMediaFileProvider : FileProvider()
