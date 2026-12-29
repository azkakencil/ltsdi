package com.example.camera

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Menggabungkan foto JPEG + klip MP4 menjadi satu file Google Motion Photo (*.MP.jpg),
 * sehingga klip ikut terbawa saat file disalin atau dikirim tanpa kompresi.
 */
object MotionPhotoWriter {
    private const val TAG = "MotionPhotoWriter"
    private const val XMP_ID = "http://ns.adobe.com/xap/1.0/\u0000"

    fun embed(context: Context, stillUri: Uri, video: File, keyOffsetMs: Long): Boolean {
        val resolver = context.contentResolver
        var original: ByteArray? = null
        return runCatching {
            val jpeg = resolver.openInputStream(stillUri)!!.use { it.readBytes() }
            val clip = video.readBytes()
            val output = build(jpeg, clip, keyOffsetMs * 1000L)
            val name = resolver.query(
                stillUri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null
            )?.use { if (it.moveToFirst()) it.getString(0) else null }

            original = jpeg
            setPending(context, stillUri, true)
            resolver.openOutputStream(stillUri, "wt")!!.use { it.write(output) }

            if (name != null && !name.substringBeforeLast('.').endsWith(".MP")) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name.substringBeforeLast('.') + ".MP.jpg")
                }
                // Gagal ganti nama tidak membatalkan hasil; metadata XMP tetap ada.
                runCatching { resolver.update(stillUri, values, null, null) }
            }
            true
        }.onFailure { error ->
            Log.e(TAG, "Gagal membuat Motion Photo", error)
            // Kembalikan foto asli bila penulisan terputus.
            original?.let { bytes ->
                runCatching { resolver.openOutputStream(stillUri, "wt")!!.use { it.write(bytes) } }
            }
        }.also {
            runCatching { setPending(context, stillUri, false) }
        }.getOrDefault(false)
    }

    private fun setPending(context: Context, uri: Uri, pending: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, if (pending) 1 else 0) }
        context.contentResolver.update(uri, values, null, null)
    }

    /** JPEG (dengan XMP baru) diikuti langsung oleh byte MP4. */
    internal fun build(jpeg: ByteArray, mp4: ByteArray, timestampUs: Long): ByteArray {
        require(jpeg.size > 4 && jpeg[0] == 0xFF.toByte() && jpeg[1] == 0xD8.toByte()) { "Bukan JPEG" }
        require(mp4.isNotEmpty()) { "Klip kosong" }
        val payload = (XMP_ID + xmp(mp4.size, timestampUs)).toByteArray(Charsets.UTF_8)
        val length = payload.size + 2
        val segment = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), (length shr 8).toByte(), length.toByte()) + payload

        val out = ByteArrayOutputStream(jpeg.size + segment.size + mp4.size)
        out.write(jpeg, 0, 2)
        var pos = 2
        var inserted = false
        // Salin segmen header; XMP disisipkan setelah JFIF/EXIF, XMP lama dibuang.
        while (pos + 4 <= jpeg.size && jpeg[pos] == 0xFF.toByte()) {
            val marker = jpeg[pos + 1].toInt() and 0xFF
            if (marker == 0xDA) break
            val size = ((jpeg[pos + 2].toInt() and 0xFF) shl 8) or (jpeg[pos + 3].toInt() and 0xFF)
            val end = pos + 2 + size
            if (size < 2 || end > jpeg.size) break
            val head = String(jpeg, pos + 4, minOf(size - 2, XMP_ID.length), Charsets.ISO_8859_1)
            val isXmp = marker == 0xE1 && head == XMP_ID
            val isExif = marker == 0xE1 && head.startsWith("Exif")
            if (!inserted && marker != 0xE0 && !isExif) {
                out.write(segment)
                inserted = true
            }
            if (!isXmp) out.write(jpeg, pos, end - pos)
            pos = end
        }
        if (!inserted) out.write(segment)
        out.write(jpeg, pos, jpeg.size - pos)
        out.write(mp4)
        return out.toByteArray()
    }

    private fun xmp(videoLength: Int, timestampUs: Long): String = """
<x:xmpmeta xmlns:x="adobe:ns:meta/">
 <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
  <rdf:Description rdf:about=""
    xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
    xmlns:Container="http://ns.google.com/photos/1.0/container/"
    xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
    GCamera:MotionPhoto="1"
    GCamera:MotionPhotoVersion="1"
    GCamera:MotionPhotoPresentationTimestampUs="$timestampUs"
    GCamera:MicroVideo="1"
    GCamera:MicroVideoVersion="1"
    GCamera:MicroVideoOffset="$videoLength"
    GCamera:MicroVideoPresentationTimestampUs="$timestampUs">
   <Container:Directory>
    <rdf:Seq>
     <rdf:li rdf:parseType="Resource">
      <Container:Item Item:Mime="image/jpeg" Item:Semantic="Primary" Item:Length="0" Item:Padding="0"/>
     </rdf:li>
     <rdf:li rdf:parseType="Resource">
      <Container:Item Item:Mime="video/mp4" Item:Semantic="MotionPhoto" Item:Length="$videoLength" Item:Padding="0"/>
     </rdf:li>
    </rdf:Seq>
   </Container:Directory>
  </rdf:Description>
 </rdf:RDF>
</x:xmpmeta>""".trim()
}
