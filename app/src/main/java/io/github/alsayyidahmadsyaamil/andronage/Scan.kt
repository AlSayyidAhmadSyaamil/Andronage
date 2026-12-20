package io.github.alsayyidahmadsyaamil.andronage

import java.io.*
import java.nio.file.*
import java.nio.file.attribute.BasicFileAttributes
import java.time.Instant
import java.util.zip.*

class Entry(val file: File, val directory: Boolean, var bytes: Long, val modified: Long) {
    var count = if (directory) 0 else 1
    var descendants = 0
    var partial = false
    val extension get() = file.extension.lowercase()
    val category get() = when (extension) {
        "jpg","jpeg","png","webp","gif","heic" -> "Images"
        "mp4","mkv","mov","webm","avi" -> "Videos"
        "mp3","wav","ogg","m4a","flac" -> "Audio"
        "doc","docx","pdf","txt","xlsx","csv","pptx" -> "Documents"
        "zip","rar","7z","gz","tar" -> "Archives"
        "apk","apks","xapk" -> "Installers"
        "tmp","temp" -> "Temporary candidate"
        else -> "Other"
    }
}

class Scan(val root: File) {
    val entries = mutableListOf<Entry>()
    val errors = mutableMapOf<File,String>()
    val started = Instant.now()
    var files = 0
    var bytes = 0L
    private val folders = ArrayDeque<Entry>()

    private fun issue(path: Path, reason: String) {
        errors[path.toFile()] = reason
        folders.lastOrNull()?.partial = true
    }

    private fun aggregate(child: Entry) {
        folders.lastOrNull()?.let {
            it.count += child.count
            if (child.directory) it.descendants += child.descendants + 1
            it.bytes += child.bytes
            it.partial = it.partial || child.partial
        }
    }

    fun run(check: (Path) -> Unit = {}) {
        Files.walkFileTree(root.toPath(), object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                check(dir)
                val folder = Entry(dir.toFile(), true, 0, attrs.lastModifiedTime().toMillis())
                folders.addLast(folder)
                entries.add(folder)
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(path: Path, attrs: BasicFileAttributes): FileVisitResult {
                check(path)
                if (attrs.isRegularFile) {
                    val row = Entry(path.toFile(), false, attrs.size(), attrs.lastModifiedTime().toMillis())
                    entries.add(row)
                    aggregate(row)
                    files++
                    bytes += row.bytes
                } else issue(path, "Skipped link or special file")
                return FileVisitResult.CONTINUE
            }

            override fun visitFileFailed(path: Path, exc: IOException): FileVisitResult {
                check(path)
                issue(path, exc.javaClass.simpleName)
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
                check(dir)
                if (exc != null) issue(dir, exc.javaClass.simpleName)
                aggregate(folders.removeLast())
                return FileVisitResult.CONTINUE
            }
        })
    }

    fun largest(directory: Boolean): List<Entry> {
        val top = java.util.PriorityQueue<Entry>(compareBy { it.bytes })
        for (entry in entries) {
            if (entry.directory != directory || entry.file == root) continue
            if (top.size == 10 && entry.bytes <= top.peek()!!.bytes) continue
            top.add(entry)
            if (top.size > 10) top.remove()
        }
        return top.sortedByDescending { it.bytes }
    }

    fun exportTree(out: OutputStream) {
        val writer = out.bufferedWriter()
        val date = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(java.time.ZoneId.systemDefault())
        writer.write("\uFEFFFile Name,Size,Allocated,Modified,Attributes,Files,Folders\r\n")
        for (entry in entries) {
            val path = entry.file.invariantSeparatorsPath.trimEnd('/') + if (entry.directory) "/" else ""
            writer.row(path, entry.bytes, null, date.format(Instant.ofEpochMilli(entry.modified)),
                null, entry.count.takeIf { entry.directory }, entry.descendants.takeIf { entry.directory })
        }
        writer.flush()
    }

    fun export(out: OutputStream, zip: Boolean) {
        val archive = if (zip) ZipOutputStream(out) else null
        fun report(name: String, body: (Writer) -> Unit) {
            archive?.putNextEntry(ZipEntry("$name.csv"))
            val writer = (archive ?: out).bufferedWriter()
            writer.write("\uFEFF")
            body(writer)
            writer.flush()
            archive?.closeEntry()
        }
        try {
            report("files") { w ->
                w.row("Name","Path","ParentPath","SizeBytes","Extension","Category","LastModifiedUTC","Volume")
                for (e in entries) if (!e.directory)
                    w.row(e.file.name,e.file.path,e.file.parent,e.bytes,e.extension,e.category,
                        Instant.ofEpochMilli(e.modified),root.path)
            }
            if (!zip) return
            report("folders") { w ->
                w.row("Path","RecursiveSizeBytes","RecursiveFiles","DirectSizeBytes","DirectFiles","Partial")
                val direct = entries.asSequence().filterNot { it.directory }.groupingBy { it.file.parentFile }
                    .fold(0L to 0) { a,e -> a.first + e.bytes to a.second + 1 }
                for (e in entries) if (e.directory) {
                    val d = direct[e.file]
                    w.row(e.file.path,e.bytes,e.count,d?.first ?: 0,d?.second ?: 0,e.partial)
                }
            }
            report("summary") { w ->
                w.row("Volume","StartedUTC","Files","FoldersIncludingRoot","KnownBytes","Errors","Status")
                w.row(root,started,files,entries.size-files,bytes,errors.size,if(errors.isEmpty()) "Finished" else "Partial")
            }
            report("errors") { w ->
                w.row("Path","Reason")
                errors.forEach { (file,reason) -> w.row(file,reason) }
            }
            for (ext in listOf(true,false)) report(if(ext) "extensions" else "categories") { w ->
                w.row(if(ext) "Extension" else "Category","Files","SizeBytes")
                entries.asSequence().filterNot { it.directory }.groupingBy { if(ext) it.extension else it.category }
                    .fold(0L to 0) { a,e -> a.first + e.bytes to a.second + 1 }
                    .forEach { (key,total) -> w.row(key,total.second,total.first) }
            }
        } finally { archive?.close() }
    }
}

private fun Writer.row(vararg cells: Any?) {
    write(cells.joinToString(",") {
        val raw = it?.toString().orEmpty()
        val risky = raw.trimStart().firstOrNull()?.let { c -> c in "=+-@＝＋－＠" } == true ||
            raw.firstOrNull()?.isISOControl() == true
        val safe = if (risky) "'$raw" else raw
        "\"" + safe.replace("\"", "\"\"") + "\""
    } + "\r\n")
}
