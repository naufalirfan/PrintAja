package com.naufal.printaja

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.hardware.usb.UsbDevice
import android.os.Build
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch

// Palet Warna Cyber Glassmorphism
val BgDeep = Color(0xFF050811)
val BgCard = Color(0x28FFFFFF)
val CyanGlow = Color(0xFF00E5FF)
val IndigoGlow = Color(0xFF6366F1)
val BorderGlass = Color(0x4000E5FF)

data class PrintCategory(
    val title: String,
    val icon: ImageVector,
    val accent: Color
)

data class PrinterOption(
    val name: String,
    val subtitle: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = CyanGlow, background = BgDeep)) {
                PrintAjaApp()
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun PrintAjaApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPrinter by remember { mutableStateOf("Not selected") }
    var showPrinterDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    var activeBtDevice by remember { mutableStateOf<BluetoothDevice?>(null) }
    var activeUsbDevice by remember { mutableStateOf<UsbDevice?>(null) }
    var showBtPicker by remember { mutableStateOf(false) }
    var showUsbPicker by remember { mutableStateOf(false) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms.values.all { it }
        if (granted) showBtPicker = true
        else Toast.makeText(context, "Izin Bluetooth diperlukan untuk scan printer", Toast.LENGTH_SHORT).show()
    }

    // File picker asli Android untuk dokumen/gambar
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            Toast.makeText(context, "File dipilih, membuka pratinjau cetak...", Toast.LENGTH_SHORT).show()
            printHtmlContent(
                context = context,
                jobName = "PrintAja_Document",
                html = """
                    <html><body style="font-family:sans-serif;padding:24px;">
                        <h2>PrintAja - Siap Cetak</h2>
                        <p><b>Printer:</b> $selectedPrinter</p>
                        <p><b>Sumber File:</b> $uri</p>
                        <hr/>
                        <p style="color:#666;font-size:12px;">Dicetak melalui PrintAja by Naufal Ganteng</p>
                    </body></html>
                """.trimIndent()
            )
        }
    }

    val categories = remember {
        listOf(
            PrintCategory("Pictures", Icons.Default.Image, Color(0xFFF43F5E)),
            PrintCategory("Documents", Icons.Default.Description, Color(0xFF3B82F6)),
            PrintCategory("Web Pages", Icons.Default.Public, Color(0xFF00E5FF)),
            PrintCategory("Gmail", Icons.Default.Mail, Color(0xFFEF4444)),
            PrintCategory("Contacts", Icons.Default.Contacts, Color(0xFF14B8A6)),
            PrintCategory("Calendar", Icons.Default.CalendarMonth, Color(0xFF8B5CF6)),
            PrintCategory("Messages", Icons.Default.Chat, Color(0xFF84CC16)),
            PrintCategory("Call Log", Icons.Default.Call, Color(0xFF06B6D4))
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0B1224), BgDeep, Color(0xFF04060D))
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top App Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x880B1224))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(listOf(CyanGlow, IndigoGlow))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = "Logo",
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "PrintAja",
                        style = TextStyle(
                            brush = Brush.linearGradient(listOf(CyanGlow, Color(0xFFA5B4FC))),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Menu",
                            tint = Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(Color(0xFF111827))
                    ) {
                        DropdownMenuItem(
                            text = { Text("Settings", color = Color.White) },
                            onClick = {
                                showMenu = false
                                Toast.makeText(context, "Pengaturan Printer", Toast.LENGTH_SHORT).show()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("About", color = CyanGlow) },
                            onClick = {
                                showMenu = false
                                showAboutDialog = true
                            }
                        )
                    }
                }
            }

            // Garis Neon Tipis
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, CyanGlow, IndigoGlow, Color.Transparent)))
            )

            // Grid Kategori 2x4
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(categories) { item ->
                    GlassCategoryCard(item = item) {
                        when (item.title) {
                            "Pictures" -> filePickerLauncher.launch("image/*")
                            "Documents" -> filePickerLauncher.launch("*/*")
                            else -> {
                                val btDev = activeBtDevice
                                val usbDev = activeUsbDevice
                                when {
                                    btDev != null -> {
                                        scope.launch {
                                            val res = PrinterHelper.printBluetoothEscPos(btDev, "Cetak kategori: ${item.title}")
                                            val msg = if (res.isSuccess) "Cetak Bluetooth berhasil" else "Gagal: ${res.exceptionOrNull()?.message}"
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    usbDev != null -> {
                                        scope.launch {
                                            val res = PrinterHelper.printUsbEscPos(context, usbDev, "Cetak kategori: ${item.title}")
                                            val msg = if (res.isSuccess) "Cetak USB berhasil" else "Gagal: ${res.exceptionOrNull()?.message}"
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    else -> {
                                        printHtmlContent(
                                            context = context,
                                            jobName = "PrintAja_${item.title}",
                                            html = """
                                                <html><body style="font-family:sans-serif;padding:24px;">
                                                    <h2>PrintAja - ${item.title}</h2>
                                                    <p><b>Printer Terpilih:</b> $selectedPrinter</p>
                                                    <p>Contoh dokumen cetak untuk kategori <b>${item.title}</b>.</p>
                                                    <hr/>
                                                    <p style="color:#666;font-size:12px;">PrintAja Native Android by Naufal Ganteng</p>
                                                </body></html>
                                            """.trimIndent()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Bar Status Printer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xAA0B1224))
                    .border(1.dp, Color(0x2200E5FF))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        tint = if (selectedPrinter == "Not selected") Color.Gray else CyanGlow,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Printer", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(selectedPrinter, color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                }

                Button(
                    onClick = { showPrinterDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Select", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Dialog Select Printer
    if (showPrinterDialog) {
        val options = listOf(
            PrinterOption("Nearby WiFi", "Cari printer di jaringan lokal", Icons.Default.Wifi),
            PrinterOption("Nearby Bluetooth", "Koneksi Bluetooth thermal / inkjet", Icons.Default.Bluetooth),
            PrinterOption("Direct USB Connected", "Printer kabel USB OTG", Icons.Default.Usb),
            PrinterOption("PrintAja Remote", "Cetak jarak jauh via cloud", Icons.Default.DesktopWindows),
            PrinterOption("Print to PDF", "Simpan langsung sebagai file PDF", Icons.Default.PictureAsPdf)
        )

        Dialog(onDismissRequest = { showPrinterDialog = false }) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.dp, CyanGlow.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                    .padding(18.dp)
            ) {
                Text(
                    text = "Select Printer",
                    color = CyanGlow,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = CyanGlow.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(8.dp))

                options.forEach { opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                showPrinterDialog = false
                                when (opt.name) {
                                    "Nearby Bluetooth" -> {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            btPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.BLUETOOTH_CONNECT,
                                                    Manifest.permission.BLUETOOTH_SCAN
                                                )
                                            )
                                        } else {
                                            showBtPicker = true
                                        }
                                    }
                                    "Direct USB Connected" -> showUsbPicker = true
                                    else -> {
                                        activeBtDevice = null
                                        activeUsbDevice = null
                                        selectedPrinter = opt.name
                                        if (opt.name == "Print to PDF") {
                                            Toast.makeText(
                                                context,
                                                "Mode PDF aktif — pilih kategori untuk simpan PDF",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(opt.icon, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(opt.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(opt.subtitle, color = Color(0xFF94A3B8), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    // Dialog Pilih Printer Bluetooth
    if (showBtPicker) {
        val devices = remember { PrinterHelper.getPairedBluetoothPrinters(context) }
        AlertDialog(
            onDismissRequest = { showBtPicker = false },
            containerColor = Color(0xFF0F172A),
            title = { Text("Bluetooth Printers", color = CyanGlow) },
            text = {
                if (devices.isEmpty()) {
                    Text("Belum ada printer yang di-pair di Pengaturan Bluetooth HP.", color = Color.LightGray)
                } else {
                    Column {
                        devices.forEach { dev ->
                            TextButton(
                                onClick = {
                                    activeBtDevice = dev
                                    activeUsbDevice = null
                                    selectedPrinter = "BT: ${dev.name ?: dev.address}"
                                    showBtPicker = false
                                    // Test print langsung saat dipilih
                                    scope.launch {
                                        val res = PrinterHelper.printBluetoothEscPos(dev, "Test cetak berhasil!")
                                        val msg = if (res.isSuccess) {
                                            "Cetak Bluetooth berhasil"
                                        } else {
                                            "Gagal: ${res.exceptionOrNull()?.message}"
                                        }
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${dev.name ?: "Unknown"} (${dev.address})", color = Color.White)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBtPicker = false }) {
                    Text("Tutup", color = CyanGlow)
                }
            }
        )
    }

    // Dialog Pilih Printer USB OTG
    if (showUsbPicker) {
        val usbDevices = remember { PrinterHelper.getConnectedUsbPrinters(context) }
        AlertDialog(
            onDismissRequest = { showUsbPicker = false },
            containerColor = Color(0xFF0F172A),
            title = { Text("USB OTG Printers", color = CyanGlow) },
            text = {
                if (usbDevices.isEmpty()) {
                    Text("Tidak ada perangkat USB terdeteksi. Pastikan OTG aktif & kabel tercolok.", color = Color.LightGray)
                } else {
                    Column {
                        usbDevices.forEach { dev ->
                            TextButton(
                                onClick = {
                                    activeUsbDevice = dev
                                    activeBtDevice = null
                                    selectedPrinter = "USB: ${dev.productName ?: dev.deviceName}"
                                    PrinterHelper.requestUsbPermission(context, dev)
                                    showUsbPicker = false
                                    Toast.makeText(context, "Berikan izin USB di pop-up Android", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(dev.productName ?: "USB Device (${dev.vendorId})", color = Color.White)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showUsbPicker = false }) {
                    Text("Tutup", color = CyanGlow)
                }
            }
        )
    }

    // Dialog About
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = Color(0xFF0F172A),
            title = { Text("About PrintAja", color = CyanGlow, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("PrintAja Native Android v1.0", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Dibangun dengan Kotlin & Jetpack Compose, terintegrasi dengan Android PrintManager.",
                        color = Color(0xFFCBD5E1)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("by Naufal Ganteng", color = CyanGlow, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Tutup", color = CyanGlow)
                }
            }
        )
    }
}

@Composable
fun GlassCategoryCard(item: PrintCategory, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.05f)
            .clip(RoundedCornerShape(18.dp))
            .background(BgCard)
            .border(1.dp, BorderGlass, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(item.accent.copy(alpha = 0.18f))
                .border(1.dp, item.accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = item.accent,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = item.title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

// Integrasi langsung dengan Android PrintManager (Bisa cetak & Save as PDF)
fun printHtmlContent(context: Context, jobName: String, html: String) {
    val webView = WebView(context)
    webView.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?) = false
        override fun onPageFinished(view: WebView?, url: String?) {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val printAdapter = webView.createPrintDocumentAdapter(jobName)
            printManager.print(jobName, printAdapter, PrintAttributes.Builder().build())
        }
    }
    webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
}
