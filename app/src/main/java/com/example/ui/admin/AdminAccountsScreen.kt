package com.example.ui.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.Account
import com.example.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.StudentCardDialog
import com.example.util.BarcodeAndPdfUtils
import com.example.util.SpreadsheetHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ImportPreviewRow(
    val rowNumber: Int,
    val fullName: String,
    val email: String,
    val username: String,
    val password: String,
    val role: UserRole,
    val nisnOrNip: String,
    val className: String,
    val religion: String,
    val error: String?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAccountsScreen(
    accounts: List<Account>,
    bootstrapAdminEmail: String,
    onSaveAccount: (Account, String?) -> Unit,
    onBulkImport: (List<Pair<Account, String>>) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val roleTabs = listOf(
        UserRole.SISWA,
        UserRole.WALI_KELAS,
        UserRole.GURU_BK,
        UserRole.PERPUSTAKAAN,
        UserRole.ADMIN
    )
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val selectedRole = roleTabs[selectedTabIndex]

    var searchQuery by remember { mutableStateOf("") }
    var selectedClassFilter by remember { mutableStateOf("SEMUA") }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var cardStudent by remember { mutableStateOf<Account?>(null) }
    var confirmDeleteAccount by remember { mutableStateOf<Account?>(null) }

    // Bulk import dialog state
    var showImportDialog by remember { mutableStateOf(false) }
    var importLoading by remember { mutableStateOf(false) }
    var importDialogError by remember { mutableStateOf<String?>(null) }
    var importPreviewRows by remember { mutableStateOf<List<ImportPreviewRow>>(emptyList()) }

    val importPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        showImportDialog = true
        importLoading = true
        importDialogError = null
        importPreviewRows = emptyList()
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                SpreadsheetHelper.parseSpreadsheet(context, uri)
            }
            importLoading = false
            parsed.onSuccess { rows ->
                if (rows.size < 2) {
                    importDialogError = "File tidak berisi baris data (minimal header + 1 baris)."
                } else {
                    val dataRows = rows.drop(1)
                    importPreviewRows = dataRows.mapIndexed { idx, cols ->
                        val name = cols.getOrNull(0).orEmpty().trim()
                        val email = cols.getOrNull(1).orEmpty().trim().lowercase()
                        val uname = cols.getOrNull(2).orEmpty().trim()
                        val pass = cols.getOrNull(3).orEmpty().trim()
                        val roleRaw = cols.getOrNull(4).orEmpty().trim().uppercase()
                        val nisn = cols.getOrNull(5).orEmpty().trim()
                        val cls = cols.getOrNull(6).orEmpty().trim()
                        val rel = cols.getOrNull(7).orEmpty().trim().ifBlank { "Islam" }

                        val parsedRole = UserRole.entries.firstOrNull { it.name == roleRaw }
                        val err = when {
                            name.isBlank() -> "Nama kosong"
                            !email.contains("@") -> "Email tidak valid"
                            uname.length < 3 -> "Username < 3 karakter"
                            pass.length < 6 -> "Kata sandi < 6 karakter"
                            parsedRole == null -> "Peran '$roleRaw' tidak valid"
                            parsedRole == UserRole.SISWA && nisn.isBlank() -> "NISN siswa wajib diisi"
                            else -> null
                        }
                        ImportPreviewRow(
                            rowNumber = idx + 2,
                            fullName = name,
                            email = email,
                            username = uname,
                            password = pass,
                            role = parsedRole ?: UserRole.SISWA,
                            nisnOrNip = nisn,
                            className = cls,
                            religion = rel,
                            error = err
                        )
                    }
                }
            }.onFailure { err ->
                importDialogError = err.message ?: "Gagal membaca file."
            }
        }
    }

    val filteredAccounts = remember(accounts, selectedRole, searchQuery, selectedClassFilter) {
        accounts.filter { acc ->
            acc.userRole == selectedRole &&
                (selectedClassFilter == "SEMUA" || acc.className.equals(selectedClassFilter, ignoreCase = true)) &&
                (searchQuery.isBlank() ||
                    acc.fullName.contains(searchQuery, ignoreCase = true) ||
                    acc.nisnOrNip.contains(searchQuery, ignoreCase = true) ||
                    acc.email.contains(searchQuery, ignoreCase = true) ||
                    acc.username.contains(searchQuery, ignoreCase = true))
        }
    }

    val availableClasses = remember(accounts) {
        listOf("SEMUA") + accounts
            .filter { it.userRole == UserRole.SISWA && it.className.isNotBlank() }
            .map { it.className }
            .distinct()
            .sorted()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kelola Akun Sekolah") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("add_account_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah Akun")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTabIndex, edgePadding = 12.dp) {
                roleTabs.forEachIndexed { idx, role ->
                    Tab(
                        selected = selectedTabIndex == idx,
                        onClick = { selectedTabIndex = idx },
                        text = { Text(role.label) }
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama, NISN/NIP, email, atau username...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("account_search_input")
                )

                // Excel template, bulk import, and mass PDF card export toolbar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val headers = listOf("NamaLengkap", "Email", "Username", "KataSandi", "Peran", "NISN_NIP", "Kelas", "Agama")
                            val sampleRows = listOf(
                                listOf("Contoh Siswa", "contoh.siswa@smp.belajar.id", "siswa001", "Smpn3#2026", "SISWA", "0098765432", "7A", "Islam")
                            )
                            val file = SpreadsheetHelper.exportXlsx(
                                context,
                                "template_akun_smpn3.xlsx",
                                "TemplateAkun",
                                headers,
                                sampleRows
                            )
                            BarcodeAndPdfUtils.shareFile(
                                context,
                                file,
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "Unduh Template Excel (.xlsx)"
                            )
                            onFeedback("Template Excel kolom Teks (.xlsx) siap dibagikan/disimpan.")
                        },
                        modifier = Modifier.weight(1f).testTag("export_account_template_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Template")
                    }

                    OutlinedButton(
                        onClick = {
                            importPicker.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("import_accounts_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Impor")
                    }

                    if (selectedRole == UserRole.SISWA) {
                        Button(
                            onClick = {
                                val targetStudents = filteredAccounts
                                val clsLabel = if (selectedClassFilter == "SEMUA") "semua" else selectedClassFilter
                                val file = BarcodeAndPdfUtils.exportStudentCardsPdf(
                                    context,
                                    targetStudents,
                                    "kartu_siswa_${clsLabel}.pdf"
                                )
                                BarcodeAndPdfUtils.shareFile(context, file, "application/pdf", "Ekspor Kartu Siswa PDF")
                                onFeedback("PDF kartu massal (${targetStudents.size} siswa) dibuat.")
                            },
                            modifier = Modifier.weight(1f).testTag("export_mass_cards_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Kartu PDF")
                        }
                    }
                }

                if (selectedRole == UserRole.SISWA && availableClasses.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = selectedClassFilter == cls,
                                onClick = { selectedClassFilter = cls },
                                label = { Text(if (cls == "SEMUA") "Semua Kelas" else "Kelas $cls") }
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredAccounts.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Belum Ada Akun ${selectedRole.label}",
                            subtitle = "Tekan tombol + untuk menambah akun atau impor massal dari Excel/CSV."
                        )
                    }
                } else {
                    items(filteredAccounts, key = { it.id }) { acc ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(acc.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${acc.email} • @${acc.username}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(
                                        text = if (acc.active) "Aktif" else "Nonaktif",
                                        tone = if (acc.active) "SUCCESS" else "ERROR"
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        buildString {
                                            if (acc.nisnOrNip.isNotBlank()) append("ID: ${acc.nisnOrNip}")
                                            if (acc.className.isNotBlank()) append(" • Kelas ${acc.className}")
                                            if (acc.googleLinked) append(" • Google Tertaut")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (acc.userRole == UserRole.SISWA) {
                                        TextButton(onClick = { cardStudent = acc }) {
                                            Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Kartu & Barcode")
                                        }
                                    }
                                    if (!acc.email.equals(bootstrapAdminEmail, ignoreCase = true)) {
                                        Switch(
                                            checked = acc.active,
                                            onCheckedChange = { checked ->
                                                onSaveAccount(acc.copy(active = checked), null)
                                            }
                                        )
                                    }
                                    IconButton(onClick = { editingAccount = acc }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit Akun")
                                    }
                                    if (!acc.email.equals(bootstrapAdminEmail, ignoreCase = true)) {
                                        IconButton(onClick = { confirmDeleteAccount = acc }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Hapus Akun", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingAccount != null) {
        AccountEditorDialog(
            initial = editingAccount,
            defaultRole = selectedRole,
            onDismiss = {
                showCreateDialog = false
                editingAccount = null
            },
            onSave = { acc, rawPass ->
                onSaveAccount(acc, rawPass)
                showCreateDialog = false
                editingAccount = null
            }
        )
    }

    cardStudent?.let { stu ->
        StudentCardDialog(
            student = stu,
            onDismiss = { cardStudent = null },
            onFeedback = onFeedback
        )
    }

    confirmDeleteAccount?.let { acc ->
        AlertDialog(
            onDismissRequest = { confirmDeleteAccount = null },
            title = { Text("Hapus Akun?") },
            text = { Text("Akun ${acc.fullName} (${acc.email}) akan dihapus permanen.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteAccount(acc.id)
                    confirmDeleteAccount = null
                }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAccount = null }) { Text("Batal") }
            }
        )
    }

    if (showImportDialog) {
        val validRows = importPreviewRows.filter { it.error == null }
        val errorRows = importPreviewRows.filter { it.error != null }
        AlertDialog(
            onDismissRequest = { if (!importLoading) showImportDialog = false },
            title = { Text("Pratinjau Impor Akun Massal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (importLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Text("Memproses file Excel / CSV...")
                        }
                    } else if (!importDialogError.isNullOrBlank()) {
                        Text(importDialogError!!, color = MaterialTheme.colorScheme.error)
                    } else {
                        Text(
                            "Valid: ${validRows.size} baris • Bermasalah: ${errorRows.size} baris",
                            style = MaterialTheme.typography.titleSmall
                        )
                        LazyColumn(
                            modifier = Modifier.height(240.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(importPreviewRows) { row ->
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (row.error == null) {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        } else {
                                            MaterialTheme.colorScheme.errorContainer
                                        }
                                    )
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                        Text(
                                            "Baris ${row.rowNumber}: ${row.fullName.ifBlank { "(Tanpa Nama)" }} (${row.role.label})",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            "${row.email} • ID: ${row.nisnOrNip} • Kelas ${row.className}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        row.error?.let {
                                            Text("Error: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toSave = validRows.map { row ->
                            Account(
                                email = row.email,
                                username = row.username,
                                fullName = row.fullName,
                                role = row.role.name,
                                nisnOrNip = row.nisnOrNip,
                                className = row.className,
                                religion = row.religion,
                                active = true,
                                mustChangeCredentials = true
                            ) to row.password
                        }
                        onBulkImport(toSave)
                        showImportDialog = false
                    },
                    enabled = !importLoading && validRows.isNotEmpty()
                ) {
                    Text("Impor ${validRows.size} Akun")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun AccountEditorDialog(
    initial: Account?,
    defaultRole: UserRole,
    onDismiss: () -> Unit,
    onSave: (Account, String?) -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName.orEmpty()) }
    var email by remember { mutableStateOf(initial?.email.orEmpty()) }
    var username by remember { mutableStateOf(initial?.username.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(initial?.userRole ?: defaultRole) }
    var nisnOrNip by remember { mutableStateOf(initial?.nisnOrNip.orEmpty()) }
    var className by remember { mutableStateOf(initial?.className.orEmpty()) }
    var religion by remember { mutableStateOf(initial?.religion ?: "Islam") }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val religions = listOf("Islam", "Kristen", "Katolik", "Hindu", "Buddha", "Konghucu")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Akun Baru" else "Edit Akun") },
        text = {
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Nama Lengkap") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_form_name")
                    )
                }
                item {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Google Terdaftar") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_form_email")
                    )
                }
                item {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_form_username")
                    )
                }
                item {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (initial == null) "Kata Sandi Awal" else "Kata Sandi Baru (Opsional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_form_password")
                    )
                }
                item {
                    Text("Peran", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(UserRole.entries) { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(r.label) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = nisnOrNip,
                        onValueChange = { nisnOrNip = it },
                        label = { Text(if (role == UserRole.SISWA) "NISN (Nol di depan terjaga)" else "NIP / Kode Staf") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_form_nisn")
                    )
                }
                if (role == UserRole.SISWA || role == UserRole.WALI_KELAS) {
                    item {
                        OutlinedTextField(
                            value = className,
                            onValueChange = { className = it },
                            label = { Text(if (role == UserRole.WALI_KELAS) "Kelas Diampu (mis. 7A)" else "Kelas (mis. 7A)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("account_form_class")
                        )
                    }
                }
                item {
                    Text("Agama", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(religions) { rel ->
                            FilterChip(
                                selected = religion == rel,
                                onClick = { religion = rel },
                                label = { Text(rel) }
                            )
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Status Akun Aktif")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
                errorMsg?.let {
                    item { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        fullName.trim().isEmpty() -> errorMsg = "Nama wajib diisi."
                        !email.contains("@") -> errorMsg = "Email tidak valid."
                        username.trim().length < 3 -> errorMsg = "Username minimal 3 karakter."
                        initial == null && password.length < 6 -> errorMsg = "Kata sandi minimal 6 karakter."
                        password.isNotEmpty() && password.length < 6 -> errorMsg = "Kata sandi baru minimal 6 karakter."
                        else -> {
                            val acc = (initial ?: Account(mustChangeCredentials = true)).copy(
                                fullName = fullName.trim(),
                                email = email.trim().lowercase(),
                                username = username.trim(),
                                role = role.name,
                                nisnOrNip = nisnOrNip.trim(),
                                className = className.trim(),
                                religion = religion,
                                active = active
                            )
                            onSave(acc, password.ifBlank { null })
                        }
                    }
                },
                modifier = Modifier.testTag("save_account_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
