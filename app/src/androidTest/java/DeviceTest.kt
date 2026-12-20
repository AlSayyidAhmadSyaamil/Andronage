package io.github.alsayyidahmadsyaamil.andronage

import android.os.Debug
import android.os.Environment
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.concurrent.CancellationException

class DeviceTest {
    @Test fun denied() {
        assertFalse(Environment.isExternalStorageManager())
    }

    @Test fun granted() {
        assertTrue(Environment.isExternalStorageManager())
        val root = Environment.getExternalStorageDirectory()
        val fixture = root.resolve("Download/AndronageFixture")
        val sample = fixture.resolve("sub/sample.txt")
        val scan = Scan(fixture)
        scan.run()
        assertEquals(1, scan.files)
        assertEquals(3L, scan.bytes)
        val volume = Scan(root)
        volume.run()
        assertTrue(volume.entries.any { it.file == sample && it.bytes == 3L })
        assertEquals("abc", sample.readText())
        Log.i("AndronageTest", "Shared volume files=${volume.files} errors=${volume.errors.size}")
    }

    @Test fun benchmark() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File.createTempFile("fixture", ".tmp", context.cacheDir)
        check(root.delete() && root.mkdir())
        try {
            repeat(100) { group ->
                val folder = root.resolve("group$group")
                check(folder.mkdir())
                repeat(1000) { folder.resolve("$it.txt").writeBytes(byteArrayOf(1)) }
            }
            repeat(10) { measure(root, it) }
            val start = SystemClock.elapsedRealtime()
            try {
                Scan(root).run { throw CancellationException() }
                fail("Cancellation ignored")
            } catch (_: CancellationException) {
                assertTrue(SystemClock.elapsedRealtime() - start < 2000)
            }
        } finally {
            check(root.deleteRecursively())
        }
    }

    private fun measure(root: File, index: Int) {
        val scan = Scan(root)
        val start = SystemClock.elapsedRealtime()
        val cpu = Process.getElapsedCpuTime()
        var peak = Debug.getPss()
        var visited = 0
        scan.run {
            if (++visited % 10000 == 0) peak = maxOf(peak, Debug.getPss())
        }
        val elapsed = SystemClock.elapsedRealtime() - start
        val cpuMs = Process.getElapsedCpuTime() - cpu
        Log.i("AndronageTest", "run=$index elapsedMs=$elapsed cpuMs=$cpuMs sampledPssKiB=$peak")
        assertEquals(100000, scan.files)
        assertEquals(100000L, scan.bytes)
        assertEquals(scan.bytes, scan.entries.first().bytes)
        assertTrue(scan.errors.isEmpty())
    }
}
