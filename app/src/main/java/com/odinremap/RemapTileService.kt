package com.odinremap

import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import java.util.concurrent.Executors

/** Quick Settings tile: tap to cycle through saved profiles, long-press to edit them. */
class RemapTileService : TileService() {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onStartListening() = refresh()

    override fun onClick() {
        worker.execute {
            try {
                val profiles = ButtonSettings.loadProfiles(this)
                val (m1, m2) = ButtonSettings.read()
                val next = (ButtonSettings.matchIndex(profiles, m1, m2) + 1) % profiles.size
                ButtonSettings.apply(profiles[next])
                main.post { show(profiles[next].name, profiles[next]) }
            } catch (e: Exception) {
                main.post { showError(e) }
            }
        }
    }

    private fun refresh() {
        worker.execute {
            try {
                val profiles = ButtonSettings.loadProfiles(this)
                val (m1, m2) = ButtonSettings.read()
                val i = ButtonSettings.matchIndex(profiles, m1, m2)
                val current = Profile("", m1 ?: -1, m2 ?: -1)
                val name = if (i >= 0) profiles[i].name
                    else "${ButtonSettings.label(current.m1)} / ${ButtonSettings.label(current.m2)}"
                main.post { show(name, current) }
            } catch (e: Exception) {
                main.post { showError(e) }
            }
        }
    }

    private fun show(name: String, p: Profile) {
        val tile = qsTile ?: return
        val off = p.m1 == ButtonSettings.NONE && p.m2 == ButtonSettings.NONE
        tile.state = if (off) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = getString(R.string.tile_label)
        tile.subtitle = name
        tile.updateTile()
    }

    private fun showError(e: Exception) {
        qsTile?.apply {
            state = Tile.STATE_UNAVAILABLE
            subtitle = "Unavailable"
            updateTile()
        }
        Toast.makeText(this, e.message ?: e.toString(), Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
