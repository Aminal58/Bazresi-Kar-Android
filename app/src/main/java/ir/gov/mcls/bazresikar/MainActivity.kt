package ir.gov.mcls.bazresikar

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

class MainActivity : Activity() {
    private val requestImport = 4101
    private val requestExport = 4102
    private var db: SQLiteDatabase? = null
    private var selectedTable: String? = null
    private var searchText = ""
    private lateinit var root: LinearLayout
    private lateinit var dbFile: File

    private val labels = mapOf(
        "Baz_Tbl_kargah" to "کارگاه‌ها",
        "Baz_Tbl_ghireHadese" to "بازرسی‌های غیرحادثه‌ای",
        "Baz_Tbl_hadese" to "حوادث",
        "Baz_Tbl_hadese_dide" to "حادثه‌دیدگان",
        "Baz_Tbl_info_natijeBazresi" to "نتایج بازرسی",
        "Baz_Tbl_roydadnegari" to "رویدادنگاری",
        "Baz_Tbl_roydadnegari_hadese" to "ارتباط رویداد و حادثه",
        "Baz_Tbl_roydadnegari_kargah" to "ارتباط رویداد و کارگاه",
        "Baz_Tbl_peymankar" to "پیمانکاران",
        "Baz_Tbl_Komite" to "کمیته‌ها",
        "Baz_Tbl_Komite_ersal" to "ارسال‌های کمیته",
        "Baz_Tbl_Komite_takmili" to "اطلاعات تکمیلی کمیته",
        "Baz_Tbl_komite_bazres" to "بازرسان کمیته",
        "Baz_Tbl_komite_roydadnegari" to "رویدادهای کمیته",
        "Baz_Tbl_amalkard_sayer" to "عملکردهای دیگر",
        "Baz_Tbl_atba" to "اتباع",
        "Baz_Tbl_atba_takmili" to "اطلاعات تکمیلی اتباع",
        "Baz_cf_bazres" to "فهرست بازرسان",
        "Baz_cf_info_sabet" to "اطلاعات ثابت",
        "Baz_cf_masir" to "مسیرها",
        "Baz_Tbl_Delete_Record" to "سوابق حذف‌شده"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        dbFile = File(filesDir, "bazresi_archive.sqlite")
        openDatabaseIfPresent()
        showHome()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float = 15f, bold: Boolean = false): TextView = TextView(this).apply {
        this.text = value
        textSize = size
        setTextColor(0xFF202124.toInt())
        gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(12), dp(9), dp(12), dp(9))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }
    private fun button(value: String, action: () -> Unit): Button = Button(this).apply {
        text = value
        isAllCaps = false
        setOnClickListener { action() }
    }
    private fun base(title: String) {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFFF5F6F7.toInt()); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val header = TextView(this).apply {
            text = title; textSize = 20f; setTextColor(-1); setTypeface(typeface, Typeface.BOLD)
            setBackgroundColor(0xFF245B45.toInt()); gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        root.addView(header)
        setContentView(root)
    }
    private fun addScroll(parent: LinearLayout): LinearLayout {
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(10), dp(10), dp(18)) }
        scroll.addView(content)
        parent.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        return content
    }
    private fun showHome() {
        selectedTable = null
        base("سامانه بازرسی کار")
        val body = addScroll(root)
        body.addView(text("نسخه اولیه اندروید – مشاهده و جست‌وجوی سوابق آرشیوی", 15f, true))
        body.addView(text(if (db != null) "پایگاه اطلاعاتی بارگذاری شده است." else "هنوز پایگاه اطلاعاتی وارد نشده است.", 14f))
        body.addView(button("وارد کردن فایل پشتیبان ZIP یا SQLite") { chooseImport() })
        body.addView(button("خروجی گرفتن از پایگاه اطلاعاتی") { if (db != null) chooseExport() else toast("ابتدا فایل پشتیبان را وارد کنید") })
        body.addView(button("تازه‌سازی فهرست جدول‌ها") { openDatabaseIfPresent(); showHome() })
        body.addView(text("جدول‌های اطلاعاتی", 18f, true))
        val database = db
        if (database == null) {
            body.addView(text("برای شروع، فایل BazresiKar_Archive_Import.zip را از حافظه گوشی انتخاب کنید."))
            return
        }
        val tables = getTables(database)
        if (tables.isEmpty()) body.addView(text("جدولی در پایگاه اطلاعاتی پیدا نشد."))
        tables.forEach { table ->
            val count = rowCount(database, table)
            val short = table.substringBefore("_1401011478")
            val title = labels[short] ?: short
            body.addView(button("$title  |  $count رکورد") { showTable(table) })
        }
        body.addView(text("تعداد جدول‌ها: ${tables.size}", 13f))
    }

    private fun chooseImport() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/x-sqlite3", "application/octet-stream"))
        }
        startActivityForResult(i, requestImport)
    }
    private fun chooseExport() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/vnd.sqlite3"
            putExtra(Intent.EXTRA_TITLE, "BazresiKar_Backup.sqlite")
        }
        startActivityForResult(i, requestExport)
    }
    @Deprecated("Legacy document picker callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        when (requestCode) {
            requestImport -> importFile(uri)
            requestExport -> exportFile(uri)
        }
    }
    private fun importFile(uri: Uri) {
        try {
            val temp = File(cacheDir, "incoming_db.sqlite")
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "فایل قابل خواندن نیست" }
                val signature = ByteArray(4)
                val read = input.read(signature)
                require(read > 0) { "فایل خالی است" }
                val isZip = signature[0] == 0x50.toByte() && signature[1] == 0x4B.toByte()
                if (isZip) {
                    val zin = ZipInputStream(contentResolver.openInputStream(uri)!!)
                    var found = false
                    var entry = zin.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && (entry.name.endsWith(".sqlite", true) || entry.name.endsWith(".db", true))) {
                            FileOutputStream(temp).use { out -> zin.copyTo(out) }
                            found = true; break
                        }
                        entry = zin.nextEntry
                    }
                    zin.close()
                    require(found) { "داخل ZIP فایل SQLite پیدا نشد. فایل خروجی استخراج‌شده را انتخاب کنید." }
                } else {
                    FileOutputStream(temp).use { out -> out.write(signature, 0, read); input.copyTo(out) }
                }
            }
            val check = SQLiteDatabase.openDatabase(temp.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            val tables = getTables(check)
            require(tables.isNotEmpty()) { "فایل SQLite جدول اطلاعاتی ندارد" }
            check.close()
            db?.close(); if (dbFile.exists()) dbFile.delete()
            if (!temp.renameTo(dbFile)) temp.copyTo(dbFile, overwrite = true)
            openDatabaseIfPresent()
            toast("پایگاه اطلاعاتی با ${tables.size} جدول وارد شد")
            showHome()
        } catch (e: Exception) {
            toast("خطا در ورود فایل: ${e.message ?: "نامشخص"}")
        }
    }
    private fun exportFile(uri: Uri) {
        try {
            db?.close()
            contentResolver.openOutputStream(uri)?.use { out -> dbFile.inputStream().use { it.copyTo(out) } }
            openDatabaseIfPresent()
            toast("خروجی پایگاه اطلاعاتی ذخیره شد")
        } catch (e: Exception) { toast("خطا در خروجی: ${e.message}"); openDatabaseIfPresent() }
    }
    private fun openDatabaseIfPresent() {
        db?.close(); db = if (dbFile.exists()) try { SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE) } catch (_: Exception) { null } else null
    }
    private fun getTables(database: SQLiteDatabase): List<String> {
        val out = mutableListOf<String>()
        database.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name", null).use { c -> while (c.moveToNext()) out.add(c.getString(0)) }
        return out
    }
    private fun rowCount(database: SQLiteDatabase, table: String): Long = try {
        database.rawQuery("SELECT COUNT(*) FROM ${quote(table)}", null).use { if (it.moveToFirst()) it.getLong(0) else 0L }
    } catch (_: Exception) { 0L }
    private fun quote(value: String) = "\"" + value.replace("\"", "\"\"") + "\""

    private fun showTable(table: String) {
        selectedTable = table; searchText = ""
        renderTable()
    }
    private fun renderTable() {
        val table = selectedTable ?: return
        val database = db ?: return showHome()
        val short = table.substringBefore("_1401011478")
        base(labels[short] ?: short)
        val body = addScroll(root)
        body.addView(button("بازگشت به فهرست") { showHome() })
        val search = EditText(this).apply {
            hint = "جست‌وجو در همه فیلدها"; setSingleLine(true); textSize = 15f
            setText(searchText); layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        body.addView(search)
        body.addView(button("جست‌وجو") { searchText = search.text.toString().trim(); renderTable() })
        val cols = columns(database, table)
        body.addView(text("${rowCount(database, table)} رکورد | ${cols.size} ستون", 13f))
        val rows = queryRows(database, table, cols, searchText)
        if (rows.isEmpty()) body.addView(text("رکوردی پیدا نشد."))
        rows.forEachIndexed { index, values ->
            val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(if (index % 2 == 0) 0xFFFFFFFF.toInt() else 0xFFEAF0ED.toInt()); setPadding(dp(6), dp(5), dp(6), dp(5)) }
            val summary = values.entries.take(4).joinToString("  |  ") { (k, v) -> "$k: ${v.take(75)}" }
            card.addView(text("${index + 1}. $summary", 13f, true))
            card.addView(button("مشاهده همه فیلدها") { showRecord(values) })
            body.addView(card)
        }
        body.addView(text("حداکثر ۲۰۰ نتیجه در هر جست‌وجو نمایش داده می‌شود.", 12f))
    }
    private fun columns(database: SQLiteDatabase, table: String): List<String> {
        val out = mutableListOf<String>()
        database.rawQuery("PRAGMA table_info(${quote(table)})", null).use { c -> while (c.moveToNext()) out.add(c.getString(1)) }
        return out
    }
    private fun queryRows(database: SQLiteDatabase, table: String, cols: List<String>, query: String): List<LinkedHashMap<String, String>> {
        val result = mutableListOf<LinkedHashMap<String, String>>()
        val sql = if (query.isBlank()) "SELECT * FROM ${quote(table)} LIMIT 200" else {
            val where = cols.joinToString(" OR ") { "CAST(${quote(it)} AS TEXT) LIKE ?" }
            "SELECT * FROM ${quote(table)} WHERE $where LIMIT 200"
        }
        val args = if (query.isBlank()) null else Array(cols.size) { "%$query%" }
        database.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                val row = LinkedHashMap<String, String>()
                for (i in 0 until c.columnCount) row[c.getColumnName(i)] = if (c.isNull(i)) "" else c.getString(i) ?: ""
                result.add(row)
            }
        }
        return result
    }
    private fun showRecord(values: LinkedHashMap<String, String>) {
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)) }
        values.forEach { (k, v) ->
            content.addView(text(k, 13f, true))
            content.addView(text(if (v.isBlank()) "—" else v, 14f))
            val line = View(this).apply { setBackgroundColor(0xFFD8DEDA.toInt()) }
            content.addView(line, LinearLayout.LayoutParams(-1, dp(1)))
        }
        scroll.addView(content)
        AlertDialog.Builder(this).setTitle("جزئیات رکورد").setView(scroll).setPositiveButton("بستن", null).show()
    }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
