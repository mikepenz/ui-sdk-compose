package com.mikepenz.uisdk.components.fileinput

import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private class FileList(private val files: List<File>) : Transferable {
    override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.javaFileListFlavor)

    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.javaFileListFlavor

    override fun getTransferData(flavor: DataFlavor): Any = files
}

class FilePlatformTest {
    @Test
    fun desktopReadsFileListsAndFolders() {
        val dir = Files.createTempDirectory("uisdk").toFile()
        try {
            val folder = File(dir, "photos").apply { mkdirs() }
            File(folder, "one.txt").writeText("1")
            val loose = File(dir, "note.txt").apply { writeText("hello") }
            val clipboard = Clipboard("test")
            val platform = DesktopFilePlatform(clipboard = { clipboard })
            val plain = FileRequest("", true, false, null)

            clipboard.setContents(StringSelection("text"), null)
            assertNull(platform.pasted(plain))

            clipboard.setContents(FileList(listOf(loose, folder)), null)
            val files = platform.pasted(plain)!!
            assertEquals(listOf("note.txt"), files.map { it.name })
            assertEquals(5L, files.single().size)
            assertEquals(loose, files.single().handle)

            val withFolders = platform.pasted(plain.copy(directory = true))!!
            assertEquals(listOf(null, "photos/one.txt"), withFolders.map { it.path })
        } finally {
            dir.deleteRecursively()
        }
    }
}

private fun DesktopFilePlatform.pasted(request: FileRequest): List<FileEntry>? {
    var files: List<FileEntry>? = null
    val consumed = readClipboard(request) { files = it }
    assertEquals(files != null, consumed)
    return files
}
