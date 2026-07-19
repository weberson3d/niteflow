package com.niteflow.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.niteflow.app.ui.theme.NiteflowAccent
import com.niteflow.app.ui.theme.NiteflowBackground
import com.niteflow.app.ui.theme.NiteflowTextMuted
import com.niteflow.app.ui.theme.PresenceBlue

/**
 * Tela de gate que bloqueia o uso do app até a permissão de localização
 * ser concedada. Como a feature principal do Niteflow é "o que está perto de
 * você", a localização é pré-requisito — sem ela não há distância real nem
 * detecção de presença.
 *
 * Fluxo:
 *  1. Pede FINE + COARSE juntos.
 *  2. Se conceder, o [MainActivity] recompõe e mostra o app (o background
 *     location é pedido depois, num fluxo dedicado, pois o Android exige isso).
 *  3. Se negar permanentemente, mostra botão "Abrir configurações".
 */
@Composable
fun LocationPermissionGate(onGranted: () -> Unit) {
    val context = LocalContext.current
    var deniedPermanently by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) onGranted()
        // O MainActivity recompõe checando hasLocationPermission; se ainda não
        // foi concedida, marcamos como negada permanentemente (segunda negativa
        // esconde o diálogo do sistema).
        deniedPermanently = !granted && !LocationClient.hasLocationPermission(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NiteflowBackground)
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Ícone de localização em destaque
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(PresenceBlue.copy(alpha = 0.14f))
                .border(1.5.dp, PresenceBlue.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.LocationOn,
                contentDescription = null,
                tint = PresenceBlue,
                modifier = Modifier.size(44.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Ativar localização",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFF2F1ED),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "O Niteflow mostra os lugares perto de você e detecta onde " +
                "você está. Precisamos da sua localização pra isso funcionar de verdade.",
            style = MaterialTheme.typography.bodyMedium,
            color = NiteflowTextMuted,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(32.dp))

        Surface(
            color = NiteflowAccent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
        ) {
            Text(
                text = "Permitir localização",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = NiteflowBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
            )
        }

        if (deniedPermanently) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Você negou a permissão. Toque abaixo pra abrir as " +
                    "configurações e ativar a localização manualmente.",
                style = MaterialTheme.typography.bodySmall,
                color = NiteflowTextMuted,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = Color(0xFF1F2630),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    }
            ) {
                Text(
                    text = "Abrir configurações",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFF2F1ED),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp)
                )
            }
        }
    }
}
