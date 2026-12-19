package com.mustafame10.coolnfcreader

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.NdefMessage
import android.nfc.tech.IsoDep
import android.nfc.tech.Ndef
import android.os.Bundle
import android.os.Build
import android.view.WindowInsets
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.nio.charset.Charset
import java.util.Locale
import java.text.SimpleDateFormat
import java.util.Date

class MainActivity : Activity(), NfcAdapter.ReaderCallback {

    private var nfcAdapter: NfcAdapter? = null
    private lateinit var root: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var resultArea: LinearLayout
    private val bg = Color.rgb(10, 15, 29)
    private val panel = Color.rgb(20, 29, 49)
    private val muted = Color.rgb(155, 170, 195)
    private val accent = Color.rgb(91, 145, 255)
    private val white = Color.rgb(242, 246, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        buildScreen()
        updateReadyState()
    }

    override fun onResume() {
        super.onResume()
        val adapter = nfcAdapter ?: return
        if (adapter.isEnabled) {
            adapter.enableReaderMode(
                this,
                this,
                NfcAdapter.FLAG_READER_NFC_A or
                    NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_NFC_F or
                    NfcAdapter.FLAG_READER_NFC_V,
                Bundle()
            )
            statusText.text = "Ready to scan • Hold a card near your phone"
        } else {
            statusText.text = "NFC is turned off • Enable it in Settings"
        }
    }

    override fun onPause() {
        nfcAdapter?.disableReaderMode(this)
        super.onPause()
    }

    override fun onTagDiscovered(tag: Tag) {
        val details = readTag(tag)
        runOnUiThread {
            statusText.text = "Scan complete • Tap another card to scan again"
            showDetails(details)
        }
    }

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(20), dp(22), dp(24))
            setBackgroundColor(bg)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            root.setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                view.setPadding(dp(22), bars.top + dp(20), dp(22), bars.bottom + dp(24))
                insets
            }
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = TextView(this).apply {
            text = "⌁"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = rounded(accent, 16)
            layoutParams = LinearLayout.LayoutParams(dp(54), dp(54))
        }
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), 0, 0, 0)
        }
        heading.addView(label("Cool NFC Reader", 21f, white, true))
        heading.addView(label("Understand what you tap.", 13f, muted))
        header.addView(logo)
        header.addView(heading)
        root.addView(header)

        val intro = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = rounded(panel, 20)
        }
        intro.addView(label("NFC SCANNER", 11f, accent, true))
        intro.addView(label("Bring a card close to your phone", 19f, white, true).apply {
            setPadding(0, dp(8), 0, dp(6))
        })
        statusText = label("Checking NFC…", 13f, muted)
        intro.addView(statusText)
        val hint = label("Works with NFC tags, smart cards and supported contactless payment cards.", 12f, muted)
        hint.setPadding(0, dp(12), 0, 0)
        intro.addView(hint)
        val introParams = LinearLayout.LayoutParams(-1, -2)
        introParams.topMargin = dp(25)
        root.addView(intro, introParams)

        root.addView(label("LATEST SCAN", 11f, muted, true).apply {
            setPadding(dp(2), dp(25), 0, dp(12))
        })

        resultArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        resultArea.addView(emptyState())
        root.addView(resultArea)

        root.addView(label("Privacy first", 15f, white, true).apply {
            setPadding(0, dp(24), 0, dp(6))
        })
        root.addView(label(
            "Cool NFC Reader does not display full payment-card numbers, security codes or authentication data. Payment-card information is limited to safe identification details when the card makes them available.",
            12f,
            muted
        ))
        setContentView(scroll)
    }

    private fun updateReadyState() {
        statusText.text = when {
            nfcAdapter == null -> "This device does not have NFC hardware"
            !nfcAdapter!!.isEnabled -> "NFC is turned off • Enable it in Settings"
            else -> "Ready to scan • Hold a card near your phone"
        }
    }

    private data class ScanDetails(
        val title: String,
        val subtitle: String,
        val cardBrand: String?,
        val uid: String,
        val technologies: List<String>,
        val ndefItems: List<String>,
        val extra: List<Pair<String, String>>
    )

    private fun readTag(tag: Tag): ScanDetails {
        val techs = tag.techList.map { it.substringAfterLast('.') }.distinct()
        val friendlyTechs = techs.map { friendlyTechnology(it) }
        val uid = tag.id.joinToString("") { "%02X".format(it) }.ifBlank { "Unavailable" }

        var brand: String? = null
        var appNames = emptyList<String>()
        val isoDep = IsoDep.get(tag)
        if (isoDep != null) {
            try {
                isoDep.timeout = 2500
                isoDep.connect()
                // Select only the public payment-system directory (PPSE).
                // No account number, expiry date, PIN, or transaction data is requested.
                val response = isoDep.transceive(
                    byteArrayOf(
                        0x00, 0xA4.toByte(), 0x04, 0x00, 0x0E,
                        0x32, 0x50, 0x41, 0x59, 0x2E, 0x53, 0x59,
                        0x53, 0x2E, 0x44, 0x44, 0x46, 0x30, 0x31, 0x00
                    )
                )
                val parsed = parsePaymentDirectory(response)
                brand = parsed.first
                appNames = parsed.second
            } catch (_: Exception) {
                // Some cards do not expose a readable payment directory.
            } finally {
                try { isoDep.close() } catch (_: Exception) { }
            }
        }

        val ndefItems = readNdef(tag)
        val title: String
        val subtitle: String
        when {
            brand != null -> {
                title = "Contactless payment card"
                subtitle = "$brand payment application detected"
            }
            isoDep != null -> {
                title = "ISO-DEP smart card"
                subtitle = "A contactless smart card was detected"
            }
            ndefItems.isNotEmpty() -> {
                title = "NFC tag"
                subtitle = "Readable NDEF information found"
            }
            else -> {
                title = "NFC tag or smart card"
                subtitle = "Tag detected • details depend on its chip type"
            }
        }

        val extra = mutableListOf<Pair<String, String>>()
        if (brand != null) extra.add("Card network" to brand!!)
        if (appNames.isNotEmpty()) extra.add("Application" to appNames.distinct().joinToString(", "))
        extra.add("NFC standard" to if (isoDep != null) "ISO/IEC 14443-4 (ISO-DEP)" else "Detected from tag technologies")
        extra.add("NDEF" to if (ndefItems.isNotEmpty()) "Available" else "No readable NDEF message")
        return ScanDetails(title, subtitle, brand, uid, friendlyTechs, ndefItems, extra)
    }

    private fun readNdef(tag: Tag): List<String> {
        return try {
            val ndef = Ndef.get(tag) ?: return emptyList()
            ndef.connect()
            val message: NdefMessage? = ndef.ndefMessage
            ndef.close()
            message?.records?.mapIndexed { index, record ->
                val type = String(record.type, Charset.forName("US-ASCII")).ifBlank { "Data" }
                val payload = decodeNdefPayload(record)
                "Record ${index + 1} • ${type}: ${payload.ifBlank { "Empty record" }}"
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun decodeNdefPayload(record: android.nfc.NdefRecord): String {
        return try {
            when {
                record.tnf == android.nfc.NdefRecord.TNF_WELL_KNOWN &&
                    record.type.contentEquals(android.nfc.NdefRecord.RTD_TEXT) -> {
                    val bytes = record.payload
                    if (bytes.isEmpty()) return ""
                    val languageLength = bytes[0].toInt() and 0x3F
                    String(bytes, 1 + languageLength, bytes.size - 1 - languageLength, Charsets.UTF_8)
                }
                record.tnf == android.nfc.NdefRecord.TNF_WELL_KNOWN &&
                    record.type.contentEquals(android.nfc.NdefRecord.RTD_URI) -> {
                    record.toUri()?.toString() ?: "URI record"
                }
                else -> record.toUri()?.toString() ?: "Binary or application data"
            }
        } catch (_: Exception) {
            "Could not decode this record"
        }
    }

    private fun parsePaymentDirectory(response: ByteArray): Pair<String?, List<String>> {
        if (response.size < 2 || response[response.size - 2] != 0x90.toByte() ||
            response[response.size - 1] != 0x00.toByte()) return null to emptyList()
        val body = response.copyOf(response.size - 2)
        val aids = mutableListOf<String>()
        collectAids(body, 0, body.size, aids)
        val brand = aids.firstNotNullOfOrNull { identifyNetwork(it) }
        val names = aids.mapNotNull { identifyNetwork(it) }.distinct()
        return brand to names
    }

    private fun collectAids(data: ByteArray, start: Int, end: Int, output: MutableList<String>) {
        var i = start
        while (i < end) {
            val firstTag = data[i++].toInt() and 0xFF
            var tag = firstTag
            if ((firstTag and 0x1F) == 0x1F && i < end) {
                tag = (firstTag shl 8) or (data[i++].toInt() and 0xFF)
                while (i < end && (data[i - 1].toInt() and 0x80) != 0) {
                    tag = (tag shl 8) or (data[i++].toInt() and 0xFF)
                }
            }
            if (i >= end) break
            var length = data[i++].toInt() and 0xFF
            if ((length and 0x80) != 0) {
                val count = length and 0x7F
                if (count == 0 || count > 3 || i + count > end) break
                length = 0
                repeat(count) { length = (length shl 8) or (data[i++].toInt() and 0xFF) }
            }
            if (length < 0 || i + length > end) break
            if (tag == 0x4F) {
                output.add(data.copyOfRange(i, i + length).joinToString("") { "%02X".format(it) })
            } else if ((firstTag and 0x20) != 0 && length > 0) {
                collectAids(data, i, i + length, output)
            }
            i += length
        }
    }

    private fun identifyNetwork(aid: String): String? {
        val value = aid.uppercase(Locale.ROOT)
        return when {
            value.startsWith("A000000003") -> "Visa"
            value.startsWith("A000000004") -> "Mastercard"
            value.startsWith("A000000025") -> "American Express"
            value.startsWith("A000000065") -> "JCB"
            value.startsWith("A000000152") -> "Discover"
            value.startsWith("A000000333") -> "UnionPay"
            value.startsWith("A000000324") -> "RuPay"
            else -> null
        }
    }

    private fun friendlyTechnology(name: String): String = when (name) {
        "NfcA" -> "NFC-A • ISO 14443 Type A"
        "NfcB" -> "NFC-B • ISO 14443 Type B"
        "NfcF" -> "NFC-F • FeliCa"
        "NfcV" -> "NFC-V • ISO 15693"
        "IsoDep" -> "ISO-DEP • Smart card protocol"
        "Ndef" -> "NDEF • Data format"
        "MifareClassic" -> "MIFARE Classic"
        "MifareUltralight" -> "MIFARE Ultralight"
        "NdefFormatable" -> "NDEF format-capable"
        else -> name
    }

    private fun showDetails(details: ScanDetails) {
        rememberScan(details)
        resultArea.removeAllViews()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(36, 75, 139), Color.rgb(23, 37, 73), Color.rgb(35, 47, 82))
            ).apply { cornerRadius = dp(22).toFloat() }
        }
        card.addView(label(if (details.cardBrand != null) "CONTACTLESS PAYMENT" else "NFC DETECTED", 10f, Color.rgb(205, 222, 255), true))
        card.addView(label(if (details.cardBrand != null) "▰" else "⌁", 34f, Color.WHITE, true).apply {
            setPadding(0, dp(10), 0, dp(6))
        })
        card.addView(label(details.cardBrand ?: details.title, 22f, Color.WHITE, true))
        card.addView(label(details.subtitle, 13f, Color.rgb(215, 226, 248)).apply {
            setPadding(0, dp(5), 0, dp(16))
        })
        card.addView(label("COOL NFC READER", 9f, Color.rgb(190, 207, 236), true))
        resultArea.addView(card)

        addSection("CARD & TAG INFORMATION")
        addInfoRow("Detected type", details.title)
        addInfoRow("Tag identifier (UID)", details.uid)
        details.extra.forEach { addInfoRow(it.first, it.second) }

        if (details.technologies.isNotEmpty()) {
            addSection("SUPPORTED TECHNOLOGIES")
            details.technologies.forEach { addInfoRow("Technology", it) }
        }
        if (details.ndefItems.isNotEmpty()) {
            addSection("READABLE CONTENT")
            details.ndefItems.forEach { addInfoRow("NDEF record", it) }
        }
        if (details.cardBrand != null) {
            addSection("PAYMENT CARD PRIVACY")
            addInfoRow("Available", "Network and public application identification")
            addInfoRow("Not accessed", "Full card number, expiry date, PIN and security data")
        }
        showHistory()
    }

    private fun rememberScan(details: ScanDetails) {
        val prefs = getSharedPreferences("cool_nfc_history", MODE_PRIVATE)
        val oldItems = prefs.getString("items", "").orEmpty()
            .lines()
            .filter { it.isNotBlank() }
        val entry = "${System.currentTimeMillis()}|${details.cardBrand ?: details.title}"
        prefs.edit().putString("items", (listOf(entry) + oldItems).take(5).joinToString("\n")).apply()
    }

    private fun showHistory() {
        val items = getSharedPreferences("cool_nfc_history", MODE_PRIVATE)
            .getString("items", "").orEmpty()
            .lines()
            .filter { it.isNotBlank() }
        if (items.isEmpty()) return
        addSection("RECENT SCANS")
        items.forEach { item ->
            val parts = item.split("|", limit = 2)
            val timestamp = parts.firstOrNull()?.toLongOrNull() ?: return@forEach
            val name = parts.getOrNull(1) ?: "NFC scan"
            val date = SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(Date(timestamp))
            addInfoRow(name, date)
        }
    }

    private fun addSection(title: String) {
        resultArea.addView(label(title, 11f, muted, true).apply {
            setPadding(dp(2), dp(22), 0, dp(10))
        })
    }

    private fun addInfoRow(name: String, value: String) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(panel, 14)
        }
        box.addView(label(name, 11f, muted))
        box.addView(label(value, 14f, white, true).apply { setPadding(0, dp(4), 0, 0) })
        val params = LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(7)
        resultArea.addView(box, params)
    }

    private fun emptyState(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(30), dp(18), dp(30))
            background = rounded(panel, 18)
        }
        box.addView(label("▣", 34f, accent, true).apply { gravity = Gravity.CENTER })
        box.addView(label("Nothing scanned yet", 16f, white, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(5))
        })
        box.addView(label("Your card or NFC tag details will appear here.", 12f, muted).apply {
            gravity = Gravity.CENTER
        })
        return box
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

    private fun rounded(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
