package com.example.liquidlauncher.system

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.liquidlauncher.ui.components.liquidGlass

object ShizukuVpnController {

    fun listInstalledVpnPackages(): List<String> {
        val raw = PrivilegedSystemController.runPrivilegedCommand(
            "pm list packages | grep -E 'vpn|wireguard|openvpn|tailscale|cloudflare|warp'"
        )
        return raw.lines()
            .map { it.removePrefix("package:").trim() }
            .filter { it.isNotEmpty() && !it.contains("Shizuku") }
    }

    fun setAlwaysOnVpn(packageName: String, enabled: Boolean) {
        if (enabled) {
            PrivilegedSystemController.runPrivilegedCommand(
                "settings put secure always_on_vpn_app $packageName && settings put secure always_on_vpn_lockdown 0"
            )
        } else {
            PrivilegedSystemController.runPrivilegedCommand(
                "settings delete secure always_on_vpn_app"
            )
        }
    }
}

@Composable
fun ControlCenterVpnSwitcher() {
    val vpnApps = remember { ShizukuVpnController.listInstalledVpnPackages() }
    var activeVpn by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(24.dp), tintAlpha = 0.18f)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.VpnKey, contentDescription = "VPN", tint = Color(0xFF30D158))
            Text("VPN Switcher", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }

        if (vpnApps.isEmpty()) {
            Text(
                text = "No VPN clients detected",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        } else {
            vpnApps.forEach { pkg ->
                val isSelected = activeVpn == pkg
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val nextState = !isSelected
                            activeVpn = if (nextState) pkg else null
                            ShizukuVpnController.setAlwaysOnVpn(pkg, nextState)
                        }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pkg.substringAfterLast('.').uppercase(),
                        color = Color.White,
                        fontSize = 13.sp
                    )
                    Switch(
                        checked = isSelected,
                        onCheckedChange = { checked ->
                            activeVpn = if (checked) pkg else null
                            ShizukuVpnController.setAlwaysOnVpn(pkg, checked)
                        }
                    )
                }
            }
        }
    }
}
