package id.skydash.musevault.data.keamanan

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class PenyimpanTerenkripsi(
    private val context: Context,
) {
    private val mutexPerBerkas = ConcurrentHashMap<String, Mutex>()

    private val direktoriBrankas: File by lazy {
        File(context.filesDir, "brankas").apply { mkdirs() }
    }

    private fun ambilAtauBuatKunciMaster(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val entri = keyStore.getEntry(ALIAS_KUNCI_MASTER, null) as? KeyStore.SecretKeyEntry
        if (entri != null) return entri.secretKey

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spesifikasi = KeyGenParameterSpec.Builder(
            ALIAS_KUNCI_MASTER,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spesifikasi)
        return generator.generateKey()
    }

    // FileChannel.lock() memicu OverlappingFileLockException bila dipanggil paralel di proses yang sama.
    suspend fun bacaTeks(namaFile: String): String? = mutexUntuk(namaFile).withLock {
        withContext(Dispatchers.IO) {
            val berkas = File(direktoriBrankas, namaFile)
            if (!berkas.exists() || berkas.length() <= PANJANG_IV_GCM) return@withContext null

            val berkasKunci = File(direktoriBrankas, "$namaFile.lock")
            RandomAccessFile(berkasKunci, "rw").use { raf ->
                raf.channel.lock(0L, Long.MAX_VALUE, true).use {
                    val semuaByte = berkas.readBytes()
                    if (semuaByte.size <= PANJANG_IV_GCM) return@withContext null
                    val iv = semuaByte.copyOfRange(0, PANJANG_IV_GCM)
                    val cipherByte = semuaByte.copyOfRange(PANJANG_IV_GCM, semuaByte.size)
                    val cipher = Cipher.getInstance(TRANSFORMASI_GCM)
                    cipher.init(Cipher.DECRYPT_MODE, ambilAtauBuatKunciMaster(), GCMParameterSpec(PANJANG_TAG_BIT, iv))
                    val polos = cipher.doFinal(cipherByte)
                    String(polos, Charsets.UTF_8)
                }
            }
        }
    }

    suspend fun tulisTeks(namaFile: String, teksPolos: String) = mutexUntuk(namaFile).withLock {
        withContext(Dispatchers.IO) {
            val berkas = File(direktoriBrankas, namaFile)
            val berkasSementara = File(direktoriBrankas, "$namaFile.tmp")
            val berkasKunci = File(direktoriBrankas, "$namaFile.lock")

            val cipher = Cipher.getInstance(TRANSFORMASI_GCM)
            cipher.init(Cipher.ENCRYPT_MODE, ambilAtauBuatKunciMaster())
            val iv = cipher.iv
            val hasilEnkripsi = cipher.doFinal(teksPolos.toByteArray(Charsets.UTF_8))
            val paket = ByteBuffer.allocate(iv.size + hasilEnkripsi.size)
                .put(iv)
                .put(hasilEnkripsi)
                .array()

            RandomAccessFile(berkasKunci, "rw").use { raf ->
                raf.channel.lock().use {
                    berkasSementara.writeBytes(paket)
                    if (!berkasSementara.renameTo(berkas)) {
                        berkas.writeBytes(paket)
                        berkasSementara.delete()
                    }
                }
            }
        }
    }

    private fun mutexUntuk(namaFile: String): Mutex = mutexPerBerkas.computeIfAbsent(namaFile) { Mutex() }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val ALIAS_KUNCI_MASTER = "MuseVaultMasterKeyV1"
        private const val TRANSFORMASI_GCM = "AES/GCM/NoPadding"
        private const val PANJANG_IV_GCM = 12
        private const val PANJANG_TAG_BIT = 128
    }
}
