package com.example.ui.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Account
import com.example.model.UserRole

@Composable
fun AdminHomeTab(
    adminAccount: Account,
    onOpenAccounts: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenFaceEnroll: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenG7kaih: () -> Unit,
    onOpenSettings: () -> Unit,
    onPreviewRole: (UserRole) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Panel Manajemen Sekolah",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primaryContainer
                    )
                    Text(
                        adminAccount.fullName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "UPT SMPN 3 Ponggok • ${adminAccount.email}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primaryContainer
                    )
                }
            }
        }

        item {
            Text(
                "Menu Manajemen Utama",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminMenuCard(
                        title = "Kelola Akun",
                        subtitle = "5 Peran, Excel & Kartu",
                        icon = Icons.Filled.ManageAccounts,
                        modifier = Modifier.weight(1f).testTag("admin_menu_accounts"),
                        onClick = onOpenAccounts
                    )
                    AdminMenuCard(
                        title = "Presensi & Mesin",
                        subtitle = "Wajah, Barcode, LAN",
                        icon = Icons.Filled.QrCodeScanner,
                        modifier = Modifier.weight(1f).testTag("admin_menu_attendance"),
                        onClick = onOpenAttendance
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminMenuCard(
                        title = "Biometrik Wajah",
                        subtitle = "Rekam Wajah Siswa",
                        icon = Icons.Filled.Face,
                        modifier = Modifier.weight(1f).testTag("admin_menu_face"),
                        onClick = onOpenFaceEnroll
                    )
                    AdminMenuCard(
                        title = "Izin & Koreksi",
                        subtitle = "Verifikasi KK & Surat",
                        icon = Icons.Filled.Badge,
                        modifier = Modifier.weight(1f).testTag("admin_menu_history"),
                        onClick = onOpenHistory
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminMenuCard(
                        title = "G7KAIH & Pesan",
                        subtitle = "Pantau & Pengingat",
                        icon = Icons.AutoMirrored.Filled.Send,
                        modifier = Modifier.weight(1f).testTag("admin_menu_g7kaih"),
                        onClick = onOpenG7kaih
                    )
                    AdminMenuCard(
                        title = "Pengaturan",
                        subtitle = "Geofence, Salat, Menu",
                        icon = Icons.Filled.Settings,
                        modifier = Modifier.weight(1f).testTag("admin_menu_settings"),
                        onClick = onOpenSettings
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Visibility,
                            contentDescription = "Mode Pratinjau Peran",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                "Mode Pratinjau Peran",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Tinjau langsung tampilan kerja peran lain tanpa keluar dari akun Admin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onPreviewRole(UserRole.WALI_KELAS) },
                            modifier = Modifier.weight(1f).testTag("preview_wali_kelas")
                        ) { Text("Wali Kelas") }
                        FilledTonalButton(
                            onClick = { onPreviewRole(UserRole.GURU_BK) },
                            modifier = Modifier.weight(1f).testTag("preview_guru_bk")
                        ) { Text("Guru BK") }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onPreviewRole(UserRole.PERPUSTAKAAN) },
                            modifier = Modifier.weight(1f).testTag("preview_perpustakaan")
                        ) { Text("Perpustakaan") }
                        FilledTonalButton(
                            onClick = { onPreviewRole(UserRole.SISWA) },
                            modifier = Modifier.weight(1f).testTag("preview_siswa")
                        ) { Text("Siswa") }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMenuCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
