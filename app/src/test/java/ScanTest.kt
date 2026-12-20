package io.github.alsayyidahmadsyaamil.andronage

import org.junit.*
import org.junit.rules.TemporaryFolder
import java.io.*
import java.util.zip.ZipInputStream
import java.util.concurrent.CancellationException

class ScanTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun treeReportAndTopTen() {
        val child = tmp.newFolder("nested")
        repeat(12) { child.resolve("$it.csv").writeBytes(ByteArray(it)) }
        val scan = Scan(tmp.root)
        scan.run()
        val stream = ByteArrayOutputStream()
        scan.exportTree(stream)
        val lines = stream.toString("UTF-8").removePrefix("\uFEFF").lines()
        Assert.assertEquals("File Name,Size,Allocated,Modified,Attributes,Files,Folders", lines.first())
        Assert.assertTrue(lines[1].endsWith("\"12\",\"1\""))
        Assert.assertTrue(lines[1].contains("\"66\",\"\""))
        Assert.assertEquals((11L downTo 2L).toList(), scan.largest(false).map { it.bytes })
    }

    @Test fun nestedFilesCountOnceAndZipHasMatchingTotals() {
        tmp.newFile("=sum(1,2).txt").writeText("abc")
        tmp.newFolder("sub").resolve("photo.jpg").writeBytes(ByteArray(7))
        val scan = Scan(tmp.root)
        scan.run()
        Assert.assertEquals(10L, scan.bytes)
        Assert.assertEquals(10L, scan.entries.first().bytes)
        Assert.assertEquals(2, scan.entries.first().count)
        val out = ByteArrayOutputStream()
        scan.export(out,true)
        val reports = mutableMapOf<String,String>()
        ZipInputStream(out.toByteArray().inputStream()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                reports[entry.name] = input.readBytes().decodeToString()
            }
        }
        Assert.assertEquals(6,reports.size)
        Assert.assertTrue(reports.getValue("files.csv").contains("\"'=sum(1,2).txt\""))
        Assert.assertTrue(reports.getValue("folders.csv").contains("\"10\",\"2\",\"3\",\"1\""))
        Assert.assertTrue(reports.getValue("categories.csv").contains("\"Images\",\"1\",\"7\""))
    }

    @Test fun specialCharactersAndEmptyFiles() {
        val scan = Scan(tmp.root)
        scan.entries.add(Entry(File(tmp.root,"a,\"b\nc"),false,0,1))
        val out = ByteArrayOutputStream()
        scan.export(out,false)
        Assert.assertTrue(out.toString("UTF-8").contains("\"a,\"\"b\nc\""))
    }

    @Test(expected = CancellationException::class)
    fun cancellationStopsTraversal() {
        Scan(tmp.root).run { throw CancellationException() }
    }

    @Test fun missingRootIsReported() {
        val scan = Scan(tmp.root.resolve("missing"))
        scan.run()
        Assert.assertEquals(1,scan.errors.size)
        Assert.assertEquals(0,scan.files)
    }
}
