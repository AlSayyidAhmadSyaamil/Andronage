package io.github.alsayyidahmadsyaamil.andronage

import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.os.storage.StorageManager
import android.provider.Settings
import android.text.format.Formatter
import android.widget.*
import android.view.WindowInsets
import java.io.File
import java.util.concurrent.*

class MainActivity : Activity() {
    private lateinit var panel: LinearLayout
    private val worker = Executors.newSingleThreadExecutor()
    private var task: Future<*>? = null
    private var scan: Scan? = null
    private var zip = false
    private var tree = false
    private var generation = 0
    private var busy = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(R.layout.main)
        panel = findViewById(R.id.content)
        panel.rootView.findViewById<android.view.View>(android.R.id.content).setOnApplyWindowInsetsListener { v,i ->
            val b = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(b.left,b.top,b.right,b.bottom)
            i
        }
    }

    override fun onResume() {
        super.onResume()
        if (!busy && scan == null) home()
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun label(value: String, size: Float = 16f) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(Color.rgb(20,55,63))
        setPadding(0,20,0,20)
        panel.addView(this)
    }

    private fun action(value: String, click: () -> Unit) {
        panel.addView(Button(this).apply {
            isAllCaps = false
            text = value
            setTextColor(Color.WHITE)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(0,101,98))
            setOnClickListener { click() }
        })
    }

    private fun page(title: String) {
        panel.removeAllViews()
        (panel.parent as ScrollView).scrollTo(0,0)
        label("ANDRONAGE   /   STORAGE",13f)
        label(title,28f)
    }

    private fun size(n: Long) = Formatter.formatFileSize(this,n)
    private fun message(s: String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()

    private fun home() {
        scan = null
        page("Penyimpanan")
        if (!Environment.isExternalStorageManager()) {
            label("Android memberi akses baca dan tulis ke penyimpanan bersama. Andronage hanya membaca metadata saat memindai. Data privat aplikasi lain tetap dibatasi.")
            action("Atur akses semua file") {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:$packageName")))
                } catch (_: ActivityNotFoundException) {
                    try { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
                    catch (_: ActivityNotFoundException) { message("Buka akses khusus aplikasi di Pengaturan.") }
                }
            }
            return
        }
        label("Pilih volume untuk memindai file yang dapat diakses. Hasil hanya disimpan selama sesi ini.")
        val volumes = getSystemService(StorageManager::class.java)!!.storageVolumes.mapNotNull { it.directory }
        if (volumes.isEmpty()) label("Tidak ada volume tersedia.")
        for (root in volumes) {
            label(root.path,19f)
            label("Terpakai ${size(root.totalSpace-root.freeSpace)} dari ${size(root.totalSpace)} • Tersedia ${size(root.usableSpace)}")
            action("Pindai volume") { start(root) }
        }
    }

    private fun start(root: File) {
        val session = ++generation
        busy = true
        page("Memindai…")
        panel.addView(ProgressBar(this))
        val progress = label(root.path)
        action("Batalkan") {
            generation++
            task?.cancel(true)
            task = null
            busy = false
            home()
        }
        val result = Scan(root)
        val begin = SystemClock.elapsedRealtime()
        var last = -300L
        task = worker.submit {
            try {
                result.run { path ->
                    if (Thread.currentThread().isInterrupted) throw CancellationException()
                    val ms = SystemClock.elapsedRealtime()-begin
                    if (ms-last >= 300) {
                        last = ms
                        val info = "${result.files} file • ${result.entries.size-result.files} folder • ${ms/1000} s\n$path"
                        runOnUiThread { progress.text = info }
                    }
                }
                runOnUiThread {
                    if (session == generation && !isDestroyed) {
                        busy = false
                        scan = result
                        results(result)
                    }
                }
            } catch (_: CancellationException) {
                // The cancel action already restored the volume picker.
            } catch (e: Exception) {
                runOnUiThread {
                    if (session == generation && !isDestroyed) {
                        busy = false
                        home()
                        message("Pemindaian gagal • ${e.javaClass.simpleName}")
                    }
                }
            }
        }
    }

    private fun results(s: Scan) {
        page("${size(s.bytes)} terpindai")
        label("${s.files} file • ${s.entries.size-s.files} folder termasuk akar\n${s.errors.size} kendala akses atau entri dilewati\nHasil terbatas pada lokasi yang terlihat oleh Android.")
        label("Laporan memuat nama dan lokasi file. Tinjau sebelum berbagi.",14f)
        action("Simpan files.csv") { save(false) }
        action("Simpan CSV bergaya WizTree") { save(false, true) }
        action("Simpan 6 laporan CSV dalam ZIP") { save(true) }
        action("Jelajahi folder") { explore(s,s.root,0) }
        action("Kembali ke volume") { home() }
        for (dir in listOf(true,false)) {
            label(if(dir) "Folder terbesar" else "File terbesar",20f)
            s.largest(dir).forEach { label("${size(it.bytes)}   ${it.file.path}",14f) }
        }
    }

    private fun explore(s: Scan, folder: File, offset: Int) {
        page(folder.name)
        action("Hasil pemindaian") { results(s) }
        if (folder != s.root) action("↑ Folder induk") { explore(s,folder.parentFile!!,0) }
        val items = s.entries.filter { it.file.parentFile == folder }.sortedByDescending { it.bytes }
        if (offset > 0) action("Sebelumnya") { explore(s,folder,offset-50) }
        for (e in items.drop(offset).take(50)) {
            val title = "${e.file.name}   •   ${size(e.bytes)}"
            if (e.directory) action("▸ $title") { explore(s,e.file,0) } else label(title)
        }
        if (items.size > offset+50) action("Berikutnya") { explore(s,folder,offset+50) }
    }

    private fun mime() = if (zip) "application/zip" else "text/csv"

    private fun save(bundle: Boolean, treeFormat: Boolean = false) {
        zip = bundle
        tree = treeFormat
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime()
            putExtra(Intent.EXTRA_TITLE, when {
                zip -> "Andronage.zip"
                tree -> "Andronage-Tree.csv"
                else -> "files.csv"
            })
        }
        try { startActivityForResult(intent,1) }
        catch (_: ActivityNotFoundException) { message("Pemilih dokumen tidak tersedia.") }
    }

    override fun onActivityResult(request: Int, code: Int, data: Intent?) {
        super.onActivityResult(request,code,data)
        if (request != 1 || code != RESULT_OK) return
        val uri = data?.data ?: return
        val result = scan ?: return message("Sesi berakhir. Pindai ulang untuk mengekspor.")
        busy = true
        page("Menyimpan laporan…")
        worker.execute {
            val failure = try {
                checkNotNull(contentResolver.openOutputStream(uri,"wt")).use {
                    if (tree) result.exportTree(it) else result.export(it,zip)
                }
                null
            } catch (e: Exception) { e.javaClass.simpleName }
            runOnUiThread {
                if (!isDestroyed) {
                    busy = false
                    results(result)
                    if (failure != null) message("Ekspor gagal ($failure). File mungkin tidak lengkap.")
                    else AlertDialog.Builder(this).setTitle("Laporan tersimpan")
                        .setMessage("Nama dan lokasi file ikut dibagikan ke aplikasi pilihanmu.")
                        .setNegativeButton("Selesai",null)
                        .setPositiveButton("Bagikan") { _,_ ->
                            val send = Intent(Intent.ACTION_SEND).setType(mime())
                                .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            startActivity(Intent.createChooser(send,"Bagikan laporan"))
                        }.show()
                }
            }
        }
    }
}
