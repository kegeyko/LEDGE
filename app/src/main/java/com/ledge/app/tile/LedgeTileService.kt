package com.ledge.app.tile

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.ledge.app.LedgeApplication
import com.ledge.app.ble.ConnectionStatus

class LedgeTileService : TileService() {

    private val bleManager by lazy { (application as LedgeApplication).bleManager }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val state = bleManager.state.value
        if (state.isConnected) {
            bleManager.togglePower()
        } else {
            bleManager.autoConnectLastDevice()
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val s = bleManager.state.value
        when (s.connectionStatus) {
            ConnectionStatus.CONNECTED -> {
                tile.state = if (s.isPowerOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                tile.label = "LEDGE"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = if (s.isPowerOn) "Açık" else "Kapalı"
                }
            }
            ConnectionStatus.CONNECTING, ConnectionStatus.RECONNECTING -> {
                tile.state = Tile.STATE_UNAVAILABLE
                tile.label = "LEDGE"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Bağlanıyor..."
                }
            }
            ConnectionStatus.DISCONNECTED -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "LEDGE"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Bağlan"
                }
            }
        }
        tile.updateTile()
    }
}
