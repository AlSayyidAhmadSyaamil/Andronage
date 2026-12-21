package io.github.alsayyidahmadsyaamil.andronage

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.Gravity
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
        showUpdateNotice()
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

    private val ink = Color.rgb(24, 42, 41)
    private val muted = Color.rgb(82, 105, 101)
    private val brand = Color.rgb(0, 91, 85)

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun surface(color: Int, radius: Int = 12, stroke: Int? = null) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            stroke?.let { setStroke(dp(1), it) }
        }

    private fun label(value: String, size: Float = 16f) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(if (size >= 19f) ink else muted)
        if (size >= 19f) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(0, dp(8), 0, dp(8))
        setLineSpacing(dp(3).toFloat(), 1f)
        panel.addView(this)
    }

    private fun action(value: String, primary: Boolean = false, click: () -> Unit) {
        val fill = if (primary) brand else Color.WHITE
        val border = if (primary) null else Color.rgb(210, 224, 219)
        panel.addView(Button(this).apply {
            isAllCaps = false
            text = value
            textSize = 15f
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setTextColor(if (primary) Color.WHITE else brand)
            stateListAnimator = null
            background = RippleDrawable(
                ColorStateList.valueOf(0x22005B55), surface(fill, 10, border), null
            )
            minHeight = dp(48)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setOnClickListener { click() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(6)
                bottomMargin = dp(6)
            }
        })
    }

    private fun page(title: String) {
        panel.removeAllViews()
        (panel.parent as ScrollView).scrollTo(0, 0)
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.andronage_mark)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, LinearLayout.LayoutParams(dp(34), dp(34)))
            addView(TextView(this@MainActivity).apply {
                text = "Andronage"
                textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(brand)
                setPadding(dp(10), 0, 0, 0)
            })
        }
        panel.addView(header)
        label(title, 30f).apply {
            setPadding(0, dp(24), 0, dp(12))
            setTextColor(ink)
        }
    }

    private fun showUpdateNotice() {
        val info = packageManager.getPackageInfo(packageName, 0)
        val current = info.longVersionCode
        val preferences = getSharedPreferences("app_version", MODE_PRIVATE)
        // Package timestamps also identify upgrades from versions that lacked this preference.
        val previous = preferences.getLong("seen_version", -1)
        val updated = if (previous == -1L) info.lastUpdateTime > info.firstInstallTime
            else current > previous
        if (updated) {
            AlertDialog.Builder(this)
                .setTitle("Andronage telah diperbarui")
                .setMessage("Versi ${info.versionName} kini terpasang.")
                .setPositiveButton("Lanjutkan") { _, _ ->
                    preferences.edit().putLong("seen_version", current).apply()
                }
                .setOnCancelListener {
                    preferences.edit().putLong("seen_version", current).apply()
                }
                .show()
        } else if (previous != current) {
            preferences.edit().putLong("seen_version", current).apply()
        }
    }
    private fun size(n: Long) = Formatter.formatFileSize(this,n)
    private fun message(s: String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()

    private fun home() {
        scan = null
        page("Penyimpanan")
        if (!Environment.isExternalStorageManager()) {
            label("Android memberi akses baca dan tulis ke penyimpanan bersama. Andronage hanya membaca metadata saat memindai. Data privat aplikasi lain tetap dibatasi.")
            action("Atur akses semua file", true) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:$packageName")))
                } catch (_: ActivityNotFoundException) {
                    try { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
                    catch (_: ActivityNotFoundException) { message("Buka akses khusus aplikasi di Pengaturan.") }
                }
            }
            return
        }
        label("Pilih penyimpanan yang ingin dipindai.")
        val volumes = getSystemService(StorageManager::class.java)!!.storageVolumes.mapNotNull { it.directory }
        if (volumes.isEmpty()) label("Tidak ada volume tersedia.")
        for (root in volumes) {
            label(root.path,19f)
            val used = (root.totalSpace - root.freeSpace).coerceAtLeast(0)
            label("${size(used)} terpakai dari ${size(root.totalSpace)}")
            panel.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = if (root.totalSpace > 0) (100.0 * used / root.totalSpace).toInt().coerceIn(0, 100) else 0
                progressTintList = ColorStateList.valueOf(brand)
            })
            label("${size(root.usableSpace)} tersedia",14f)
            action("Pindai volume", true) { start(root) }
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
        action("Jelajahi folder", true) { explore(s,s.root,0) }
        label("Ekspor laporan", 20f)
        action("Simpan files.csv") { save(false) }
        action("Simpan CSV bergaya WizTree") { save(false, true) }
        action("Simpan 6 laporan CSV dalam ZIP") { save(true) }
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
