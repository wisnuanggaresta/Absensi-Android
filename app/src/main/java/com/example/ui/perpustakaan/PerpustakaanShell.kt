package com.example.ui.perpustakaan

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Account
import com.example.model.LibraryBook
import com.example.model.LibraryLoan
import com.example.model.LibraryVisit
import com.example.model.LoanStatus
import com.example.model.UserRole
import com.example.ui.MainViewModel
import com.example.ui.admin.ChangeOwnCredentialsDialog
import com.example.ui.components.CameraScannerBox
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ScannerPipelineMode
import com.example.ui.components.StaffBottomSyncBar
import com.example.ui.components.StatusBadge
import com.example.ui.components.StudentDeleteOption
import com.example.ui.components.StudentDeletePickerDialog
import com.example.util.BarcodeAndPdfUtils
import com.example.util.SpreadsheetHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class LibraryTab(val label: String, val icon: ImageVector) {
    PEMINJAMAN("Peminjaman", Icons.Filled.BookmarkAdded),
    KUNJUNGAN("Kunjungan", Icons.Filled.QrCodeScanner),
    BUKU("Buku Perpus", Icons.AutoMirrored.Filled.LibraryBooks),
    PROFIL("Profil", Icons.Filled.Person)
}

private data class BookImportRow(
    val rowNumber: Int,
    val bookCode: String,
    val title: String,
    val publisher: String,
    val category: String,
    val stock: Long,
    val error: String?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerpustakaanShell(
    account: Account,
    viewModel: MainViewModel,
    onLogout: () -> Unit,
    topBanners: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var loanFilter by remember { mutableStateOf("SEMUA") }
    var scanningLoan by remember { mutableStateOf<LibraryLoan?>(null) }
    var editingBook by remember { mutableStateOf<LibraryBook?>(null) }
    var showCreateBookDialog by remember { mutableStateOf(false) }
    var showCredentialDialog by remember { mutableStateOf(false) }

    // Visit inputs
    var visitNisnInput by remember { mutableStateOf("") }
    var visitNote by remember { mutableStateOf("Membaca & belajar di perpustakaan") }
    var showVisitScanner by remember { mutableStateOf(false) }

    // Book catalog search & import
    var bookSearch by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importLoading by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }
    var importRows by remember { mutableStateOf<List<BookImportRow>>(emptyList()) }

    // Delete confirmations
    var confirmDeleteVisit by remember { mutableStateOf<LibraryVisit?>(null) }
    var showDeleteVisitsPerStudent by remember { mutableStateOf(false) }
    var confirmDeleteAllVisits by remember { mutableStateOf(false) }
    var confirmDeleteBook by remember { mutableStateOf<LibraryBook?>(null) }
    var confirmDeleteAllBooks by remember { mutableStateOf(false) }

    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val libraryBooks by viewModel.libraryBooks.collectAsStateWithLifecycle()
    val libraryLoans by viewModel.libraryLoans.collectAsStateWithLifecycle()
    val libraryVisits by viewModel.libraryVisits.collectAsStateWithLifecycle()
    val staffSyncState by viewModel.staffSyncState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()

    val students = remember(accounts) { accounts.filter { it.userRole == UserRole.SISWA && it.active } }
    val visitStudentOptions = remember(libraryVisits, students) {
        val grouped = libraryVisits.groupBy { it.studentAccountId }
        val byId = LinkedHashMap<String, StudentDeleteOption>()
        grouped.forEach { (id, visits) ->
            val first = visits.first()
            byId[id] = StudentDeleteOption(
                accountId = id,
                studentName = first.studentName,
                className = first.className,
                nisn = first.studentNisn,
                recordCount = visits.size
            )
        }
        students.forEach { stu ->
            if (!byId.containsKey(stu.id)) {
                byId[stu.id] = StudentDeleteOption(
                    accountId = stu.id,
                    studentName = stu.fullName,
                    className = stu.className,
                    nisn = stu.nisnOrNip,
                    recordCount = 0
                )
            }
        }
        byId.values.sortedWith(
            compareByDescending<StudentDeleteOption> { it.recordCount > 0 }.thenBy { it.studentName }
        )
    }

    val bookImportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        showImportDialog = true
        importLoading = true
        importError = null
        importRows = emptyList()
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                SpreadsheetHelper.parseSpreadsheet(context, uri)
            }
            importLoading = false
            parsed.onSuccess { rows ->
                if (rows.size < 2) {
                    importError = "File tidak berisi baris data (minimal header + 1 baris)."
                } else {
                    importRows = rows.drop(1).mapIndexed { idx, cols ->
                        val code = cols.getOrNull(0).orEmpty().trim()
                        val title = cols.getOrNull(1).orEmpty().trim()
                        val pub = cols.getOrNull(2).orEmpty().trim().ifBlank { "-" }
                        val cat = cols.getOrNull(3).orEmpty().trim().ifBlank { "Umum" }
                        val stock = cols.getOrNull(4).orEmpty().trim().toLongOrNull()
                        val err = when {
                            code.isBlank() -> "Kode buku kosong"
                            title.isBlank() -> "Judul buku kosong"
                            stock == null || stock < 0 -> "Stok tidak valid"
                            else -> null
                        }
                        BookImportRow(
                            rowNumber = idx + 2,
                            bookCode = code,
                            title = title,
                            publisher = pub,
                            category = cat,
                            stock = stock ?: 0L,
                            error = err
                        )
                    }
                }
            }.onFailure { err ->
                importError = err.message ?: "Gagal membaca file katalog."
            }
        }
    }

    val tabs = LibraryTab.entries

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Perpustakaan SMPN 3 Ponggok", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${account.fullName} • ${tabs[selectedTab].label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            },
            floatingActionButton = {
                if (tabs[selectedTab] == LibraryTab.BUKU) {
                    FloatingActionButton(
                        onClick = { showCreateBookDialog = true },
                        modifier = Modifier.testTag("add_book_fab")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Tambah Buku")
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        tabs.forEachIndexed { idx, tab ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("perpus_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail {
                        tabs.forEachIndexed { idx, tab ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    topBanners()
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (tabs[selectedTab]) {
                            LibraryTab.PEMINJAMAN -> {
                                val filteredLoans = remember(libraryLoans, loanFilter) {
                                    libraryLoans.filter { loanFilter == "SEMUA" || it.status == loanFilter }
                                }
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            item {
                                                FilterChip(
                                                    selected = loanFilter == "SEMUA",
                                                    onClick = { loanFilter = "SEMUA" },
                                                    label = { Text("Semua") }
                                                )
                                            }
                                            items(LoanStatus.entries) { st ->
                                                FilterChip(
                                                    selected = loanFilter == st.name,
                                                    onClick = { loanFilter = st.name },
                                                    label = { Text(st.label) }
                                                )
                                            }
                                        }
                                    }
                                    if (filteredLoans.isEmpty()) {
                                        item {
                                            EmptyStateCard("Belum Ada Peminjaman Buku", "Pengajuan peminjaman dari siswa akan tampil di sini.")
                                        }
                                    } else {
                                        items(filteredLoans, key = { it.id }) { loan ->
                                            val st = LoanStatus.fromRaw(loan.status)
                                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(loan.bookTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                            Text("${loan.studentName} (${loan.className}) • NISN: ${loan.studentNisn}", style = MaterialTheme.typography.bodySmall)
                                                        }
                                                        StatusBadge(st.label, st.name)
                                                    }
                                                    Text("Pinjam: ${loan.borrowDateKey} • Tempo: ${loan.dueDateKey}", style = MaterialTheme.typography.labelSmall)

                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        when (st) {
                                                            LoanStatus.REQUESTED -> {
                                                                OutlinedButton(
                                                                    onClick = { viewModel.updateLoanStatus(loan, LoanStatus.REJECTED, account.fullName) },
                                                                    modifier = Modifier.weight(1f)
                                                                ) { Text("Tolak") }
                                                                Button(
                                                                    onClick = { viewModel.updateLoanStatus(loan, LoanStatus.APPROVED, account.fullName) },
                                                                    modifier = Modifier.weight(1f)
                                                                ) { Text("Setujui") }
                                                            }
                                                            LoanStatus.APPROVED -> {
                                                                OutlinedButton(
                                                                    onClick = { scanningLoan = loan },
                                                                    modifier = Modifier.weight(1f)
                                                                ) { Text("Scan Barcode") }
                                                                Button(
                                                                    onClick = { viewModel.updateLoanStatus(loan, LoanStatus.BORROWED, account.fullName) },
                                                                    modifier = Modifier.weight(1f)
                                                                ) { Text("Diambil Manual") }
                                                            }
                                                            LoanStatus.BORROWED -> {
                                                                Button(
                                                                    onClick = { viewModel.updateLoanStatus(loan, LoanStatus.RETURNED, account.fullName) },
                                                                    modifier = Modifier.fillMaxWidth()
                                                                ) { Text("Tandai Dikembalikan") }
                                                            }
                                                            else -> Unit
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            LibraryTab.KUNJUNGAN -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    item {
                                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Text("Catat Kunjungan Perpustakaan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                Text("Otomatis terhubung ke aktivitas Gemar Belajar di G7KAIH siswa.", style = MaterialTheme.typography.bodySmall)
                                                OutlinedTextField(
                                                    value = visitNote,
                                                    onValueChange = { visitNote = it },
                                                    label = { Text("Catatan Aktivitas") },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    OutlinedTextField(
                                                        value = visitNisnInput,
                                                        onValueChange = { visitNisnInput = it },
                                                        label = { Text("NISN / Username Siswa") },
                                                        singleLine = true,
                                                        modifier = Modifier.weight(1f).testTag("visit_nisn_input")
                                                    )
                                                    Button(
                                                        onClick = {
                                                            val stu = students.firstOrNull {
                                                                it.nisnOrNip.equals(visitNisnInput.trim(), ignoreCase = true) ||
                                                                    it.username.equals(visitNisnInput.trim(), ignoreCase = true)
                                                            }
                                                            if (stu != null) {
                                                                viewModel.recordLibraryVisit(stu, account.fullName, visitNote.trim())
                                                                visitNisnInput = ""
                                                            } else {
                                                                viewModel.showMessage("Siswa dengan NISN/username tersebut tidak ditemukan.")
                                                            }
                                                        },
                                                        modifier = Modifier.testTag("record_visit_manual_button")
                                                    ) { Text("Catat") }
                                                }
                                                OutlinedButton(
                                                    onClick = { showVisitScanner = !showVisitScanner },
                                                    modifier = Modifier.fillMaxWidth().testTag("toggle_visit_scanner_button")
                                                ) {
                                                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(if (showVisitScanner) "Tutup Kamera Barcode" else "Scan Barcode Kartu Siswa")
                                                }
                                                if (showVisitScanner) {
                                                    CameraScannerBox(
                                                        mode = ScannerPipelineMode.BARCODE_ONLY,
                                                        enrolledCandidates = students,
                                                        statusHint = "Arahkan barcode kartu siswa ke kamera",
                                                        defaultFrontCamera = false,
                                                        onBarcodeScanned = { code ->
                                                            val stu = students.firstOrNull {
                                                                it.nisnOrNip.equals(code, ignoreCase = true) ||
                                                                    it.username.equals(code, ignoreCase = true)
                                                            }
                                                            if (stu != null) {
                                                                viewModel.recordLibraryVisit(stu, account.fullName, visitNote.trim())
                                                            } else {
                                                                viewModel.showMessage("Barcode '$code' tidak cocok dengan siswa.")
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { showDeleteVisitsPerStudent = true },
                                                modifier = Modifier.weight(1f).testTag("delete_visits_per_student_button")
                                            ) {
                                                Icon(Icons.Filled.PersonRemove, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                                Spacer(Modifier.width(6.dp))
                                                Text("Hapus Per Siswa", color = MaterialTheme.colorScheme.error, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = { confirmDeleteAllVisits = true },
                                                enabled = libraryVisits.isNotEmpty(),
                                                modifier = Modifier.weight(1f).testTag("delete_all_visits_button")
                                            ) {
                                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                                Spacer(Modifier.width(6.dp))
                                                Text("Hapus Semua", color = MaterialTheme.colorScheme.error, maxLines = 1)
                                            }
                                        }
                                    }

                                    if (libraryVisits.isEmpty()) {
                                        item {
                                            EmptyStateCard("Belum Ada Kunjungan Tercatat", "Scan barcode atau masukkan NISN untuk mencatat kunjungan siswa.")
                                        }
                                    } else {
                                        items(libraryVisits, key = { it.id }) { visit ->
                                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("${visit.studentName} (${visit.className})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                        Text("${visit.dateKey} ${visit.visitTime} • ${visit.activityNote}", style = MaterialTheme.typography.bodySmall)
                                                    }
                                                    StatusBadge("G7KAIH", "SUCCESS")
                                                    IconButton(
                                                        onClick = { confirmDeleteVisit = visit },
                                                        modifier = Modifier.testTag("delete_visit_${visit.id}")
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.Delete,
                                                            contentDescription = "Hapus kunjungan ${visit.studentName}",
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            LibraryTab.BUKU -> {
                                val filteredBooks = remember(libraryBooks, bookSearch) {
                                    libraryBooks.filter {
                                        bookSearch.isBlank() ||
                                            it.title.contains(bookSearch, ignoreCase = true) ||
                                            it.bookCode.contains(bookSearch, ignoreCase = true) ||
                                            it.publisher.contains(bookSearch, ignoreCase = true)
                                    }
                                }
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        OutlinedTextField(
                                            value = bookSearch,
                                            onValueChange = { bookSearch = it },
                                            label = { Text("Cari kode, judul, atau penerbit...") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    item {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    val headers = listOf("KodeBuku", "Judul", "Penerbit", "Kategori", "StokTotal")
                                                    val rows = if (libraryBooks.isEmpty()) {
                                                        listOf(listOf("BK-001", "Matematika Kelas 7", "Kemdikbud", "Pelajaran", "15"))
                                                    } else {
                                                        libraryBooks.map {
                                                            listOf(it.bookCode, it.title, it.publisher, it.category, it.totalStock.toString())
                                                        }
                                                    }
                                                    val file = SpreadsheetHelper.exportXlsx(context, "katalog_buku_smpn3.xlsx", "KatalogBuku", headers, rows)
                                                    BarcodeAndPdfUtils.shareFile(
                                                        context,
                                                        file,
                                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                        "Ekspor Katalog Buku (.xlsx)"
                                                    )
                                                    viewModel.showMessage("Katalog Excel (.xlsx) siap disimpan/dibagikan.")
                                                },
                                                modifier = Modifier.weight(1f).testTag("export_books_xlsx_button")
                                            ) {
                                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Ekspor")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    bookImportPicker.launch(
                                                        arrayOf(
                                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                            "text/csv",
                                                            "*/*"
                                                        )
                                                    )
                                                },
                                                modifier = Modifier.weight(1f).testTag("import_books_button")
                                            ) {
                                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Impor")
                                            }
                                        }
                                    }

                                    item {
                                        OutlinedButton(
                                            onClick = { confirmDeleteAllBooks = true },
                                            enabled = libraryBooks.isNotEmpty(),
                                            modifier = Modifier.fillMaxWidth().testTag("delete_all_books_button")
                                        ) {
                                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Hapus Semua Daftar Buku", color = MaterialTheme.colorScheme.error)
                                        }
                                    }

                                    if (filteredBooks.isEmpty()) {
                                        item {
                                            EmptyStateCard("Katalog Buku Masih Kosong", "Tambahkan buku secara manual atau impor massal Excel/CSV.")
                                        }
                                    } else {
                                        items(filteredBooks, key = { it.id }) { book ->
                                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(book.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                        Text("Kode: ${book.bookCode} • ${book.publisher} (${book.category})", style = MaterialTheme.typography.bodySmall)
                                                        Text("Stok tersedia: ${book.availableStock} / ${book.totalStock}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                    }
                                                    IconButton(onClick = { editingBook = book }) {
                                                        Icon(Icons.Filled.Edit, contentDescription = "Edit Buku")
                                                    }
                                                    IconButton(
                                                        onClick = { confirmDeleteBook = book },
                                                        modifier = Modifier.testTag("delete_book_${book.id}")
                                                    ) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "Hapus Buku ${book.title}", tint = MaterialTheme.colorScheme.error)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            LibraryTab.PROFIL -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    item {
                                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(account.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text("Peran: Petugas Perpustakaan", style = MaterialTheme.typography.bodyMedium)
                                                Text("${account.email} • @${account.username}", style = MaterialTheme.typography.bodySmall)
                                                OutlinedButton(
                                                    onClick = { showCredentialDialog = true },
                                                    modifier = Modifier.fillMaxWidth()
                                                ) { Text("Ubah Username & Kata Sandi") }
                                                Button(
                                                    onClick = onLogout,
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                    modifier = Modifier.fillMaxWidth().testTag("perpus_logout_button")
                                                ) {
                                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Keluar")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    StaffBottomSyncBar(
                        syncState = staffSyncState,
                        pendingCount = pendingSyncCount,
                        isOnline = isOnline,
                        onSyncNow = { viewModel.syncStaffDataNow() },
                        onUpdateSettings = { auto, days -> viewModel.setStaffSyncSettings(auto, days) }
                    )
                }
            }
        }
    }

    scanningLoan?.let { loan ->
        AlertDialog(
            onDismissRequest = { scanningLoan = null },
            title = { Text("Scan Barcode Pengambilan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Scan kartu siswa milik ${loan.studentName} (NISN: ${loan.studentNisn}).", style = MaterialTheme.typography.bodySmall)
                    CameraScannerBox(
                        mode = ScannerPipelineMode.BARCODE_ONLY,
                        enrolledCandidates = students,
                        statusHint = "Scan barcode NISN ${loan.studentNisn}",
                        defaultFrontCamera = false,
                        onBarcodeScanned = { code ->
                            if (code.equals(loan.studentNisn, ignoreCase = true)) {
                                viewModel.updateLoanStatus(loan, LoanStatus.BORROWED, account.fullName)
                                scanningLoan = null
                            } else {
                                viewModel.showMessage("Barcode '$code' bukan milik ${loan.studentName}.")
                            }
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { scanningLoan = null }) { Text("Tutup") }
            }
        )
    }

    if (showCreateBookDialog || editingBook != null) {
        BookEditorDialog(
            initial = editingBook,
            onDismiss = {
                showCreateBookDialog = false
                editingBook = null
            },
            onSave = { book ->
                viewModel.upsertBook(book)
                showCreateBookDialog = false
                editingBook = null
            }
        )
    }

    if (showImportDialog) {
        val valid = importRows.filter { it.error == null }
        val invalid = importRows.filter { it.error != null }
        AlertDialog(
            onDismissRequest = { if (!importLoading) showImportDialog = false },
            title = { Text("Pratinjau Impor Katalog Buku") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (importLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Text("Membaca file katalog...")
                        }
                    } else if (!importError.isNullOrBlank()) {
                        Text(importError!!, color = MaterialTheme.colorScheme.error)
                    } else {
                        Text("Valid: ${valid.size} baris • Bermasalah: ${invalid.size} baris", style = MaterialTheme.typography.titleSmall)
                        LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(importRows) { row ->
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (row.error == null) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.errorContainer
                                    )
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                        Text("Baris ${row.rowNumber}: ${row.bookCode} - ${row.title}", style = MaterialTheme.typography.labelLarge)
                                        Text("${row.publisher} • Stok: ${row.stock}", style = MaterialTheme.typography.bodySmall)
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
                        viewModel.bulkImportBooks(
                            valid.map { r ->
                                LibraryBook(
                                    bookCode = r.bookCode,
                                    title = r.title,
                                    publisher = r.publisher,
                                    category = r.category,
                                    totalStock = r.stock,
                                    availableStock = r.stock
                                )
                            }
                        )
                        showImportDialog = false
                    },
                    enabled = !importLoading && valid.isNotEmpty()
                ) { Text("Impor ${valid.size} Buku") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Tutup") }
            }
        )
    }

    if (showCredentialDialog) {
        ChangeOwnCredentialsDialog(
            currentUsername = account.username,
            onDismiss = { showCredentialDialog = false },
            onSave = { u, p ->
                viewModel.updateOwnCredentials(u, p)
                showCredentialDialog = false
            }
        )
    }

    confirmDeleteVisit?.let { visit ->
        ConfirmDeleteDialog(
            title = "Hapus Riwayat Kunjungan?",
            message = "Hapus catatan kunjungan perpustakaan ${visit.studentName} (${visit.className}) tanggal ${visit.dateKey} pukul ${visit.visitTime}?",
            onConfirm = {
                confirmDeleteVisit = null
                viewModel.deleteLibraryVisit(visit)
            },
            onDismiss = { confirmDeleteVisit = null }
        )
    }

    if (showDeleteVisitsPerStudent) {
        StudentDeletePickerDialog(
            title = "Hapus Kunjungan Per Siswa",
            subtitle = "Pilih siswa untuk menghapus seluruh riwayat kunjungan perpustakaannya.",
            options = visitStudentOptions,
            onConfirmDeleteStudent = { stu ->
                viewModel.deleteLibraryVisitsByStudent(stu.accountId, stu.studentName)
            },
            onDismiss = { showDeleteVisitsPerStudent = false }
        )
    }

    if (confirmDeleteAllVisits) {
        ConfirmDeleteDialog(
            title = "Hapus Semua Riwayat Kunjungan?",
            message = "Semua data kunjungan perpustakaan siswa di perangkat dan server Firestore akan dihapus permanen.",
            confirmLabel = "Hapus Semua",
            onConfirm = {
                confirmDeleteAllVisits = false
                viewModel.clearAllLibraryVisits()
            },
            onDismiss = { confirmDeleteAllVisits = false }
        )
    }

    confirmDeleteBook?.let { book ->
        ConfirmDeleteDialog(
            title = "Hapus Buku dari Katalog?",
            message = "Hapus buku '${book.title}' (Kode: ${book.bookCode}) dari daftar buku perpustakaan?",
            onConfirm = {
                confirmDeleteBook = null
                viewModel.deleteBook(book.id)
            },
            onDismiss = { confirmDeleteBook = null }
        )
    }

    if (confirmDeleteAllBooks) {
        ConfirmDeleteDialog(
            title = "Hapus Semua Daftar Buku?",
            message = "Seluruh katalog buku perpustakaan (${libraryBooks.size} judul) di perangkat dan server Firestore akan dihapus permanen.",
            confirmLabel = "Hapus Semua Buku",
            onConfirm = {
                confirmDeleteAllBooks = false
                viewModel.clearAllLibraryBooks()
            },
            onDismiss = { confirmDeleteAllBooks = false }
        )
    }
}

@Composable
private fun BookEditorDialog(
    initial: LibraryBook?,
    onDismiss: () -> Unit,
    onSave: (LibraryBook) -> Unit
) {
    var code by remember { mutableStateOf(initial?.bookCode.orEmpty()) }
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var publisher by remember { mutableStateOf(initial?.publisher.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "Umum") }
    var stockText by remember { mutableStateOf((initial?.totalStock ?: 1L).toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Buku Baru" else "Edit Buku") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Kode Buku") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Buku") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = publisher, onValueChange = { publisher = it }, label = { Text("Penerbit") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Kategori") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Jumlah Stok") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val total = stockText.toLongOrNull() ?: 0L
                when {
                    code.isBlank() -> errorMsg = "Kode buku wajib diisi."
                    title.isBlank() -> errorMsg = "Judul buku wajib diisi."
                    total <= 0L -> errorMsg = "Stok minimal 1."
                    else -> {
                        val book = (initial ?: LibraryBook()).copy(
                            bookCode = code.trim(),
                            title = title.trim(),
                            publisher = publisher.trim().ifBlank { "-" },
                            category = category.trim().ifBlank { "Umum" },
                            totalStock = total,
                            availableStock = initial?.availableStock?.coerceAtMost(total) ?: total
                        )
                        onSave(book)
                    }
                }
            }) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
